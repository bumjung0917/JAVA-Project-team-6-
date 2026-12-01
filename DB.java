package javaproject_06;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.*;

/**
 * MySQL(team_project)에서 읽고 쓰는 클래스. SQL은 전부 여기에 모여 있다.
 *
 * 테이블: project(프로젝트), team_member(팀원), task(업무)
 * 일정(캘린더)과 인수인계는 DB에 테이블이 없어서 지금은 메모리에만 저장된다.
 */
class Db {

    // ===== DB의 status 컬럼에 저장할 글자 (0 할 일, 1 진행 중, 2 완료) =====
    // 내 DB에서 다른 단어를 쓰고 있다면 아래 값만 바꾸면 된다. (읽을 때는 여러 표현을 알아서 인식함)
    static final String[] STATUS = {"WAITING", "IN_PROGRESS", "COMPLETED"};
    static final String DEFAULT_PRIORITY = "MEDIUM";   // 화면에서 추가한 업무의 priority 기본값

    // 현재 프로젝트의 "팀원 이름 → member_id", "이 프로그램이 알고 있는 task_id 목록"
    private static Map<String, Integer> memberIds = new HashMap<>();
    private static Set<Integer> knownTaskIds = new HashSet<>();
    private static final Map<String, Boolean> autoCache = new HashMap<>();

    // ---------------------------------------------------------------
    // 읽기
    // ---------------------------------------------------------------

    static List<Store.Project> loadProjects() throws SQLException {
        List<Store.Project> list = new ArrayList<>();
        String sql = "SELECT project_id, project_name, project_description, start_date, end_date "
                   + "FROM project ORDER BY project_id";
        try (Connection c = DBConnection.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Store.Project p = new Store.Project();
                p.id = rs.getInt("project_id");
                p.name = rs.getString("project_name");
                p.description = rs.getString("project_description");
                java.sql.Date s = rs.getDate("start_date"), e = rs.getDate("end_date");
                p.start = s == null ? null : s.toLocalDate();
                p.end = e == null ? null : e.toLocalDate();
                list.add(p);
            }
        }
        return list;
    }

    /** 프로젝트를 읽어서 Store.members / Store.tasks 를 그 프로젝트의 데이터로 바꾼다. */
    static void loadInto(Store.Project p) throws SQLException {
        Map<String, Integer> ids = new LinkedHashMap<>();    // 이름 → member_id
        Map<Integer, String> names = new HashMap<>();        // member_id → 이름
        Map<String, String> sids = new HashMap<>(), rls = new HashMap<>();   // 이름 → 학번 / 역할
        List<Store.Task> list = new ArrayList<>();
        Set<Integer> known = new HashSet<>();

        try (Connection c = DBConnection.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT member_id, member_name, student_id, member_role FROM team_member WHERE project_id = ? ORDER BY member_id")) {
                ps.setInt(1, p.id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String name = rs.getString("member_name");
                        ids.put(name, rs.getInt("member_id"));
                        names.put(rs.getInt("member_id"), name);
                        if (rs.getString("student_id") != null) sids.put(name, rs.getString("student_id"));
                        if (rs.getString("member_role") != null) rls.put(name, rs.getString("member_role"));
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT task_id, assigned_member_id, task_name, deadline, status "
                  + "FROM task WHERE project_id = ? ORDER BY task_id")) {
                ps.setInt(1, p.id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        java.sql.Date d = rs.getDate("deadline");
                        String who = names.get(rs.getInt("assigned_member_id"));   // NULL이면 0 → 못 찾음
                        Store.Task t = new Store.Task(rs.getString("task_name"),
                                who == null ? "(미지정)" : who,
                                d == null ? LocalDate.now() : d.toLocalDate());
                        t.id = rs.getInt("task_id");
                        t.status = statusFromDb(rs.getString("status"));
                        list.add(t);
                        known.add(t.id);
                    }
                }
            }
        }
        // 여기까지 오류 없이 읽었을 때만 화면 데이터를 교체
        memberIds = ids;
        knownTaskIds = known;
        Store.members.clear(); Store.members.addAll(ids.keySet());
        Store.studentIds.clear(); Store.studentIds.putAll(sids);
        Store.roles.clear(); Store.roles.putAll(rls);
        Store.tasks.clear();   Store.tasks.addAll(list);
    }

    // ---------------------------------------------------------------
    // 쓰기
    // ---------------------------------------------------------------

    /** 프로젝트와 그 프로젝트의 업무/팀원을 모두 지운다. (외래키 때문에 업무 → 팀원 → 프로젝트 순서) */
    static void deleteProject(Store.Project p) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                for (String table : new String[]{"task", "team_member", "project"}) {
                    try (PreparedStatement ps = c.prepareStatement("DELETE FROM " + table + " WHERE project_id = ?")) {
                        ps.setInt(1, p.id);
                        ps.executeUpdate();
                    }
                }
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }

    static int insertProject(Store.Project p) throws SQLException {
        try (Connection c = DBConnection.getConnection()) {
            return insert(c, "project", "project_id",
                    new String[]{"project_name", "project_description", "start_date", "end_date"},
                    new Object[]{p.name, p.description == null ? "" : p.description, p.start, p.end});
        }
    }

    /**
     * 화면(Store)의 팀원/업무 상태를 DB에 맞춘다. (새 팀원·새 업무 INSERT, 기존 업무 UPDATE, 지운 업무 DELETE)
     * 전부 하나의 트랜잭션이라서 중간에 실패하면 DB는 그대로 돌아간다.
     *
     * task 테이블에는 UNIQUE (project_id, assigned_member_id, task_order) 규칙이 있어서
     *  - 지운 업무를 먼저 삭제하고
     *  - task_order 는 "그 팀원의 다음 번호"로 넣고, 담당자가 바뀐 경우에만 새로 매긴다.
     */
    
 // 팀원 정보 수정
    static void updateMember(int projectId, String oldName,
                             String newName, String studentId,
                             String role) throws SQLException {

        String sql = "UPDATE team_member "
                   + "SET member_name = ?, student_id = ?, member_role = ? "
                   + "WHERE project_id = ? AND member_name = ?";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, newName);
            ps.setString(2, studentId);
            ps.setString(3, role);
            ps.setInt(4, projectId);
            ps.setString(5, oldName);

            ps.executeUpdate();
        }
    }

   
    // 팀원 삭제 및 해당 팀원의 업무 미지정 처리
    static void deleteMember(int projectId, String name) throws SQLException {

        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);

            try {
                int memberId = -1;

                // 1. 삭제할 팀원의 member_id 조회
                String findSql =
                    "SELECT member_id FROM team_member "
                  + "WHERE project_id = ? AND member_name = ?";

                try (PreparedStatement ps = c.prepareStatement(findSql)) {
                    ps.setInt(1, projectId);
                    ps.setString(2, name);

                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            memberId = rs.getInt("member_id");
                        }
                    }
                }

                if (memberId == -1) {
                    throw new SQLException("삭제할 팀원을 찾을 수 없습니다.");
                }

                // 2. 해당 팀원에게 배정된 업무를 미지정으로 변경
                String taskSql =
                    "UPDATE task SET assigned_member_id = NULL, task_order = NULL "
                  + "WHERE project_id = ? AND assigned_member_id = ?";

                try (PreparedStatement ps = c.prepareStatement(taskSql)) {
                    ps.setInt(1, projectId);
                    ps.setInt(2, memberId);
                    ps.executeUpdate();
                }

                // 3. 팀원 삭제
                String memberSql =
                    "DELETE FROM team_member "
                  + "WHERE project_id = ? AND member_id = ?";

                try (PreparedStatement ps = c.prepareStatement(memberSql)) {
                    ps.setInt(1, projectId);
                    ps.setInt(2, memberId);

                    if (ps.executeUpdate() == 0) {
                        throw new SQLException("팀원 삭제에 실패했습니다.");
                    }
                }

                c.commit();

            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
    }
    static void save(Store.Project p, List<String> members, List<Store.Task> tasks) throws SQLException {
        Map<String, Integer> newMembers = new HashMap<>();
        Map<String, String> newStudentIds = new HashMap<>();
        Map<Store.Task, Integer> newTaskIds = new HashMap<>();
        Set<Integer> now = new HashSet<>();
        for (Store.Task t : tasks) if (t.id != 0) now.add(t.id);

        try (Connection c = DBConnection.getConnection()) {
            c.setAutoCommit(false);
            try {
                // 1) 새 팀원
                for (String name : members) {
                    if (!memberIds.containsKey(name) && !newMembers.containsKey(name)) {
                        // team_member 에는 UNIQUE (project_id, student_id) 규칙이 있어서 학번이 겹치면 안 된다.
                        // 화면에서 입력한 학번을 쓰고, 없으면 겹치지 않는 임시 학번(TMP...)을 만든다.
                        String sid = Store.studentIds.get(name);
                        if (sid == null || sid.isBlank()) sid = placeholderStudentId(newStudentIds);
                        String role = Store.roles.get(name);
                        newMembers.put(name, insert(c, "team_member", "member_id",
                                new String[]{"project_id", "student_id", "member_name", "member_role"},
                                new Object[]{p.id, sid, name, role == null ? "팀원" : role}));
                        newStudentIds.put(name, sid);
                    }
                }
                // 2) 화면에서 지운 업무 삭제 (이 프로그램이 알고 있던 것 중 사라진 것만)
                for (int id : knownTaskIds) {
                    if (!now.contains(id)) {
                        try (PreparedStatement ps = c.prepareStatement("DELETE FROM task WHERE task_id = ?")) {
                            ps.setInt(1, id);
                            ps.executeUpdate();
                        }
                    }
                }
                // 3) 업무: id가 0이면 새 업무(INSERT), 아니면 수정(UPDATE)
                for (Store.Task t : tasks) {
                    Integer who = memberIds.get(t.assignee);
                    if (who == null) who = newMembers.get(t.assignee);   // 방금 추가한 팀원일 수 있음
                    if (t.id == 0) {
                        int id = insert(c, "task", "task_id",
                                new String[]{"project_id", "assigned_member_id", "task_order", "task_name",
                                             "description", "deadline", "status", "priority", "estimated_hours"},
                                new Object[]{p.id, who, nextOrder(c, p.id, who), t.title, "", t.due,
                                             STATUS[t.status], DEFAULT_PRIORITY, 0.0});
                        newTaskIds.put(t, id);
                        now.add(id);
                    } else {
                        boolean newOwner = !Objects.equals(currentAssignee(c, t.id), who);
                        String sql = "UPDATE task SET assigned_member_id = ?, task_name = ?, deadline = ?, status = ?"
                                   + (newOwner ? ", task_order = ?" : "") + " WHERE task_id = ?";
                        try (PreparedStatement ps = c.prepareStatement(sql)) {
                            int i = 1;
                            setValue(ps, i++, who); setValue(ps, i++, t.title);
                            setValue(ps, i++, t.due); setValue(ps, i++, STATUS[t.status]);
                            if (newOwner) setValue(ps, i++, nextOrder(c, p.id, who));
                            setValue(ps, i, t.id);
                            ps.executeUpdate();
                        }
                    }
                }
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        }
        // 커밋까지 성공했을 때만 메모리의 id 정보를 갱신
        memberIds.putAll(newMembers);
        Store.studentIds.putAll(newStudentIds);
        for (String name : newMembers.keySet()) Store.roles.putIfAbsent(name, "팀원");
        newTaskIds.forEach((t, id) -> t.id = id);
        knownTaskIds = now;
    }

    private static String placeholderStudentId(Map<String, String> alsoUsed) {
        String s;
        do { s = "TMP" + (System.nanoTime() % 100000000L); }
        while (Store.studentIds.containsValue(s) || alsoUsed.containsValue(s));
        return s;
    }

    /** 그 프로젝트에서 이 팀원(null이면 담당자 없음)의 다음 task_order 번호 */
    private static int nextOrder(Connection c, int projectId, Integer memberId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(MAX(task_order), 0) + 1 FROM task WHERE project_id = ? AND assigned_member_id <=> ?")) {
            ps.setInt(1, projectId);
            setValue(ps, 2, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** DB에 저장돼 있는 현재 담당자 (없거나 NULL이면 null) */
    private static Integer currentAssignee(Connection c, int taskId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT assigned_member_id FROM task WHERE task_id = ?")) {
            ps.setInt(1, taskId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                int v = rs.getInt(1);
                return rs.wasNull() ? null : v;
            }
        }
    }

    // ---------------------------------------------------------------
    // 도우미
    // ---------------------------------------------------------------

    /** status 글자 → 0/1/2 (여러 표현을 인식) */
    static int statusFromDb(String v) {
        String s = v == null ? "" : v.trim().toUpperCase().replace(' ', '_');
        if (s.equals("DONE") || s.equals("COMPLETE") || s.equals("COMPLETED") || s.equals("완료")) return 2;
        if (s.equals("IN_PROGRESS") || s.equals("DOING") || s.equals("진행중") || s.equals("진행_중")) return 1;
        return 0;
    }

    /**
     * INSERT 하고 새 id를 돌려준다.
     * id 컬럼이 AUTO_INCREMENT가 아니면 MAX(id)+1 을 직접 넣는다.
     */
    private static int insert(Connection c, String table, String idCol, String[] cols, Object[] vals) throws SQLException {
        boolean auto = isAutoIncrement(c, table, idCol);
        List<String> names = new ArrayList<>(Arrays.asList(cols));
        List<Object> values = new ArrayList<>(Arrays.asList(vals));
        int newId = 0;
        if (!auto) {
            try (Statement st = c.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(" + idCol + "), 0) + 1 FROM " + table)) {
                rs.next();
                newId = rs.getInt(1);
            }
            names.add(0, idCol);
            values.add(0, newId);
        }
        String sql = "INSERT INTO " + table + " (" + String.join(", ", names) + ") VALUES ("
                   + "?, ".repeat(names.size() - 1) + "?)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            for (int i = 0; i < values.size(); i++) setValue(ps, i + 1, values.get(i));
            ps.executeUpdate();
            if (auto) {
                try (ResultSet k = ps.getGeneratedKeys()) {
                    k.next();
                    newId = k.getInt(1);
                }
            }
        }
        return newId;
    }

    private static boolean isAutoIncrement(Connection c, String table, String col) throws SQLException {
        String key = table + "." + col;
        Boolean cached = autoCache.get(key);
        if (cached != null) return cached;
        boolean auto = false;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT EXTRA FROM information_schema.COLUMNS "
              + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?")) {
            ps.setString(1, table);
            ps.setString(2, col);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) auto = rs.getString(1) != null && rs.getString(1).toLowerCase().contains("auto_increment");
            }
        }
        autoCache.put(key, auto);
        return auto;
    }

    private static void setValue(PreparedStatement ps, int i, Object v) throws SQLException {
        if (v == null) ps.setNull(i, Types.NULL);
        else if (v instanceof LocalDate) ps.setDate(i, java.sql.Date.valueOf((LocalDate) v));
        else ps.setObject(i, v);
    }
}
