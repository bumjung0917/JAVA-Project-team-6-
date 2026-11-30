package javaproject_06;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.time.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

// ===== 팀원 (팀원 관리 + 주간 일정표) =====
class TeamPanel extends JPanel {
    LocalDate ws = LocalDate.now().with(DayOfWeek.MONDAY);
    JLabel lbl = new JLabel(); JTable table = new JTable();

    TeamPanel() {
        setLayout(new BorderLayout(0, 8)); setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(Store.cell("◀", e -> { ws = ws.minusWeeks(1); refresh(); }));
        top.add(lbl);
        top.add(Store.cell("▶", e -> { ws = ws.plusWeeks(1); refresh(); }));
        top.add(Store.btn("팀원 추가", e -> {
            if (!Store.ready()) return;
            JTextField name = new JTextField(), sid = new JTextField();
            Object[] msg = {"팀원 이름", name, "학번 (프로젝트 안에서 겹치면 안 돼요)", sid};
            if (JOptionPane.showConfirmDialog(this, msg, "팀원 추가", JOptionPane.OK_CANCEL_OPTION) != 0) return;
            String n = name.getText().trim(), s = sid.getText().trim();
            if (n.isEmpty() || s.isEmpty()) { Store.msg("이름과 학번을 모두 입력해 주세요"); return; }
            if (s.length() > 20) { Store.msg("학번은 20자 이하로 입력해 주세요"); return; }
            if (Store.members.contains(n)) { Store.msg("이미 있는 이름이에요"); return; }
            if (Store.studentIds.containsValue(s)) { Store.msg("이미 등록된 학번이에요"); return; }
            Store.studentIds.put(n, s);
            Store.members.add(n); Store.changed();
        }));
        Store.UI.table(table);
        add(top, BorderLayout.NORTH); add(new JScrollPane(table), BorderLayout.CENTER);
        Store.listeners.add(this::refresh); refresh();
    }

    void refresh() {
        lbl.setText(ws + " ~ " + ws.plusDays(6) + " 주간 일정");
        String[] cols = new String[8]; cols[0] = "팀원";
        for (int i = 0; i < 7; i++) { LocalDate d = ws.plusDays(i); cols[i + 1] = d.getMonthValue() + "/" + d.getDayOfMonth() + " " + "월화수목금토일".charAt(i); }
        DefaultTableModel mo = new DefaultTableModel(cols, 0) { public boolean isCellEditable(int r, int c) { return false; } };
        for (String p : Store.members) {
            Object[] row = new Object[8];
            String sid = Store.studentIds.get(p), role = Store.roles.get(p);
            row[0] = (sid == null && role == null) ? p
                    : "<html><b>" + p + "</b><br><font size=2 color=gray>" + (sid == null ? "" : sid)
                      + (role == null ? "" : " · " + role) + "</font></html>";
            for (int i = 0; i < 7; i++) {
                StringBuilder sb = new StringBuilder();
                for (Store.Event e : Store.on(ws.plusDays(i))) if (e.people.contains(p)) sb.append(e.start).append(" ").append(e.title).append("<br>");
                row[i + 1] = sb.length() == 0 ? "" : "<html>" + sb + "</html>";
            }
            mo.addRow(row);
        }
        table.setModel(mo);
    }
}
