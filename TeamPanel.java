package javaproject_06;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.time.*;
import java.util.*;

class TeamPanel extends JPanel {
    LocalDate ws = LocalDate.now().with(DayOfWeek.MONDAY);
    JLabel lbl = new JLabel();
    JTable table = new JTable();

    TeamPanel() {
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));

        // 주간 일정 이동
        top.add(Store.cell("◀", e -> {
            ws = ws.minusWeeks(1);
            refresh();
        }));

        top.add(lbl);

        top.add(Store.cell("▶", e -> {
            ws = ws.plusWeeks(1);
            refresh();
        }));

        // 팀원 추가
        top.add(Store.btn("팀원 추가", e -> addMember()));

        // 팀원 수정
        top.add(Store.btn("팀원 수정", e -> editMember()));

        // 팀원 삭제
        top.add(Store.btn("팀원 삭제", e -> removeMember()));

        Store.UI.table(table);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);

        Store.listeners.add(this::refresh);
        refresh();
    }

    // =====================================
    // 팀원 추가
    // =====================================
    void addMember() {
        if (!Store.ready()) return;

        JTextField name = new JTextField();
        JTextField sid = new JTextField();
        JTextField role = new JTextField("팀원");

        Object[] msg = {
            "팀원 이름", name,
            "학번", sid,
            "역할", role
        };

        if (JOptionPane.showConfirmDialog(
                this, msg, "팀원 추가",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        String n = name.getText().trim();
        String s = sid.getText().trim();
        String r = role.getText().trim();

        if (n.isEmpty() || s.isEmpty()) {
            Store.msg("이름과 학번을 입력해 주세요.");
            return;
        }

        if (s.length() > 20) {
            Store.msg("학번은 20자 이하로 입력해 주세요.");
            return;
        }

        if (Store.members.contains(n)) {
            Store.msg("이미 있는 이름이에요.");
            return;
        }

        if (Store.studentIds.containsValue(s)) {
            Store.msg("이미 등록된 학번이에요.");
            return;
        }

        Store.studentIds.put(n, s);
        Store.roles.put(n, r.isEmpty() ? "팀원" : r);
        Store.members.add(n);

        Store.changed();
    }

    // =====================================
    // 팀원 수정
    // =====================================
    void editMember() {
        if (!Store.ready()) return;

        int row = table.getSelectedRow();

        if (row == -1 || row >= Store.members.size()) {
            Store.msg("수정할 팀원을 선택해 주세요.");
            return;
        }

        String oldName = Store.members.get(row);

        JTextField name = new JTextField(oldName);
        JTextField sid = new JTextField(
            Store.studentIds.getOrDefault(oldName, "")
        );
        JTextField role = new JTextField(
            Store.roles.getOrDefault(oldName, "팀원")
        );

        Object[] msg = {
            "팀원 이름", name,
            "학번", sid,
            "역할", role
        };

        if (JOptionPane.showConfirmDialog(
                this, msg, "팀원 수정",
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;

        String newName = name.getText().trim();
        String newSid = sid.getText().trim();
        String newRole = role.getText().trim();

        if (newName.isEmpty() || newSid.isEmpty()) {
            Store.msg("이름과 학번을 입력해 주세요.");
            return;
        }

        if (newSid.length() > 20) {
            Store.msg("학번은 20자 이하로 입력해 주세요.");
            return;
        }

        if (!oldName.equals(newName) && Store.members.contains(newName)) {
            Store.msg("이미 있는 이름이에요.");
            return;
        }

        for (String member : Store.members) {
            if (!member.equals(oldName)
                    && newSid.equals(Store.studentIds.get(member))) {
                Store.msg("이미 등록된 학번이에요.");
                return;
            }
        }

        try {
            Db.updateMember(
                Store.current.id,
                oldName,
                newName,
                newSid,
                newRole.isEmpty() ? "팀원" : newRole
            );

            // DB에서 최신 팀원 및 업무 정보 다시 불러오기
            Db.loadInto(Store.current);
            Store.refreshViews();

            Store.msg("팀원 정보가 수정되었습니다.");

        } catch (Exception ex) {
            Store.msg("팀원 수정 실패: " + ex.getMessage());
        }
    }

    // =====================================
    // 팀원 삭제
    // =====================================
    void removeMember() {
        if (!Store.ready()) return;

        int row = table.getSelectedRow();

        if (row == -1 || row >= Store.members.size()) {
            Store.msg("삭제할 팀원을 선택해 주세요.");
            return;
        }

        String name = Store.members.get(row);

        int answer = JOptionPane.showConfirmDialog(
            this,
            name + " 팀원을 삭제하시겠습니까?\n"
            + "해당 팀원에게 배정된 업무는 미지정 상태로 변경됩니다.",
            "팀원 삭제",
            JOptionPane.YES_NO_OPTION
        );

        if (answer != JOptionPane.YES_OPTION) return;

        try {
            Db.deleteMember(Store.current.id, name);

            // DB에서 최신 정보 다시 불러오기
            Db.loadInto(Store.current);
            Store.refreshViews();

            Store.msg("팀원이 삭제되었습니다.");

        } catch (Exception ex) {
            Store.msg("팀원 삭제 실패: " + ex.getMessage());
        }
    }

    // =====================================
    // 주간 일정표 갱신
    // =====================================
    void refresh() {
        lbl.setText(ws + " ~ " + ws.plusDays(6) + " 주간 일정");

        String[] cols = new String[8];
        cols[0] = "팀원";

        for (int i = 0; i < 7; i++) {
            LocalDate d = ws.plusDays(i);
            cols[i + 1] = d.getMonthValue() + "/"
                        + d.getDayOfMonth() + " "
                        + "월화수목금토일".charAt(i);
        }

        DefaultTableModel mo = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };

        for (String p : Store.members) {
            Object[] row = new Object[8];

            String sid = Store.studentIds.get(p);
            String role = Store.roles.get(p);

            row[0] = (sid == null && role == null) ? p
                : "<html><b>" + p + "</b><br><font size=2 color=gray>"
                + (sid == null ? "" : sid)
                + (role == null ? "" : " · " + role)
                + "</font></html>";

            for (int i = 0; i < 7; i++) {
                StringBuilder sb = new StringBuilder();

                for (Store.Event e : Store.on(ws.plusDays(i))) {
                    if (e.people.contains(p)) {
                        sb.append(e.start)
                          .append(" ")
                          .append(e.title)
                          .append("<br>");
                    }
                }

                row[i + 1] = sb.length() == 0
                    ? ""
                    : "<html>" + sb + "</html>";
            }

            mo.addRow(row);
        }

        table.setModel(mo);
    }
}
