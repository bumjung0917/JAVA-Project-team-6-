package javaproject_06;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 챗봇 질문에 팀 데이터(Store)를 붙여서 LLM에게 물어보는 클래스.
 * Main.java 챗봇의 reply() 가 AiAssistant.answer(질문) 을 호출한다.
 */
class AiAssistant {

    private static LlmClient llm;   // 첫 질문 때 한 번만 만든다 (키가 없어도 앱은 정상 실행)

    private static final String SYSTEM =
            "너는 대학생 팀 프로젝트 협업 도구의 AI 도우미야. "
          + "아래 [팀 데이터]를 근거로 한국어로 간결하게 답해. "
          + "데이터에 없는 내용은 지어내지 말고 모른다고 말해. "
          + "답변은 6줄 이내로 쓰고, 마크다운 기호(**, #, ```)는 쓰지 마. "
          + "항목을 나눌 땐 줄 앞에 '·'를 써.";

    /** 질문 하나를 받아 답변 글을 돌려준다. 실패해도 예외 대신 안내 문장을 돌려준다. */
    static synchronized String answer(String question) {
        try {
            if (llm == null) llm = new LlmClient();
            String reply = llm.ask(SYSTEM, buildContext() + "\n[질문]\n" + question);
            return reply.isBlank() ? "답변이 비어 있어요. 질문을 조금 바꿔서 다시 물어봐 주세요." : reply.trim();
        } catch (IllegalStateException e) {
            return "AI 설정을 확인해 주세요.\n" + e.getMessage();
        } catch (Exception e) {
            String why = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            return "AI 답변을 가져오지 못했어요.\n" + why;
        }
    }

    /** Store에 있는 팀원/업무/일정/인수인계를 LLM이 읽을 글로 만든다. */
    static String buildContext() {
        LocalDate today = LocalDate.now();
        String[] status = {"할 일", "진행 중", "완료"};
        StringBuilder sb = new StringBuilder("[팀 데이터]\n오늘 날짜: " + today + "\n");
        if (Store.current != null) {
            sb.append("프로젝트: ").append(Store.current.name);
            if (Store.current.description != null && !Store.current.description.isBlank())
                sb.append(" - ").append(Store.current.description);
            sb.append(" (").append(Store.current.start).append(" ~ ").append(Store.current.end).append(")\n");
        }
        sb.append("팀원: ").append(String.join(", ", Store.members)).append("\n\n업무:\n");

        if (Store.tasks.isEmpty()) sb.append("(없음)\n");
        int n = 0;
        for (Store.Task t : Store.tasks) {
            if (++n > 50) break;
            long left = t.due.toEpochDay() - today.toEpochDay();
            sb.append("- ").append(t.title).append(" | 담당 ").append(t.assignee)
              .append(" | 상태 ").append(status[t.status]).append(" | 마감 ").append(t.due);
            if (t.status != 2) sb.append(left < 0 ? " (" + (-left) + "일 지남)" : " (D-" + left + ")");
            sb.append("\n");
        }

        sb.append("\n일정:\n");
        List<Store.Event> evs = new ArrayList<>(Store.events);
        evs.sort(Comparator.comparing((Store.Event e) -> e.date).thenComparing(e -> e.start));
        if (evs.isEmpty()) sb.append("(없음)\n");
        n = 0;
        for (Store.Event e : evs) {
            if (++n > 50) break;
            sb.append("- ").append(e.date).append(" ").append(e.start).append("-").append(e.end)
              .append(" ").append(e.title).append(" (참여: ").append(String.join(", ", e.people)).append(")\n");
        }

        sb.append("\n최근 인수인계:\n");
        if (Store.handovers.isEmpty()) sb.append("(없음)\n");
        for (int i = Store.handovers.size() - 1, c = 0; i >= 0 && c < 5; i--, c++)
            sb.append("- ").append(Store.handovers.get(i)).append("\n");
        return sb.toString();
    }
}