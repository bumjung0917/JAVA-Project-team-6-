package javaproject_06;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

class AiAssistant {

    private static LlmClient llm;

    private static final String SYSTEM =
            "너는 대학생 팀 프로젝트 협업 도구의 AI 도우미야. "
          + "아래 [팀 데이터]를 근거로 한국어로 간결하고 정확하게 답해. "
          + "데이터에 없는 팀원, 업무, 일정, 기능, 구현 내용은 지어내지 마. "
          + "질문과 관련된 데이터만 골라서 답하고, 불필요한 정보를 길게 나열하지 마. "
          + "정보가 일부 부족하더라도 확인할 수 있는 내용부터 답해. "
          + "답변은 보통 10줄 이내로 작성해. "
          + "마크다운 기호(**, #, ```)는 쓰지 마. "
          + "항목을 나눌 땐 줄 앞에 '·'를 써.\n\n"

          + "[실제 지원 기능]\n"
          + "1. 프로젝트 및 팀 현황 조회\n"
          + "2. 신규 업무 분배 제안\n"
          + "3. 프로젝트 발표 예상 질문 생성\n\n";

    private static final String DISTRIBUTION_SYSTEM =
            "너는 대학생 팀 프로젝트의 업무 분석 도우미야. "
          + "각 업무의 난이도와 예상 작업량을 평가해. "
          + "난이도와 작업량은 1~5 사이의 정수로 평가해. "
          + "업무명, 담당자, 진행 상태, 마감일과 프로젝트 설명을 함께 고려해. "
          + "정보가 조금 부족해도 합리적으로 판단해. "
          + "반드시 업무번호|난이도|작업량 형식으로만 출력해. "
          + "설명, 머리말, 마크다운은 출력하지 마.\n";

    private static final String QUESTION_SYSTEM =
            "너는 대학생 팀 프로젝트 발표를 준비시키는 조교야. "
          + "제공된 프로젝트 설명과 실제 팀 데이터를 바탕으로 발표 예상 질문을 만들어. "
          + "프로젝트의 주제와 목적, 구현 방식, 주요 기능, 업무 진행 현황을 반영해. "
          + "실제 데이터에 없는 기술이나 기능을 구현했다고 가정하지 마. "
          + "총 6~8개의 질문을 작성해. "
          + "각 질문 아래에는 발표자가 준비할 답변의 핵심 방향을 한 문장으로 덧붙여. "
          + "질문끼리 비슷한 내용이 반복되지 않게 해. "
          + "한국어로 작성하고 마크다운 기호는 사용하지 마.\n";

    // 질문 처리
    static synchronized String answer(String question) {

        try {

            if (question == null || question.trim().isEmpty()) {
                return "질문을 입력해 주세요.";
            }

            if (isCapabilityQuestion(question)) {
                return capabilityAnswer();
            }

            // 프로젝트 및 업무 현황 조회
            if (isProjectStatusQuestion(question)) {
                return generateProjectStatus();
            }

            if (llm == null) {
                llm = new LlmClient();
            }

            // 신규 업무 분배
            if (isDistributionQuestion(question)) {
                return suggestTaskDistribution();
            }

            // 발표 예상 질문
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

    // 지원 기능 안내
    private static String capabilityAnswer() {

        return "제가 도와드릴 수 있는 기능은 다음과 같습니다.\n\n"
             + "1. 프로젝트 및 현황 업무 조회\n"
             + "   전체 완료율, 업무별 담당자, 진행 상태, 마감일과 긴급 업무를 확인합니다.\n\n"
             + "2. 신규 업무 분배 제안\n"
             + "   신규 미배정 업무의 난이도와 작업량을 분석하고 담당자를 추천합니다.\n\n"
             + "3. 프로젝트 발표 예상 질문 생성\n"
             + "   프로젝트 설명과 진행 데이터를 바탕으로 발표 예상 질문을 생성합니다.\n\n"
             + "※ 업무 분배는 추천 기능이며 실제 담당자는 변경하지 않습니다.";
    }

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

    // 프로젝트 현황 조회 요청 확인
    private static boolean isProjectStatusQuestion(String question) {

        String q = question.replaceAll("\\s+", "");

        return q.contains("프로젝트현황")
                || q.contains("업무현황조회")
                || q.contains("현황업무조회")
                || q.contains("전체업무현황")
                || q.contains("업무진행현황")
                || q.contains("프로젝트진행현황")
                || q.contains("업무조회")
                || q.contains("진행상황조회");
    }

    // 프로젝트 현황 직접 계산
    private static String generateProjectStatus() {

        if (Store.current == null) {
            return "현재 선택된 프로젝트가 없습니다.";
        }

        LocalDate today = LocalDate.now();

        List<Store.Task> tasks = new ArrayList<>(Store.tasks);

        int total = tasks.size();
        int completed = 0;
        int inProgress = 0;
        int todo = 0;
        int overdue = 0;

        for (Store.Task t : tasks) {

            if (t.status == 2) {
                completed++;
            } else if (t.status == 1) {
                inProgress++;
            } else {
                todo++;
            }

            if (t.status != 2 && t.due != null
                    && t.due.isBefore(today)) {
                overdue++;
            }
        }

        int percent = Store.percent(completed, total);

        // 마감일이 가까운 순서로 정렬
        tasks.sort(
                Comparator.comparing(
                        (Store.Task t) -> t.due,
                        Comparator.nullsLast(Comparator.naturalOrder())
                )
        );

        StringBuilder result = new StringBuilder();

        result.append("[프로젝트 및 업무 현황]\n\n");

        result.append("프로젝트: ")
              .append(Store.current.name)
              .append("\n");

        result.append("전체 업무: ")
              .append(total)
              .append("개\n");

        result.append("완료: ")
              .append(completed)
              .append("개\n");

        result.append("진행 중: ")
              .append(inProgress)
              .append("개\n");

        result.append("할 일: ")
              .append(todo)
              .append("개\n");

        result.append("기한 초과: ")
              .append(overdue)
              .append("개\n");

        result.append("전체 완료율: ")
              .append(percent)
              .append("%\n");

        result.append("\n[업무별 현황]\n");

        if (tasks.isEmpty()) {
            result.append("등록된 업무가 없습니다.\n");
            return result.toString();
        }

        for (Store.Task t : tasks) {

            String owner = t.assignee == null
                    || t.assignee.isBlank()
                    ? "미지정" : t.assignee;

            String status;

            if (t.status == 2) {
                status = "완료";
            } else if (t.status == 1) {
                status = "진행 중";
            } else {
                status = "할 일";
            }

            result.append("\n· ")
                  .append(t.title)
                  .append("\n");

            result.append("  담당자: ")
                  .append(owner)
                  .append("\n");

            result.append("  진행 상태: ")
                  .append(status)
                  .append("\n");

            result.append("  마감일: ");

            if (t.due == null) {

                result.append("미설정\n");

            } else {

                long days = ChronoUnit.DAYS.between(today, t.due);

                result.append(t.due)
                      .append(" (");

                if (t.status == 2) {
                    result.append("완료된 업무");
                } else if (days < 0) {
                    result.append(Math.abs(days))
                          .append("일 지연");
                } else if (days == 0) {
                    result.append("오늘 마감");
                } else {
                    result.append("D-")
                          .append(days);
                }

                result.append(")\n");
            }
        }

        // 긴급 업무 표시
        result.append("\n[우선 확인이 필요한 업무]\n");

        List<Store.Task> urgent = new ArrayList<>();

        for (Store.Task t : tasks) {

            if (t.status != 2 && t.due != null) {
                urgent.add(t);
            }
        }

        if (urgent.isEmpty()) {

            result.append("마감일이 설정된 미완료 업무가 없습니다.\n");

        } else {

            urgent.sort(
                    Comparator.comparing(t -> t.due)
            );

            int count = Math.min(3, urgent.size());

            for (int i = 0; i < count; i++) {

                Store.Task t = urgent.get(i);

                long days = ChronoUnit.DAYS.between(today, t.due);

                result.append("· ")
                      .append(t.title)
                      .append(" - ");

                if (days < 0) {
                    result.append(Math.abs(days))
                          .append("일 지연");
                } else if (days == 0) {
                    result.append("오늘 마감");
                } else {
                    result.append("D-")
                          .append(days);
                }

                result.append("\n");
            }
        }

        result.append("\n※ 완료율은 완료된 업무 수를 전체 업무 수로 나누어 계산했습니다.");

        return result.toString();
    }

    // 신규 업무 분배 요청 확인
    private static boolean isDistributionQuestion(String question) {

        String q = question.replaceAll("\\s+", "");

        return q.contains("업무분배")
                || q.contains("업무배분")
                || q.contains("일분배")
                || q.contains("업무나눠")
                || q.contains("업무나누")
                || q.contains("업무할당")
                || q.contains("업무분담")
                || q.contains("신규업무")
                || q.contains("미지정업무")
                || q.contains("미배정업무")
                || q.contains("담당자추천")
                || q.contains("누구한테지정")
                || q.contains("누구에게지정")
                || q.contains("누구한테배정")
                || q.contains("누구에게배정")
                || q.contains("누구한테맡")
                || q.contains("누구에게맡")
                || q.contains("누가맡")
                || q.contains("담당자정해")
                || (q.contains("누구") &&
                    (q.contains("지정") || q.contains("배정")
                    || q.contains("맡") || q.contains("담당")));
    }

    // 발표 예상 질문 요청 확인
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

    // 발표 예상 질문 생성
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
                + "실제 데이터에 없는 기술이나 기능을 구현했다고 가정하지 마.\n";

        String result = llm.ask(QUESTION_SYSTEM, prompt);

        if (result == null || result.isBlank()) {
            return "예상 질문을 생성하지 못했어요. 잠시 후 다시 시도해 주세요.";
        }

        return "[프로젝트 발표 예상 질문]\n\n" + cleanReply(result);
    }

    // 신규 업무 분배
    private static String suggestTaskDistribution() throws Exception {

        if (Store.current == null) {
            return "현재 선택된 프로젝트가 없습니다.";
        }

        if (Store.members.isEmpty()) {
            return "등록된 팀원이 없습니다.";
        }

        if (Store.tasks.isEmpty()) {
            return "분배할 업무가 없습니다.";
        }

        List<Store.Task> pendingTasks = new ArrayList<>();
        List<Store.Task> newTasks = new ArrayList<>();

        for (Store.Task t : Store.tasks) {

            if (t.status != 2) {

                pendingTasks.add(t);

                if (isUnassigned(t.assignee)) {
                    newTasks.add(t);
                }
            }
        }

        if (pendingTasks.isEmpty()) {
            return "분배할 미완료 업무가 없습니다.";
        }

        if (newTasks.isEmpty()) {
            return "새롭게 배정할 미완료 업무가 없습니다.\n"
                 + "담당자가 지정되지 않은 업무를 등록한 뒤 다시 시도해 주세요.";
        }

        StringBuilder prompt = new StringBuilder();

        prompt.append("[업무 분석 요청]\n");
        prompt.append("다음 미완료 업무 각각의 난이도와 예상 작업량을 분석해.\n");
        prompt.append("업무명, 현재 담당자, 상태, 마감일과 프로젝트 설명을 함께 고려해.\n");
        prompt.append("기존 담당 업무는 기존 업무량 계산에 사용할 자료이고, 미배정 업무는 새로 담당자를 추천할 대상이야.\n\n");

        for (int i = 0; i < pendingTasks.size(); i++) {

            Store.Task t = pendingTasks.get(i);

            prompt.append("업무번호: ").append(i)
                  .append("\n업무명: ").append(t.title)
                  .append("\n현재 담당자: ")
                  .append(isUnassigned(t.assignee) ? "미배정" : t.assignee)
                  .append("\n현재 상태: ")
                  .append(t.status == 0 ? "할 일" : "진행 중")
                  .append("\n마감일: ").append(t.due)
                  .append("\n\n");
        }

        prompt.append(
                "분석 결과는 반드시 다음 형식으로만 작성해.\n"
              + "업무번호|난이도(1~5)|작업량(1~5)\n"
              + "예시:\n"
              + "0|3|2\n"
              + "1|5|4\n"
              + "모든 업무번호에 대해 한 줄씩 출력하고 설명은 추가하지 마."
        );

        String analysis = llm.ask(
                DISTRIBUTION_SYSTEM,
                buildContext() + "\n" + prompt
        );

        int[][] scores = parseAnalysis(analysis, pendingTasks.size());

        if (scores == null) {
            return "AI가 업무를 정확하게 분석하지 못했어요.\n잠시 후 다시 시도해 주세요.";
        }

        int[] workload = new int[Store.members.size()];
        int[] existingWorkload = new int[Store.members.size()];
        int[] newWorkload = new int[Store.members.size()];

        List<TaskAssignment> assignments = new ArrayList<>();

        for (int i = 0; i < pendingTasks.size(); i++) {

            Store.Task t = pendingTasks.get(i);

            int weight = scores[i][0] * scores[i][1];

            if (isUnassigned(t.assignee)) {

                assignments.add(new TaskAssignment(t, weight, i));

            } else {

                int memberIndex = Store.members.indexOf(t.assignee);

                if (memberIndex >= 0) {
                    workload[memberIndex] += weight;
                }
            }
        }

        existingWorkload = workload.clone();

        assignments.sort(
                Comparator.comparingInt(
                        (TaskAssignment a) -> a.weight
                ).reversed()
        );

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

            newWorkload[minIndex] += task.weight;
            workload[minIndex] += task.weight;
        }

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

            output.append("  기존 업무량: ")
                  .append(existingWorkload[i])
                  .append("점\n");

            output.append("  신규 배정 업무량: ")
                  .append(newWorkload[i])
                  .append("점\n");

            output.append("  최종 예상 업무량: ")
                  .append(workload[i])
                  .append("점\n\n");
        }

        output.append(
                "※ 완료된 업무는 업무량 계산에서 제외했습니다.\n"
              + "※ 기존 담당 업무와 담당자는 변경하지 않았습니다.\n"
              + "※ 추천 결과이며 실제 담당자와 DB 내용은 변경되지 않습니다."
        );

        return output.toString();
    }

    private static boolean isUnassigned(String assignee) {

        return assignee == null
                || assignee.isBlank()
                || assignee.equals("(미지정)")
                || assignee.equals("미지정")
                || assignee.equals("미배정");
    }

    // AI 분석 결과 변환
    private static int[][] parseAnalysis(String text, int taskCount) {

        try {

            int[][] scores = new int[taskCount][2];

            String[] lines = text.split("\\R");

            boolean[] checked = new boolean[taskCount];

            for (String line : lines) {

                line = line.trim();

                if (line.isEmpty() || !line.contains("|")) {
                    continue;
                }

                String[] parts = line.split("\\|");

                if (parts.length != 3) {
                    continue;
                }

                int index = Integer.parseInt(parts[0].trim());
                int difficulty = Integer.parseInt(parts[1].trim());
                int effort = Integer.parseInt(parts[2].trim());

                if (index < 0 || index >= taskCount) {
                    continue;
                }

                if (difficulty < 1 || difficulty > 5
                        || effort < 1 || effort > 5) {
                    return null;
                }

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

    // 팀 데이터 생성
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

        if (Store.tasks.isEmpty()) {
            sb.append("(없음)\n");
        }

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

                long left = ChronoUnit.DAYS.between(today, t.due);

                sb.append(
                        left < 0
                        ? " (" + (-left) + "일 지남)"
                        : " (D-" + left + ")"
                );
            }

            sb.append("\n");
        }

        sb.append("\n일정:\n");

        List<Store.Event> evs = new ArrayList<>(Store.events);

        evs.sort(
                Comparator.comparing(
                        (Store.Event e) -> e.date
                ).thenComparing(e -> e.start)
        );

        if (evs.isEmpty()) {
            sb.append("(없음)\n");
        }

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

        if (Store.handovers.isEmpty()) {
            sb.append("(없음)\n");
        }

        for (int i = Store.handovers.size() - 1, c = 0;
                i >= 0 && c < 5;
                i--, c++) {

            sb.append("- ")
              .append(Store.handovers.get(i))
              .append("\n");
        }

        return sb.toString();
    }

    private static String cleanReply(String text) {

        return text.trim()
                .replace("**", "")
                .replace("```", "")
                .replaceAll("(?m)^#{1,6}\\s*", "");
    }
}
