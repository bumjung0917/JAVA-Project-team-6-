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

    private static LlmClient llm;   // 첫 질문 때 한 번만 만든다.

    private static final String SYSTEM =
            "너는 대학생 팀 프로젝트 협업 도구의 AI 도우미야. "
          + "아래 [팀 데이터]를 근거로 한국어로 간결하게 답해. "
          + "데이터에 없는 내용은 지어내지 말고 모른다고 말해. "
          + "답변은 10줄 이내로 작성해. "
          + "마크다운 기호(**, #, ```)는 쓰지 마. "
          + "항목을 나눌 땐 줄 앞에 '·'를 써.\n\n"

          + "[지원 기능]\n"
          + "1. 프로젝트 및 팀 현황 조회\n"
          + "2. 보고서 초안 작성\n"
          + "3. 프로젝트 예상 질문 생성\n"
          + "4. 업무 시작일 추천\n"
          + "5. 팀원 간 업무 균등 분배 제안\n\n"

          + "[업무 분배 규칙]\n"
          + "업무 분배 요청을 받으면 업무의 이름과 설명을 바탕으로 "
          + "난이도와 예상 작업량을 판단해.\n"
          + "업무 이름만으로 판단하기 어렵다면 추측하지 말고 "
          + "추가 설명을 요청해.\n"
          + "팀원별 기존 업무량을 고려해 최대한 균등하게 분배해.\n"
          + "단순히 업무 개수를 똑같이 나누지 말고 "
          + "업무의 난이도와 작업량을 함께 고려해.\n"
          + "완료된 업무는 재분배하지 마.\n"
          + "업무 분배 결과는 제안만 하고 실제 담당자를 변경하지 마.\n"
          + "팀원에게 업무를 배정한 이유도 간단히 설명해.\n";

    /**
     * 질문 하나를 받아 답변을 돌려준다.
     */
    static synchronized String answer(String question) {
        try {
            if (llm == null) llm = new LlmClient();

            // 업무 분배 요청인지 확인
            if (isDistributionQuestion(question)) {
                return suggestTaskDistribution();
            }

            String reply = llm.ask(
                    SYSTEM,
                    buildContext() + "\n[질문]\n" + question
            );

            return reply.isBlank()
                    ? "답변이 비어 있어요. 질문을 조금 바꿔서 다시 물어봐 주세요."
                    : reply.trim();

        } catch (IllegalStateException e) {
            return "AI 설정을 확인해 주세요.\n" + e.getMessage();

        } catch (Exception e) {
            String why = e.getMessage() != null
                    ? e.getMessage()
                    : e.getClass().getSimpleName();

            return "AI 답변을 가져오지 못했어요.\n" + why;
        }
    }

    /**
     * 업무 분배 요청인지 확인한다.
     */
    private static boolean isDistributionQuestion(String question) {
        if (question == null) return false;

        String q = question.replace(" ", "");

        return q.contains("업무분배")
                || q.contains("업무배분")
                || q.contains("일분배")
                || q.contains("담당업무분배")
                || q.contains("업무나눠")
                || q.contains("업무나누")
                || q.contains("업무할당");
    }

    /**
     * AI를 이용한 업무 난이도 및 작업량 분석,
     * Java를 이용한 팀원별 업무 균등 분배.
     */
    private static String suggestTaskDistribution() throws Exception {

        if (Store.current == null)
            return "현재 선택된 프로젝트가 없습니다.";

        if (Store.members.isEmpty())
            return "등록된 팀원이 없습니다.";

        if (Store.tasks.isEmpty())
            return "분배할 업무가 없습니다.";

        List<Store.Task> pendingTasks = new ArrayList<>();

        // 완료되지 않은 업무만 분배 대상으로 선택
        for (Store.Task t : Store.tasks) {
            if (t.status != 2) {
                pendingTasks.add(t);
            }
        }

        if (pendingTasks.isEmpty())
            return "분배할 미완료 업무가 없습니다.";

        /*
         * 1. LLM에게 업무별 난이도와 작업량 분석 요청
         *
         * 출력 형식:
         * 업무번호|난이도|작업량
         *
         * 난이도: 1~5
         * 작업량: 1~5
         */

        StringBuilder prompt = new StringBuilder();

        prompt.append("[업무 분석 요청]\n");
        prompt.append("다음 업무들의 난이도와 예상 작업량을 분석해.\n");
        prompt.append("업무의 이름과 현재 정보를 바탕으로 판단해.\n");
        prompt.append("업무 설명이 부족해서 판단하기 어려우면 분석을 중단하고 "
                + "부족한 정보를 알려줘.\n\n");

        for (int i = 0; i < pendingTasks.size(); i++) {
            Store.Task t = pendingTasks.get(i);

            prompt.append("업무번호: ").append(i)
                  .append("\n업무명: ").append(t.title)
                  .append("\n현재 담당자: ").append(t.assignee)
                  .append("\n현재 상태: ").append(t.status)
                  .append("\n마감일: ").append(t.due)
                  .append("\n\n");
        }

        prompt.append(
                "분석 결과는 반드시 다음 형식으로만 작성해.\n"
              + "업무번호|난이도(1~5)|작업량(1~5)\n"
              + "예시:\n"
              + "0|3|2\n"
              + "1|5|4\n"
              + "2|2|3\n"
              + "설명이나 다른 문장은 추가하지 마."
        );

        String analysis = llm.ask(
                SYSTEM,
                buildContext() + "\n" + prompt
        );

        // AI 분석 결과를 Java에서 읽을 수 있도록 변환
        int[][] scores = parseAnalysis(analysis, pendingTasks.size());

        if (scores == null) {
            return "AI가 업무를 정확하게 분석하지 못했어요.\n"
                 + "업무 설명을 조금 더 구체적으로 작성한 뒤 다시 시도해 주세요.";
        }

        /*
         * 2. 팀원별 기존 업무량 계산
         *
         * 완료되지 않은 업무를 전체적으로 재분배한다.
         * 완료된 업무는 위에서 제외했다.
         */

        int[] workload = new int[Store.members.size()];

        List<TaskAssignment> assignments = new ArrayList<>();

        for (int i = 0; i < pendingTasks.size(); i++) {

            Store.Task t = pendingTasks.get(i);

            // 난이도와 작업량을 내부 계산에 활용
            int weight = scores[i][0] * scores[i][1];

            assignments.add(
                    new TaskAssignment(t, weight, i)
            );
        }

        // 작업량이 큰 업무부터 먼저 배정
        assignments.sort(
                Comparator.comparingInt(
                        (TaskAssignment a) -> a.weight
                ).reversed()
        );

        // 기존에 배정된 업무량을 고려하지 않고
        // 미완료 업무 전체를 균등하게 재배분하는 방식
        // 각 업무를 현재 누적 업무량이 가장 적은 팀원에게 배정
        List<List<TaskAssignment>> result = new ArrayList<>();

        for (int i = 0; i < Store.members.size(); i++) {
            result.add(new ArrayList<>());
        }

        for (TaskAssignment task : assignments) {

            int minIndex = 0;

            for (int i = 1; i < workload.length; i++) {
                if (workload[i] < workload[minIndex]) {
                    minIndex = i;
                }
            }

            result.get(minIndex).add(task);
            workload[minIndex] += task.weight;
        }

        /*
         * 3. 분배 결과 출력
         */

        StringBuilder output = new StringBuilder();

        output.append("[AI 업무 분배 제안]\n\n");

        for (int i = 0; i < Store.members.size(); i++) {

            output.append("· ")
                  .append(Store.members.get(i))
                  .append("\n");

            if (result.get(i).isEmpty()) {
                output.append("  배정된 업무 없음\n");
            }

            for (TaskAssignment a : result.get(i)) {

                output.append("  - ")
                      .append(a.task.title)
                      .append(" (난이도 ")
                      .append(scores[a.index][0])
                      .append("/5, 작업량 ")
                      .append(scores[a.index][1])
                      .append("/5)\n");
            }

            output.append("  예상 업무량: ")
                  .append(workload[i])
                  .append("\n\n");
        }

        output.append(
                "※ AI 분석을 기반으로 작성한 추천 결과입니다.\n"
              + "※ 실제 담당자는 아직 변경되지 않았습니다."
        );

        return output.toString();
    }

    /**
     * LLM 분석 결과를 배열로 변환한다.
     */
    private static int[][] parseAnalysis(String text, int taskCount) {

        try {
            int[][] scores = new int[taskCount][2];

            String[] lines = text.split("\\R");

            boolean[] checked = new boolean[taskCount];

            for (String line : lines) {

                line = line.trim();

                if (line.isEmpty() || !line.contains("|"))
                    continue;

                String[] parts = line.split("\\|");

                if (parts.length != 3)
                    continue;

                int index = Integer.parseInt(parts[0].trim());
                int difficulty = Integer.parseInt(parts[1].trim());
                int effort = Integer.parseInt(parts[2].trim());

                if (index < 0 || index >= taskCount)
                    continue;

                if (difficulty < 1 || difficulty > 5)
                    return null;

                if (effort < 1 || effort > 5)
                    return null;

                scores[index][0] = difficulty;
                scores[index][1] = effort;

                checked[index] = true;
            }

            for (boolean value : checked) {
                if (!value) return null;
            }

            return scores;

        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 업무와 계산된 작업량을 보관하는 내부 클래스.
     */
    private static class TaskAssignment {

        Store.Task task;
        int weight;
        int index;

        TaskAssignment(Store.Task task, int weight, int index) {
            this.task = task;
            this.weight = weight;
            this.index = index;
        }
    }

    /**
     * Store에 있는 팀원/업무/일정/인수인계를
     * LLM이 읽을 글로 만든다.
     */
    static String buildContext() {

        LocalDate today = LocalDate.now();

        String[] status = {"할 일", "진행 중", "완료"};

        StringBuilder sb = new StringBuilder(
                "[팀 데이터]\n오늘 날짜: " + today + "\n"
        );

        if (Store.current != null) {

            sb.append("프로젝트: ")
              .append(Store.current.name);

            if (Store.current.description != null
                    && !Store.current.description.isBlank()) {

                sb.append(" - ")
                  .append(Store.current.description);
            }

            sb.append(" (")
              .append(Store.current.start)
              .append(" ~ ")
              .append(Store.current.end)
              .append(")\n");
        }

        sb.append("팀원: ")
          .append(String.join(", ", Store.members))
          .append("\n\n업무:\n");

        if (Store.tasks.isEmpty())
            sb.append("(없음)\n");

        int n = 0;

        for (Store.Task t : Store.tasks) {

            if (++n > 50) break;

            sb.append("- ")
              .append(t.title)
              .append(" | 담당 ")
              .append(t.assignee)
              .append(" | 상태 ")
              .append(t.status >= 0 && t.status < status.length
                      ? status[t.status] : "알 수 없음")
              .append(" | 마감 ")
              .append(t.due);

            if (t.due != null && t.status != 2) {

                long left = t.due.toEpochDay()
                        - today.toEpochDay();

                sb.append(
                        left < 0
                        ? " (" + (-left) + "일 지남)"
                        : " (D-" + left + ")"
                );
            }

            sb.append("\n");
        }

        sb.append("\n일정:\n");

        List<Store.Event> evs =
                new ArrayList<>(Store.events);

        evs.sort(
                Comparator.comparing(
                        (Store.Event e) -> e.date
                ).thenComparing(e -> e.start)
        );

        if (evs.isEmpty())
            sb.append("(없음)\n");

        n = 0;

        for (Store.Event e : evs) {

            if (++n > 50) break;

            sb.append("- ")
              .append(e.date)
              .append(" ")
              .append(e.start)
              .append("-")
              .append(e.end)
              .append(" ")
              .append(e.title)
              .append(" (참여: ")
              .append(String.join(", ", e.people))
              .append(")\n");
        }

        sb.append("\n최근 인수인계:\n");

        if (Store.handovers.isEmpty())
            sb.append("(없음)\n");

        for (int i = Store.handovers.size() - 1, c = 0;
                i >= 0 && c < 5;
                i--, c++) {

            sb.append("- ")
              .append(Store.handovers.get(i))
              .append("\n");
        }

        return sb.toString();
    }
}
