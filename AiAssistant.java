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

    // 일반적인 프로젝트 질문에 사용하는 기본 프롬프트
    private static final String SYSTEM =
            "너는 대학생 팀 프로젝트 협업 도구의 AI 도우미야. "
          + "아래 [팀 데이터]를 근거로 한국어로 간결하고 정확하게 답해. "
          + "데이터에 없는 팀원, 업무, 일정, 기능, 구현 내용은 지어내지 마. "
          + "질문과 관련된 데이터만 골라서 답하고, 불필요한 정보를 길게 나열하지 마. "
          + "정보가 일부 부족하더라도 확인할 수 있는 내용부터 답하고 부족한 부분만 짧게 알려줘. "
          + "답변은 보통 10줄 이내로 작성해. "
          + "마크다운 기호(**, #, ```)는 쓰지 마. "
          + "항목을 나눌 땐 줄 앞에 '·'를 써.\n\n"

          + "[실제 지원 기능]\n"
          + "1. 프로젝트 및 팀 현황 조회\n"
          + "2. 신규 업무 분배 제안\n"
          + "3. 프로젝트 발표 예상 질문 생성\n\n"

          + "보고서 초안 작성이나 업무 시작일 추천은 현재 지원 기능이 아니므로 "
          + "지원한다고 안내하지 마.\n";

    // 업무 난이도 및 예상 작업량을 분석할 때 사용하는 프롬프트
    private static final String DISTRIBUTION_SYSTEM =
            "너는 대학생 팀 프로젝트의 업무 분석 도우미야. "
          + "각 업무의 난이도와 예상 작업량을 평가해. "
          + "난이도는 업무를 수행하는 데 필요한 기술적·사고적 어려움이고, "
          + "작업량은 업무를 끝내는 데 필요한 전체 노력과 시간의 정도야. "
          + "각 항목은 1~5 사이의 정수로 평가해. "
          + "1은 매우 낮음, 5는 매우 높음을 뜻해. "
          + "업무명, 담당자, 진행 상태, 마감일과 프로젝트 설명을 함께 고려해. "
          + "업무명이 간단하더라도 일반적인 대학생 팀 프로젝트의 업무 수준을 기준으로 합리적으로 판단해. "
          + "정보가 조금 부족하다는 이유만으로 분석을 중단하지 마. "
          + "업무의 의미를 전혀 파악할 수 없을 때만 분석을 중단해. "
          + "반드시 요청한 업무번호|난이도|작업량 형식으로만 출력해. "
          + "설명, 머리말, 마크다운, 코드 블록은 출력하지 마.\n";

    // 발표 예상 질문 생성에 사용하는 프롬프트
    private static final String QUESTION_SYSTEM =
            "너는 대학생 팀 프로젝트 발표를 준비시키는 조교야. "
          + "제공된 프로젝트 설명과 실제 팀 데이터를 바탕으로 발표 예상 질문을 만들어. "
          + "프로젝트의 주제와 목적, 구현 방식, 주요 기능, 업무 진행 현황을 반영해. "
          + "실제 데이터에 없는 기술이나 기능을 구현했다고 가정하지 마. "
          + "일반적인 질문만 나열하지 말고 이 프로젝트에 맞는 구체적인 질문을 만들어. "
          + "총 6~8개의 질문을 작성해. "
          + "기획 배경, 기능 및 구현, 데이터 관리, 문제점과 한계, 개선 방향을 골고루 포함해. "
          + "각 질문 아래에는 발표자가 준비할 답변의 핵심 방향을 한 문장으로 덧붙여. "
          + "프로젝트 데이터에 없는 내용은 사실처럼 단정하지 말고, 확인이 필요한 내용을 질문으로 만들어. "
          + "질문끼리 비슷한 내용이 반복되지 않게 해. "
          + "한국어로 작성하고 마크다운 기호(**, #, ```)는 사용하지 마.\n";

    /**
     * 질문 하나를 받아 답변을 돌려준다.
     */
    static synchronized String answer(String question) {
        try {
            if (question == null || question.trim().isEmpty()) {
                return "질문을 입력해 주세요.";
            }

            // 기능 소개는 LLM이 지원하지 않는 기능을 덧붙이지 않도록 직접 안내한다.
            if (isCapabilityQuestion(question)) {
                return capabilityAnswer();
            }

            if (llm == null) llm = new LlmClient();

            // 업무 분배 요청인지 확인
            if (isDistributionQuestion(question)) {
                return suggestTaskDistribution();
            }

            // 발표 예상 질문 요청인지 확인
            if (isExpectedQuestion(question)) {
                return generateExpectedQuestions();
            }

            String reply = llm.ask(
                    SYSTEM,
                    buildContext() + "\n[질문]\n" + question
            );

            return reply == null || reply.isBlank()
                    ? "답변이 비어 있어요. 질문을 조금 바꿔서 다시 물어봐 주세요."
                    : cleanReply(reply);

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
     * 현재 프로그램에서 실제로 제공하는 기능만 안내한다.
     * 기능 소개는 정해진 문구를 사용해 잘못된 기능 안내를 방지한다.
     */
    private static String capabilityAnswer() {
        return "제가 도와드릴 수 있는 기능은 다음과 같습니다.\n\n"
             + "1. 프로젝트 및 팀 현황 조회\n"
             + "   프로젝트 정보, 팀원, 등록된 업무와 진행 상태를 바탕으로 질문에 답변합니다.\n\n"
             + "2. 신규 업무 분배 제안\n"
             + "   신규 미배정 업무의 난이도와 작업량을 분석하고, 팀원들의 기존 미완료 업무량을 고려해 담당자를 추천합니다.\n\n"
             + "3. 프로젝트 발표 예상 질문 생성\n"
             + "   프로젝트 설명과 진행 데이터를 바탕으로 발표 평가자가 물어볼 만한 질문을 생성합니다.\n\n"
             + "※ 업무 분배는 추천 기능이며, 실제 담당자나 DB 내용은 변경하지 않습니다.";
    }

    // 기능 소개 요청인지 확인한다.
    private static boolean isCapabilityQuestion(String question) {
        String q = question.replaceAll("\\s+", "");

        return q.contains("할줄아는")
                || q.contains("할수있는")
                || q.contains("뭐할수")
                || q.contains("무슨기능")
                || q.contains("지원기능")
                || q.contains("기능소개")
                || q.contains("너의기능")
                || q.contains("기능이뭐")
                || q.contains("뭘도와")
                || q.contains("무엇을도와");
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
                || q.contains("업무할당")
                || q.contains("신규업무배정")
                || q.contains("새업무배정")
                || q.contains("업무분담");
    }

    // 발표 예상 질문 요청인지 확인한다.
    private static boolean isExpectedQuestion(String question) {
        String q = question.replaceAll("\\s+", "");

        return q.contains("예상질문")
                || q.contains("발표질문")
                || q.contains("질문생성")
                || q.contains("질문만들")
                || q.contains("질문뽑")
                || q.contains("교수님질문")
                || q.contains("발표때뭐물어");
    }

    /**
     * 프로젝트 데이터를 바탕으로 발표 예상 질문을 생성한다.
     */
    private static String generateExpectedQuestions() throws Exception {
        if (Store.current == null) {
            return "현재 선택된 프로젝트가 없습니다.";
        }

        String prompt =
                buildContext()
                + "\n[예상 질문 생성 요청]\n"
                + "현재 프로젝트를 대학 수업에서 발표한다고 가정하고 예상 질문을 6~8개 만들어 줘.\n"
                + "프로젝트의 실제 주제와 설명, 구현 방식, 등록된 업무 및 진행 상황을 반영해 줘.\n"
                + "기획 배경, 주요 기능과 구현, 데이터 관리, 문제점 및 한계를 골고루 다뤄 줘.\n"
                + "각 질문 아래에 발표자가 준비할 답변의 핵심 방향을 한 문장으로 덧붙여 줘.\n"
                + "실제 데이터에 없는 기술이나 기능을 구현했다고 가정하지 마.\n"
                + "일반적인 질문만 반복하지 말고 교수님이 발표 평가 중 물어볼 만한 구체적인 질문을 만들어 줘.";

        String result = llm.ask(QUESTION_SYSTEM, prompt);

        if (result == null || result.isBlank()) {
            return "예상 질문을 생성하지 못했어요. 잠시 후 다시 시도해 주세요.";
        }

        return "[프로젝트 발표 예상 질문]\n\n" + cleanReply(result);
    }

    /**
     * AI를 이용한 업무 난이도 및 작업량 분석,
     * Java를 이용한 팀원별 신규 업무 분배.
     */
    private static String suggestTaskDistribution() throws Exception {

        if (Store.current == null)
            return "현재 선택된 프로젝트가 없습니다.";

        if (Store.members.isEmpty())
            return "등록된 팀원이 없습니다.";

        if (Store.tasks.isEmpty())
            return "분배할 업무가 없습니다.";

        List<Store.Task> pendingTasks = new ArrayList<>();
        List<Store.Task> newTasks = new ArrayList<>();

        // 완료되지 않은 업무를 업무량 계산 대상으로 선택한다.
        // 담당자가 없는 업무만 신규 분배 대상으로 따로 모은다.
        for (Store.Task t : Store.tasks) {
            if (t.status != 2) {
                pendingTasks.add(t);

                if (isUnassigned(t.assignee)) {
                    newTasks.add(t);
                }
            }
        }

        if (pendingTasks.isEmpty())
            return "분배할 미완료 업무가 없습니다.";

        if (newTasks.isEmpty())
            return "새롭게 배정할 미완료 업무가 없습니다.\n"
                 + "담당자가 지정되지 않은 업무를 등록한 뒤 다시 시도해 주세요.";

        /*
         * 1. LLM에게 미완료 업무 전체의 난이도와 작업량 분석 요청
         *
         * 기존 담당 업무는 팀원별 업무량 계산에 사용하고,
         * 미배정 업무만 새롭게 분배한다.
         */

        StringBuilder prompt = new StringBuilder();

        prompt.append("[업무 분석 요청]\n");
        prompt.append("다음 미완료 업무 각각의 난이도와 예상 작업량을 분석해.\n");
        prompt.append("업무명, 현재 담당자, 상태, 마감일과 프로젝트 설명을 함께 고려해.\n");
        prompt.append("기존 담당 업무는 기존 업무량 계산에 사용할 자료이고, 미배정 업무는 새로 담당자를 추천할 대상이야.\n");
        prompt.append("정보가 조금 부족해도 일반적인 대학생 팀 프로젝트의 업무 수준을 기준으로 합리적으로 평가해.\n\n");

        for (int i = 0; i < pendingTasks.size(); i++) {
            Store.Task t = pendingTasks.get(i);

            prompt.append("업무번호: ").append(i)
                  .append("\n업무명: ").append(t.title)
                  .append("\n현재 담당자: ")
                  .append(isUnassigned(t.assignee) ? "미배정" : t.assignee)
                  .append("\n현재 상태: ")
                  .append(t.status == 0 ? "할 일" : t.status == 1 ? "진행 중" : "알 수 없음")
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
              + "모든 업무번호에 대해 한 줄씩 출력하고 설명이나 다른 문장은 추가하지 마."
        );

        String analysis = llm.ask(
                DISTRIBUTION_SYSTEM,
                buildContext() + "\n" + prompt
        );

        // AI 분석 결과를 Java에서 읽을 수 있도록 변환
        int[][] scores = parseAnalysis(analysis, pendingTasks.size());

        if (scores == null) {
            return "AI가 업무를 정확하게 분석하지 못했어요.\n"
                 + "잠시 후 다시 시도해 주세요.";
        }

        /*
         * 2. 팀원별 기존 미완료 업무량 계산
         *
         * 이미 담당자가 지정된 업무는 담당자를 유지하고 업무량만 계산한다.
         * 미배정 업무만 새롭게 배정한다.
         * 완료된 업무는 위에서 제외했다.
         */

        int[] workload = new int[Store.members.size()];

        List<TaskAssignment> assignments = new ArrayList<>();

        for (int i = 0; i < pendingTasks.size(); i++) {

            Store.Task t = pendingTasks.get(i);

            // 난이도와 작업량을 내부 계산에 활용
            int weight = scores[i][0] * scores[i][1];

            if (isUnassigned(t.assignee)) {
                // 담당자가 없는 업무만 신규 배정 목록에 추가
                assignments.add(new TaskAssignment(t, weight, i));
            } else {
                // 기존 담당 업무는 해당 팀원의 현재 업무량에 반영
                int memberIndex = Store.members.indexOf(t.assignee);

                if (memberIndex >= 0) {
                    workload[memberIndex] += weight;
                }
            }
        }

        // 작업량이 큰 신규 업무부터 먼저 배정
        assignments.sort(
                Comparator.comparingInt(
                        (TaskAssignment a) -> a.weight
                ).reversed()
        );

        // 팀원별 신규 업무 추천 결과
        List<List<TaskAssignment>> result = new ArrayList<>();

        for (int i = 0; i < Store.members.size(); i++) {
            result.add(new ArrayList<>());
        }

        // 각 신규 업무를 현재 누적 업무량이 가장 적은 팀원에게 추천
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

        output.append("[AI 신규 업무 분배 제안]\n\n");
        output.append("기존 담당 업무는 유지하고 미배정 업무만 추천했습니다.\n\n");

        for (int i = 0; i < Store.members.size(); i++) {

            output.append("· ")
                  .append(Store.members.get(i))
                  .append("\n");

            if (result.get(i).isEmpty()) {
                output.append("  신규 배정 업무 없음\n");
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

            output.append("  기존 업무 포함 예상 업무량: ")
                  .append(workload[i])
                  .append("\n\n");
        }

        output.append(
                "※ 완료된 업무는 업무량 계산에서 제외했습니다.\n"
              + "※ 기존 담당 업무와 담당자는 변경하지 않았습니다.\n"
              + "※ 추천 결과이며 실제 담당자와 DB 내용은 변경되지 않았습니다."
        );

        return output.toString();
    }

    // 담당자가 지정되지 않은 업무인지 확인한다.
    private static boolean isUnassigned(String assignee) {
        return assignee == null
                || assignee.isBlank()
                || assignee.equals("(미지정)")
                || assignee.equals("미지정")
                || assignee.equals("미배정");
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

    // Swing 채팅창에 마크다운 기호가 그대로 노출되는 것을 줄인다.
    private static String cleanReply(String text) {
        return text.trim()
                .replace("**", "")
                .replace("```", "")
                .replaceAll("(?m)^#{1,6}\\s*", "");
    }
}
