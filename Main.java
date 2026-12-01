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

// ===== 메인 프레임 =====
public class Main extends JFrame {
    CardLayout cl = new CardLayout(); JPanel center = new JPanel(cl);
    String[] names = {"홈", "챗봇", "프로젝트", "진행률", "팀원", "캘린더"};
    SideButton[] navs = new SideButton[names.length];

    Main() {
        super("팀플 협업");
        setDefaultCloseOperation(EXIT_ON_CLOSE); setSize(1100, 720); setLocationRelativeTo(null);
        ChatbotPanel bot = new ChatbotPanel();
        HomePanel home = new HomePanel(q -> { select(1); bot.ask(q); });
        JPanel[] pages = {home, bot, new ProjectPanel(), new ProgressPanel(), new TeamPanel(), new CalendarPanel()};

        JPanel side = new JPanel(); side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(Store.UI.DARK); side.setPreferredSize(new Dimension(200, 0));
        JPanel back = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)); back.setBackground(Store.UI.DARK);
        back.setBorder(BorderFactory.createEmptyBorder(40, 36, 50, 0));
        back.add(new BackIcon(() -> select(0)));
        back.setAlignmentX(0f); back.setPreferredSize(new Dimension(200, 160)); back.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        side.add(back);
        for (int i = 0; i < names.length; i++) {
            int idx = i;
            center.add(page(names[i], pages[i]), names[i]);
            navs[i] = new SideButton(names[i], e -> select(idx)); side.add(navs[i]);
        }
        side.add(Box.createVerticalGlue());
        add(side, BorderLayout.WEST); add(center, BorderLayout.CENTER);
        select(0);
    }

    // 화면 위쪽 큰 제목 + 아래 구분선
    static JPanel page(String title, JPanel body) {
        JPanel p = new JPanel(new BorderLayout()); p.setBackground(Store.UI.BG);
        JLabel h = new JLabel(title); h.setFont(h.getFont().deriveFont(Font.BOLD, 22f)); h.setForeground(Store.UI.TEXT);
        h.setOpaque(true); h.setBackground(Color.WHITE);
        h.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Store.UI.LINE), BorderFactory.createEmptyBorder(30, 34, 26, 34)));
        p.add(h, BorderLayout.NORTH); p.add(body, BorderLayout.CENTER);
        return p;
    }

    void select(int i) {
        cl.show(center, names[i]);
        for (int j = 0; j < navs.length; j++) { navs[j].on = j == i; navs[j].repaint(); }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            for (Object k : Collections.list(UIManager.getDefaults().keys()))
                if (UIManager.get(k) instanceof Font) UIManager.put(k, new Font("맑은 고딕", Font.PLAIN, 14));
            for (String k : new String[]{"Panel", "CheckBox", "OptionPane"}) UIManager.put(k + ".background", Color.WHITE);
            Store.connectDb();                  // DB 연결 (실패하면 임시 샘플 데이터로 실행)
            new Main().setVisible(true);
            Store.Notifier.start();
            Store.startupNotice();              // DB 연결 실패 / 프로젝트 없음 안내
        });
    }

    // ===== 사이드바 컴포넌트 =====
    static class SideButton extends JButton {
        boolean on, over;
        SideButton(String s, ActionListener a) {
            super(s); addActionListener(a);
            setForeground(Color.WHITE); setFont(getFont().deriveFont(15f)); setHorizontalAlignment(LEFT);
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(0, 26, 0, 0));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(200, 56)); setMaximumSize(new Dimension(Integer.MAX_VALUE, 56)); setAlignmentX(0f);
            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) { over = true; repaint(); }
                public void mouseExited(MouseEvent e) { over = false; repaint(); }
            });
        }
        protected void paintComponent(Graphics g) {
            if (on || over) { g.setColor(new Color(255, 255, 255, on ? 55 : 25)); g.fillRect(0, 0, getWidth(), getHeight()); }
            super.paintComponent(g);
        }
    }

    static class BackIcon extends JComponent {
        BackIcon(Runnable r) {
            setPreferredSize(new Dimension(70, 70)); setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() { public void mouseClicked(MouseEvent e) { r.run(); } });
        }
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE); g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawOval(2, 2, getWidth() - 5, getHeight() - 5);
            int cx = getWidth() / 2, cy = getHeight() / 2;
            g.drawLine(cx - 16, cy, cx + 16, cy); g.drawLine(cx - 16, cy, cx - 5, cy - 11); g.drawLine(cx - 16, cy, cx - 5, cy + 11);
            g.dispose();
        }
    }

    // ===== 홈 =====
    static class HomePanel extends JPanel {
        JTextArea a = new JTextArea();
        HomePanel(java.util.function.Consumer<String> onAsk) {
            setLayout(new BorderLayout());
            a.setEditable(false); a.setMargin(new Insets(16, 16, 16, 16)); a.setFont(a.getFont().deriveFont(15f));
            add(new JScrollPane(a), BorderLayout.CENTER); add(ChatbotPanel.askBar(onAsk), BorderLayout.SOUTH);
            Store.listeners.add(this::refresh); refresh();
        }
        void refresh() {
            StringBuilder s = new StringBuilder();
            if (Store.current != null) {   // DB에서 읽어 온 프로젝트 정보를 맨 위에 자동 표시
                long done = Store.tasks.stream().filter(t -> t.status == 2).count();
                s.append("■ 프로젝트 정보\n  · 이름: ").append(Store.current.name).append("\n");
                if (Store.current.description != null && !Store.current.description.isBlank())
                    s.append("  · 설명: ").append(Store.current.description).append("\n");
                s.append("  · 기간: ").append(Store.current.start).append(" ~ ").append(Store.current.end);
                if (Store.current.end != null) {
                    long left = Store.current.end.toEpochDay() - LocalDate.now().toEpochDay();
                    s.append(left >= 0 ? "  (" + Store.Event.dday(left) + ")" : "  (종료)");
                }
                s.append("\n  · 팀원: ").append(String.join(", ", Store.members)).append("\n");
                s.append("  · 업무 진행: ").append(done).append("/").append(Store.tasks.size()).append(" 완료 (").append(Store.percent(done, Store.tasks.size())).append("%)\n\n");
            }
            s.append("■ 마감 임박 업무\n");
            Store.tasks.stream().filter(t -> t.status != 2).sorted(Comparator.comparing(t -> t.due)).limit(5)
                    .forEach(t -> s.append("  · ").append(t).append("\n"));
            s.append("\n■ 오늘 일정\n");
            Store.on(LocalDate.now()).forEach(e -> s.append("  · ").append(e).append("\n"));
            s.append("\n■ D-day 일정\n");
            Store.events.stream().filter(e -> !e.alerts.isEmpty() && !e.date.isBefore(LocalDate.now())).sorted(Comparator.comparing(e -> e.date))
                    .forEach(e -> s.append("  · ").append(Store.Event.dday(e.date.toEpochDay() - LocalDate.now().toEpochDay()))
                            .append("  ").append(e.title).append(" (").append(e.date).append(")\n"));
            s.append("\n■ 최근 인수인계\n");
            for (int i = Store.handovers.size() - 1, c = 0; i >= 0 && c < 5; i--, c++) s.append("  · ").append(Store.handovers.get(i)).append("\n");
            a.setText(s.toString());
        }
    }

    // ===== 챗봇 (지금은 임시 답변. 나중에 reply()에 LLM API 연결) =====
    static class ChatbotPanel extends JPanel {
        JPanel list = new JPanel(); JScrollPane sp; JTextField input = new JTextField();

        ChatbotPanel() {
            setLayout(new BorderLayout()); setBackground(Store.UI.BG);
            list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS)); list.setOpaque(false);
            JPanel wrap = new JPanel(new BorderLayout()); wrap.setBackground(Store.UI.BG); wrap.add(list, BorderLayout.NORTH);
            sp = new JScrollPane(wrap); sp.setBorder(null); sp.getVerticalScrollBar().setUnitIncrement(16);
            input.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Store.UI.LINE), BorderFactory.createEmptyBorder(8, 12, 8, 12)));
            ActionListener send = e -> { String q = input.getText().trim(); if (!q.isEmpty()) { input.setText(""); ask(q); } };
            input.addActionListener(send);
            JPanel bar = new JPanel(new BorderLayout(10, 0)); bar.setBackground(Color.WHITE);
            bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Store.UI.LINE), BorderFactory.createEmptyBorder(14, 20, 14, 20)));
            bar.add(input, BorderLayout.CENTER); bar.add(Store.btn("전송", send), BorderLayout.EAST);
            add(sp, BorderLayout.CENTER); add(bar, BorderLayout.SOUTH);
            bubble("안녕하세요! 업무나 일정에 대해 궁금한 걸 물어보세요.", false);
        }

        // 질문 처리 (홈의 입력줄에서도 호출됨). 답변은 백그라운드 스레드에서 만들어서 화면이 안 멈춤
        void ask(String q) {
            bubble(q, true);
            new SwingWorker<String, Void>() {
                protected String doInBackground() { return reply(q); }
                protected void done() { try { bubble(get(), false); } catch (Exception ex) { bubble("오류가 발생했어요.", false); } }
            }.execute();
        }

        // LLM 연결 완료: 팀 데이터(Store)를 같이 보내서 답변을 받는다 (AiAssistant.java 참고)
        String reply(String q) { return AiAssistant.answer(q); }

        void bubble(String text, boolean mine) {
            String html = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
            JLabel l = new JLabel("<html>" + (text.length() > 28 || text.contains("\n") ? "<div style='width:340px'>" : "<div>") + html + "</div></html>");
            l.setForeground(mine ? Color.WHITE : Store.UI.TEXT);
            JPanel b = new JPanel(new BorderLayout()) {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(mine ? Store.UI.PRIMARY : Color.WHITE); g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 18, 18);
                    g.dispose();
                }
            };
            b.setOpaque(false); b.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14)); b.add(l);
            JPanel row = new JPanel(new BorderLayout()) {
                public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
            };
            row.setOpaque(false); row.setBorder(BorderFactory.createEmptyBorder(6, 20, 6, 20));
            row.add(b, mine ? BorderLayout.EAST : BorderLayout.WEST);
            list.add(row); list.revalidate(); list.repaint();
            SwingUtilities.invokeLater(() -> sp.getVerticalScrollBar().setValue(sp.getVerticalScrollBar().getMaximum()));
        }

        // 홈 화면 아래 "AI에게 물어보기" 입력줄
        static JPanel askBar(java.util.function.Consumer<String> onAsk) {
            JTextField f = new JTextField();
            f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Store.UI.LINE), BorderFactory.createEmptyBorder(8, 12, 8, 12)));
            ActionListener go = e -> { String q = f.getText().trim(); if (!q.isEmpty()) { f.setText(""); onAsk.accept(q); } };
            f.addActionListener(go);
            JLabel lb = new JLabel("AI에게 물어보기"); lb.setFont(lb.getFont().deriveFont(Font.BOLD)); lb.setForeground(Store.UI.PRIMARY);
            JPanel p = new JPanel(new BorderLayout(10, 0)); p.setBackground(Color.WHITE);
            p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, Store.UI.LINE), BorderFactory.createEmptyBorder(14, 20, 14, 20)));
            p.add(lb, BorderLayout.WEST); p.add(f, BorderLayout.CENTER); p.add(Store.btn("질문", go), BorderLayout.EAST);
            return p;
        }
    }

    // ===== 진행률 (프로젝트 전체 + 팀원별 완료 비율) =====
    static class ProgressPanel extends JPanel {
        JPanel summary = new JPanel(new BorderLayout(0, 8));
        JPanel rows = new JPanel();

        ProgressPanel() {
            setLayout(new BorderLayout(0, 12));
            setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));
            rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
            summary.setBorder(card());

            JPanel membersCard = new JPanel(new BorderLayout(0, 8));
            membersCard.setBorder(card());
            JLabel mh = new JLabel("팀원별 진행률");
            mh.setFont(mh.getFont().deriveFont(Font.BOLD, 16f));
            JPanel wrap = new JPanel(new BorderLayout());
            wrap.add(rows, BorderLayout.NORTH);
            JScrollPane sp = new JScrollPane(wrap);
            sp.setBorder(null);
            membersCard.add(mh, BorderLayout.NORTH);
            membersCard.add(sp, BorderLayout.CENTER);

            add(summary, BorderLayout.NORTH);
            add(membersCard, BorderLayout.CENTER);
            Store.listeners.add(this::refresh);
            refresh();
        }

        static javax.swing.border.Border card() {
            return BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Store.UI.LINE),
                    BorderFactory.createEmptyBorder(16, 20, 16, 20));
        }

        // 담당자 이름 (비어 있으면 "(미지정)")
        static String owner(Store.Task t) { return t.assignee == null || t.assignee.isBlank() ? "(미지정)" : t.assignee; }

        void refresh() {
            LocalDate today = LocalDate.now();
            long total = Store.tasks.size();
            long done = Store.tasks.stream().filter(t -> t.status == 2).count();
            long doing = Store.tasks.stream().filter(t -> t.status == 1).count();
            long late = Store.tasks.stream().filter(t -> t.status != 2 && t.due.isBefore(today)).count();
            int pct = Store.percent(done, total);

            // --- 전체 진행률 ---
            summary.removeAll();
            JLabel head = new JLabel(Store.current == null ? "전체 진행률" : Store.current.name + " · 전체 진행률");
            head.setFont(head.getFont().deriveFont(Font.BOLD, 16f));
            JLabel big = new JLabel(pct + "%");
            big.setFont(big.getFont().deriveFont(Font.BOLD, 30f));
            big.setForeground(Store.UI.PRIMARY);
            JPanel top = new JPanel(new BorderLayout());
            top.add(head, BorderLayout.WEST);
            top.add(big, BorderLayout.EAST);
            JLabel info = new JLabel(total == 0 ? "아직 등록된 업무가 없어요"
                    : "완료 " + done + " / 전체 " + total + "    (진행 중 " + doing + ", 지연 " + late + ")");
            summary.add(top, BorderLayout.NORTH);
            summary.add(new Bar(pct / 100.0, 18), BorderLayout.CENTER);
            summary.add(info, BorderLayout.SOUTH);

            // --- 팀원별 진행률 ---
            rows.removeAll();
            List<String> names = new ArrayList<>(Store.members);
            for (Store.Task t : Store.tasks) if (!names.contains(owner(t))) names.add(owner(t));   // 팀원 목록에 없는 담당자도 표시
            if (names.isEmpty()) rows.add(new JLabel("팀원이 없어요"));
            for (String n : names) rows.add(memberRow(n));

            revalidate();
            repaint();
        }

        JPanel memberRow(String name) {
            long mine = Store.tasks.stream().filter(t -> name.equals(owner(t))).count();
            long done = Store.tasks.stream().filter(t -> name.equals(owner(t)) && t.status == 2).count();
            int pct = Store.percent(done, mine);
            String role = Store.roles.get(name);

            JLabel nm = new JLabel(role == null ? name
                    : "<html>" + name + " <font color='gray'>" + role + "</font></html>");
            nm.setPreferredSize(new Dimension(150, 24));
            JLabel cnt = new JLabel(mine == 0 ? "업무 없음" : done + "/" + mine + " · " + pct + "%", SwingConstants.RIGHT);
            cnt.setPreferredSize(new Dimension(110, 24));

            JPanel r = new JPanel(new BorderLayout(12, 0));
            r.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
            r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
            r.add(nm, BorderLayout.WEST);
            r.add(new Bar(pct / 100.0, 14), BorderLayout.CENTER);
            r.add(cnt, BorderLayout.EAST);
            return r;
        }

        // 둥근 진행바 (100%면 초록색)
        static class Bar extends JComponent {
            final double ratio; final int h;
            Bar(double ratio, int h) { this.ratio = ratio; this.h = h; setPreferredSize(new Dimension(200, h + 4)); }
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth(), y = (getHeight() - h) / 2;
                g.setColor(new Color(228, 230, 244));
                g.fillRoundRect(0, y, w, h, h, h);
                int fw = (int) Math.round(w * ratio);
                if (fw > 0) {
                    g.setColor(ratio >= 1 ? new Color(46, 160, 67) : Store.UI.PRIMARY);
                    g.fillRoundRect(0, y, Math.max(fw, h), h, h, h);
                }
                g.dispose();
            }
        }
    }
}
