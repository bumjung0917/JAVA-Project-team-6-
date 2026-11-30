package javaproject_06;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 선문대 LLM API를 호출하는 클래스 (외부 라이브러리 필요 없음, JDK 17 이상).
 *
 * 사용법:
 *   LlmClient llm = new LlmClient();
 *   String answer = llm.ask("프로젝트 진행 상황을 요약해줘: ...");
 *
 * API 키는 코드에 쓰지 않고 환경변수 SUNMOON_API_KEY 에서 읽는다.
 */
public class LlmClient {

    private static final String API_URL = "https://llm.deepaibit.com/v1/chat/completions";
    private static final String MODEL = "gemma-4-26b";   // 또는 "qwen-27b"
    private static final int MAX_TOKENS = 1024;

    private final String apiKey;
    private final HttpClient client;

    public LlmClient() {
        String key = System.getenv("SUNMOON_API_KEY");
        if (key == null || key.isBlank()) {
            throw new IllegalStateException(
                "환경변수 SUNMOON_API_KEY가 설정되지 않았습니다. (IDE 실행 설정 또는 터미널에서 설정)");
        }
        this.apiKey = key.trim();
        this.client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(20))
                .build();
    }

    /** 질문 하나를 보내고 답변 글만 돌려준다. */
    public String ask(String userPrompt) throws IOException, InterruptedException {
        return ask(null, userPrompt);
    }

    /**
     * 시스템 프롬프트(역할 지시)와 사용자 질문을 함께 보낸다.
     * 예: ask("너는 팀 프로젝트 일정 관리 도우미야. 한국어로 짧게 답해.", "...")
     */
    public String ask(String systemPrompt, String userPrompt) throws IOException, InterruptedException {
        StringBuilder messages = new StringBuilder("[");
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.append("{\"role\":\"system\",\"content\":\"")
                    .append(escapeJson(systemPrompt)).append("\"},");
        }
        messages.append("{\"role\":\"user\",\"content\":\"")
                .append(escapeJson(userPrompt)).append("\"}]");

        String json = "{\"model\":\"" + MODEL + "\","
                + "\"messages\":" + messages + ","
                + "\"max_tokens\":" + MAX_TOKENS + ","
                + "\"stream\":false}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response =
                client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        int status = response.statusCode();
        if (status < 200 || status >= 300) {
            throw new IOException(errorMessage(status));
        }
        return extractContent(response.body());
    }

    // ---------------------------------------------------------------
    // 아래는 JSON을 직접 만들고 읽는 도우미 메서드들
    // ---------------------------------------------------------------

    /** 문자열을 JSON 안에 넣을 수 있게 변환 (따옴표, 줄바꿈 등) */
    static String escapeJson(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n");  break;
                case '\r': sb.append("\\r");  break;
                case '\t': sb.append("\\t");  break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        return sb.toString();
    }

    /** 응답 JSON에서 choices[0].message.content 값만 꺼낸다. */
    static String extractContent(String json) {
        int msg = json.indexOf("\"message\"");
        int key = (msg < 0) ? -1 : json.indexOf("\"content\"", msg);
        if (key < 0) {
            throw new IllegalStateException("응답 형식을 해석할 수 없습니다.");
        }
        int i = json.indexOf(':', key) + 1;
        while (i < json.length() && Character.isWhitespace(json.charAt(i))) i++;

        if (json.startsWith("null", i)) return "";           // 답변이 비어 있는 경우
        if (json.charAt(i) != '"') {
            throw new IllegalStateException("응답 형식을 해석할 수 없습니다.");
        }
        i++;

        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i++);
            if (c == '"') break;                              // 문자열 끝
            if (c == '\\') {
                char n = json.charAt(i++);
                switch (n) {
                    case 'n': sb.append('\n'); break;
                    case 't': sb.append('\t'); break;
                    case 'r': sb.append('\r'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'u':
                        sb.append((char) Integer.parseInt(json.substring(i, i + 4), 16));
                        i += 4;
                        break;
                    default:  sb.append(n);                   // \" \\ \/
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String errorMessage(int status) {
        switch (status) {
            case 401: return "HTTP 401: API 키가 없거나 틀렸거나 만료되었습니다.";
            case 403: return "HTTP 403: 이 계정/모델에 대한 권한이 없습니다.";
            case 404: return "HTTP 404: API 주소 또는 모델 ID를 확인하세요.";
            case 429: return "HTTP 429: 요청 한도 초과입니다. 잠시 후 다시 시도하세요.";
            default:  return "API 요청 실패: HTTP " + status;
        }
    }
}
