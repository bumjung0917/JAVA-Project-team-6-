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
    CardLayout cl = new CardLayout();
    JPanel center = new JPanel(cl);
    String[] names = {"홈", "챗봇", "프로젝트", "진행률", "팀원", "캘린더"};
    SideButton[] navs = new SideButton[names.length];

    Main() {
        super("팀플 협업");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 720);
        setLocationRelativeTo(null);

        ChatbotPanel bot = new ChatbotPanel();
        HomePanel home = new HomePanel();

        JPanel[] pages = {
                home,
                bot,
                new ProjectPanel(),
                new ProgressPanel(),
                new TeamPanel(),
                new CalendarPanel()
        };

        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(Store.UI.DARK);
        side.setPreferredSize(new Dimension(200, 0));

        JPanel back = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        back.setBackground(Store.UI.DARK);
        back.setBorder(BorderFactory.createEmptyBorder(40, 36, 50, 0));
        back.add(new BackIcon(() -> select(0)));
        back.setAlignmentX(0f);
        back.setPreferredSize(new Dimension(200, 160));
        back.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        side.add(back);

        for (int i = 0; i < names.length; i++) {
            int idx = i;
            center.add(page(names[i], pages[i]), names[i]);
            navs[i] = new SideButton(names[i], e -> select(idx));
            side.add(navs[i]);
        }

        side.add(Box.createVerticalGlue());

        add(side, BorderLayout.WEST);
        add(center, BorderLayout.CENTER);

        select(0);
    }

    // 화면 위쪽 큰 제목 + 아래 구분선
    static JPanel page(String title, JPanel body) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Store.UI.BG);

        JLabel h = new JLabel(title);
        h.setFont(h.getFont().deriveFont(Font.BOLD, 22f));
        h.setForeground(Store.UI.TEXT);
        h.setOpaque(true);
        h.setBackground(Color.WHITE);

        h.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Store.UI.LINE),
                BorderFactory.createEmptyBorder(30, 34, 26, 34)
        ));

        p.add(h, BorderLayout.NORTH);
        p.add(body, BorderLayout.CENTER);

        return p;
    }

    void select(int i) {
        cl.show(center, names[i]);

        for (int j = 0; j < navs.length; j++) {
            navs[j].on = j == i;
            navs[j].repaint();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            for (Object k : Collections.list(UIManager.getDefaults().keys())) {
                if (UIManager.get(k) instanceof Font) {
                    UIManager.put(k, new Font("맑은 고딕", Font.PLAIN, 14));
                }
            }

            for (String k : new String[]{"Panel", "CheckBox", "OptionPane"}) {
                UIManager.put(k + ".background", Color.WHITE);
            }

            Store.connectDb();
            new Main().setVisible(true);
            Store.Notifier.start();
            Store.startupNotice();
        });
    }

    // ===== 사이드바 컴포넌트 =====
    static class SideButton extends JButton {
        boolean on, over;

        SideButton(String s, ActionListener a) {
            super(s);
            addActionListener(a);

            setForeground(Color.WHITE);
            setFont(getFont().deriveFont(15f));
            setHorizontalAlignment(LEFT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(0, 26, 0, 0));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(200, 56));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
            setAlignmentX(0f);

            addMouseListener(new MouseAdapter() {
                public void mouseEntered(MouseEvent e) {
                    over = true;
                    repaint();
                }

                public void mouseExited(MouseEvent e) {
                    over = false;
                    repaint();
                }
            });
        }

        protected void paintComponent(Graphics g) {
            if (on || over) {
                g.setColor(new Color(255, 255, 255, on ? 55 : 25));
                g.fillRect(0, 0, getWidth(), getHeight());
            }

            super.paintComponent(g);
        }
    }

    static class BackIcon extends JComponent {
        BackIcon(Runnable r) {
            setPreferredSize(new Dimension(70, 70));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {
                public void mouseClicked(MouseEvent e) {
                    r.run();
                }
            });
        }

        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();

            g.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(
                    3f,
                    BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND
            ));

            g.drawOval(2, 2, getWidth() - 5, getHeight() - 5);

            int cx = getWidth() / 2;
            int cy = getHeight() / 2;

            g.drawLine(cx - 16, cy, cx + 16, cy);
            g.drawLine(cx - 16, cy, cx - 5, cy - 11);
            g.drawLine(cx - 16, cy, cx - 5, cy + 11);

            g.dispose();
        }
    }

    // ===== 홈 =====
    static class HomePanel extends JPanel {
        JPanel content = new JPanel();
        JLabel projectName = new JLabel("프로젝트");
        JLabel projectPeriod = new JLabel("");
        JLabel projectDescription = new JLabel("");
        JPanel metrics = new JPanel(new GridLayout(1, 4, 12, 0));
        JPanel overdueList = new JPanel();
        JPanel upcomingList = new JPanel();
        JPanel todayList = new JPanel();

        HomePanel() {
            setLayout(new BorderLayout());
            setBackground(Store.UI.BG);

            content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
            content.setBackground(Store.UI.BG);
            content.setBorder(BorderFactory.createEmptyBorder(20, 24, 24, 24));

            projectName.setFont(projectName.getFont().deriveFont(Font.BOLD, 21f));
            projectName.setForeground(Store.UI.TEXT);
            projectPeriod.setForeground(Color.GRAY);
            projectDescription.setForeground(Color.GRAY);

            JPanel projectCard = new JPanel();
            projectCard.setLayout(new BoxLayout(projectCard, BoxLayout.Y_AXIS));
            projectCard.setBackground(Color.WHITE);
            projectCard.setBorder(homeCardBorder());

            projectCard.add(projectName);
            projectCard.add(Box.createVerticalStrut(8));
            projectCard.add(projectPeriod);
            projectCard.add(Box.createVerticalStrut(5));
            projectCard.add(projectDescription);

            metrics.setBackground(Store.UI.BG);

            JPanel summaryCard = homeSection("업무 현황", metrics);

            overdueList.setLayout(new BoxLayout(overdueList, BoxLayout.Y_AXIS));
            upcomingList.setLayout(new BoxLayout(upcomingList, BoxLayout.Y_AXIS));
            todayList.setLayout(new BoxLayout(todayList, BoxLayout.Y_AXIS));

            JPanel taskRow = new JPanel(new GridLayout(1, 2, 12, 0));
            taskRow.setBackground(Store.UI.BG);
            taskRow.add(homeSection("미완료 업무", overdueList));
            taskRow.add(homeSection("마감 예정 업무", upcomingList));

            content.add(projectCard);
            content.add(Box.createVerticalStrut(14));
            content.add(summaryCard);
            content.add(Box.createVerticalStrut(14));
            content.add(taskRow);
            content.add(Box.createVerticalStrut(14));
            content.add(homeSection("오늘 일정", todayList));

            JScrollPane scroll = new JScrollPane(content);
            scroll.setBorder(null);
            scroll.getVerticalScrollBar().setUnitIncrement(16);

            add(scroll, BorderLayout.CENTER);

            Store.listeners.add(this::refresh);
            refresh();
        }

        static javax.swing.border.Border homeCardBorder() {
            return BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Store.UI.LINE),
                    BorderFactory.createEmptyBorder(16, 18, 16, 18)
            );
        }

        static JPanel homeSection(String title, JComponent body) {
            JPanel card = new JPanel(new BorderLayout(0, 12));
            card.setBackground(Color.WHITE);
            card.setBorder(homeCardBorder());

            JLabel heading = new JLabel(title);
            heading.setFont(heading.getFont().deriveFont(Font.BOLD, 15f));
            heading.setForeground(Store.UI.TEXT);

            card.add(heading, BorderLayout.NORTH);
            card.add(body, BorderLayout.CENTER);

            return card;
        }

        static JPanel metric(String title, String value, Color valueColor) {
            JPanel card = new JPanel();
            card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
            card.setBackground(Color.WHITE);

            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Store.UI.LINE),
                    BorderFactory.createEmptyBorder(12, 14, 12, 14)
            ));

            JLabel name = new JLabel(title);
            name.setForeground(Color.GRAY);
            name.setFont(name.getFont().deriveFont(12f));

            JLabel number = new JLabel(value);
            number.setForeground(valueColor);
            number.setFont(number.getFont().deriveFont(Font.BOLD, 23f));

            card.add(name);
            card.add(Box.createVerticalStrut(7));
            card.add(number);

            return card;
        }

        static boolean isOverdue(Store.Task task, LocalDate today) {
            return task.status != 2
                    && task.due != null
                    && task.due.isBefore(today);
        }

        static String taskStatus(Store.Task task, LocalDate today) {
            if (task.status == 2) return "완료";
            if (isOverdue(task, today)) return "미완료";
            if (task.status == 1) return "진행 중";
            return "할 일";
        }

        static JLabel emptyLabel(String message) {
            JLabel label = new JLabel(message);
            label.setForeground(Color.GRAY);
            label.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
            return label;
        }

        static String escape(String value) {
            if (value == null) return "";
            return value.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;");
        }

        void addTaskRows(JPanel target, List<Store.Task> tasks, LocalDate today) {
            target.removeAll();

            if (tasks.isEmpty()) {
                target.add(emptyLabel("표시할 업무가 없습니다."));
                return;
            }

            for (Store.Task task : tasks) {
                String owner = task.assignee == null || task.assignee.isBlank()
                        ? "미지정" : task.assignee;

                String due = task.due == null
                        ? "마감일 없음" : task.due.toString();

                JLabel row = new JLabel(
                        "<html><b>" + escape(task.title)
                                + "</b>　<font color='gray'>"
                                + escape(owner)
                                + " · " + escape(due)
                                + " · " + taskStatus(task, today)
                                + "</font></html>"
                );

                row.setBorder(BorderFactory.createEmptyBorder(6, 0, 6, 0));
                target.add(row);
            }
        }

        void refresh() {
            LocalDate today = LocalDate.now();

            long total = Store.tasks.size();
            long done = Store.tasks.stream()
                    .filter(t -> t.status == 2).count();

            long doing = Store.tasks.stream()
                    .filter(t -> t.status == 1 && !isOverdue(t, today)).count();

            long overdue = Store.tasks.stream()
                    .filter(t -> isOverdue(t, today)).count();

            if (Store.current == null) {
                projectName.setText("선택된 프로젝트가 없습니다.");
                projectPeriod.setText("프로젝트를 등록하거나 선택해 주세요.");
                projectDescription.setText("");
            } else {
                projectName.setText(Store.current.name);
                projectPeriod.setText(
                        "프로젝트 기간: " + Store.current.start
                                + " ~ " + Store.current.end
                );

                projectDescription.setText(
                        Store.current.description == null
                                ? "" : Store.current.description
                );
            }

            metrics.removeAll();

            metrics.add(metric(
                    "전체 진행률",
                    Store.percent(done, total) + "%",
                    Store.UI.PRIMARY
            ));

            metrics.add(metric("진행 중", doing + "건", Store.UI.TEXT));
            metrics.add(metric("완료", done + "건", new Color(46, 160, 67)));
            metrics.add(metric("미완료", overdue + "건", new Color(200, 65, 65)));

            List<Store.Task> overdueTasks = new ArrayList<>();
            List<Store.Task> upcomingTasks = new ArrayList<>();

            for (Store.Task task : Store.tasks) {
                if (isOverdue(task, today)) {
                    overdueTasks.add(task);
                } else if (task.status != 2 && task.due != null) {
                    upcomingTasks.add(task);
                }
            }

            overdueTasks.sort(Comparator.comparing(t -> t.due));
            upcomingTasks.sort(Comparator.comparing(t -> t.due));

            addTaskRows(overdueList, overdueTasks, today);

            addTaskRows(
                    upcomingList,
                    upcomingTasks.subList(
                            0,
                            Math.min(5, upcomingTasks.size())
                    ),
                    today
            );

            todayList.removeAll();

            List<Store.Event> todaysEvents = Store.on(today);

            if (todaysEvents.isEmpty()) {
                todayList.add(emptyLabel("오늘 예정된 일정이 없습니다."));
            } else {
                for (Store.Event event : todaysEvents) {
                    todayList.add(emptyLabel(
                            event.start + "  " + event.title
                                    + " (" + String.join(", ", event.people) + ")"
                    ));
                }
            }

            metrics.revalidate();
            metrics.repaint();

            overdueList.revalidate();
            overdueList.repaint();

            upcomingList.revalidate();
            upcomingList.repaint();

            todayList.revalidate();
            todayList.repaint();

            content.revalidate();
            content.repaint();
        }
    }

    // ===== 챗봇 =====
    static class ChatbotPanel extends JPanel {
        JPanel list = new JPanel();
        JScrollPane sp;
        JTextField input = new JTextField();

        ChatbotPanel() {
            setLayout(new BorderLayout());
            setBackground(Store.UI.BG);

            list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
            list.setOpaque(false);

            JPanel wrap = new JPanel(new BorderLayout());
            wrap.setBackground(Store.UI.BG);
            wrap.add(list, BorderLayout.NORTH);

            sp = new JScrollPane(wrap);
            sp.setBorder(null);
            sp.getVerticalScrollBar().setUnitIncrement(16);

            // ===== 빠른 질문 버튼 =====
            JPanel quickPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
            quickPanel.setBackground(Color.WHITE);
            quickPanel.setBorder(BorderFactory.createMatteBorder(
                    0, 0, 1, 0, Store.UI.LINE
            ));

            JButton statusBtn = Store.btn(
                    "프로젝트 및 현황 업무 조회",
                    e -> ask("프로젝트 및 현황 업무 조회")
            );

            JButton distributionBtn = Store.btn(
                    "신규 업무 분배 제안",
                    e -> ask("신규 업무 분배 제안")
            );

            JButton questionBtn = Store.btn(
                    "프로젝트 예상 질문 생성",
                    e -> ask("프로젝트 발표 예상 질문 생성")
            );

            quickPanel.add(statusBtn);
            quickPanel.add(distributionBtn);
            quickPanel.add(questionBtn);

            // ===== 입력창 =====
            input.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Store.UI.LINE),
                    BorderFactory.createEmptyBorder(8, 12, 8, 12)
            ));

            ActionListener send = e -> {
                String q = input.getText().trim();

                if (!q.isEmpty()) {
                    input.setText("");
                    ask(q);
                }
            };

            input.addActionListener(send);

            JPanel bar = new JPanel(new BorderLayout(10, 0));
            bar.setBackground(Color.WHITE);

            bar.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, Store.UI.LINE),
                    BorderFactory.createEmptyBorder(14, 20, 14, 20)
            ));

            bar.add(input, BorderLayout.CENTER);
            bar.add(Store.btn("전송", send), BorderLayout.EAST);

            add(quickPanel, BorderLayout.NORTH);
            add(sp, BorderLayout.CENTER);
            add(bar, BorderLayout.SOUTH);

            bubble(
                    "안녕하세요! 업무나 일정에 대해 궁금한 걸 물어보세요.",
                    false
            );
        }

        // 질문 처리: 백그라운드 스레드에서 답변 생성
        void ask(String q) {
            bubble(q, true);

            new SwingWorker<String, Void>() {
                protected String doInBackground() {
                    return reply(q);
                }

                protected void done() {
                    try {
                        bubble(get(), false);
                    } catch (Exception ex) {
                        bubble("오류가 발생했어요.", false);
                    }
                }
            }.execute();
        }

        // AI 답변 연결
        String reply(String q) {
            return AiAssistant.answer(q);
        }

        // 채팅 말풍선
        void bubble(String text, boolean mine) {
            String html = text.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\n", "<br>");

            JLabel l = new JLabel(
                    "<html>"
                            + (text.length() > 28 || text.contains("\n")
                            ? "<div style='width:340px'>"
                            : "<div>")
                            + html
                            + "</div></html>"
            );

            l.setForeground(mine ? Color.WHITE : Store.UI.TEXT);

            JPanel b = new JPanel(new BorderLayout()) {
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();

                    g.setRenderingHint(
                            RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON
                    );

                    g.setColor(mine ? Store.UI.PRIMARY : Color.WHITE);
                    g.fillRoundRect(
                            0, 0, getWidth() - 1, getHeight() - 1,
                            18, 18
                    );

                    g.dispose();
                }
            };

            b.setOpaque(false);
            b.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
            b.add(l);

            JPanel row = new JPanel(new BorderLayout()) {
                public Dimension getMaximumSize() {
                    return new Dimension(
                            Integer.MAX_VALUE,
                            getPreferredSize().height
                    );
                }
            };

            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(6, 20, 6, 20));

            row.add(b, mine ? BorderLayout.EAST : BorderLayout.WEST);

            list.add(row);
            list.revalidate();
            list.repaint();

            SwingUtilities.invokeLater(() ->
                    sp.getVerticalScrollBar().setValue(
                            sp.getVerticalScrollBar().getMaximum()
                    )
            );
        }

        // 홈 화면 아래 AI 질문 입력줄
        static JPanel askBar(java.util.function.Consumer<String> onAsk) {
            JTextField f = new JTextField();

            f.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Store.UI.LINE),
                    BorderFactory.createEmptyBorder(8, 12, 8, 12)
            ));

            ActionListener go = e -> {
                String q = f.getText().trim();

                if (!q.isEmpty()) {
                    f.setText("");
                    onAsk.accept(q);
                }
            };

            f.addActionListener(go);

            JLabel lb = new JLabel("AI에게 물어보기");
            lb.setFont(lb.getFont().deriveFont(Font.BOLD));
            lb.setForeground(Store.UI.PRIMARY);

            JPanel p = new JPanel(new BorderLayout(10, 0));
            p.setBackground(Color.WHITE);

            p.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, Store.UI.LINE),
                    BorderFactory.createEmptyBorder(14, 20, 14, 20)
            ));

            p.add(lb, BorderLayout.WEST);
            p.add(f, BorderLayout.CENTER);
            p.add(Store.btn("질문", go), BorderLayout.EAST);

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
            return BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Store.UI.LINE),
                    BorderFactory.createEmptyBorder(16, 20, 16, 20)
            );
        }

        // 담당자 이름
        static String owner(Store.Task t) {
            return t.assignee == null || t.assignee.isBlank()
                    ? "(미지정)" : t.assignee;
        }

        void refresh() {
            LocalDate today = LocalDate.now();

            long total = Store.tasks.size();

            long done = Store.tasks.stream()
                    .filter(t -> t.status == 2).count();

            long doing = Store.tasks.stream()
                    .filter(t -> t.status == 1).count();

            // 마감일이 없는 업무는 지연 업무 계산에서 제외
            long late = Store.tasks.stream()
                    .filter(t -> t.status != 2
                            && t.due != null
                            && t.due.isBefore(today))
                    .count();

            int pct = Store.percent(done, total);

            // --- 전체 진행률 ---
            summary.removeAll();

            JLabel head = new JLabel(
                    Store.current == null
                            ? "전체 진행률"
                            : Store.current.name + " · 전체 진행률"
            );

            head.setFont(head.getFont().deriveFont(Font.BOLD, 16f));

            JLabel big = new JLabel(pct + "%");
            big.setFont(big.getFont().deriveFont(Font.BOLD, 30f));
            big.setForeground(Store.UI.PRIMARY);

            JPanel top = new JPanel(new BorderLayout());
            top.add(head, BorderLayout.WEST);
            top.add(big, BorderLayout.EAST);

            JLabel info = new JLabel(
                    total == 0
                            ? "아직 등록된 업무가 없어요"
                            : "완료 " + done + " / 전체 " + total
                            + "    (진행 중 " + doing + ", 지연 " + late + ")"
            );

            summary.add(top, BorderLayout.NORTH);
            summary.add(new Bar(pct / 100.0, 18), BorderLayout.CENTER);
            summary.add(info, BorderLayout.SOUTH);

            // --- 팀원별 진행률 ---
            rows.removeAll();

            List<String> names = new ArrayList<>(Store.members);

            for (Store.Task t : Store.tasks) {
                if (!names.contains(owner(t))) {
                    names.add(owner(t));
                }
            }

            if (names.isEmpty()) {
                rows.add(new JLabel("팀원이 없어요"));
            }

            for (String n : names) {
                rows.add(memberRow(n));
            }

            revalidate();
            repaint();
        }

        JPanel memberRow(String name) {
            long mine = Store.tasks.stream()
                    .filter(t -> name.equals(owner(t))).count();

            long done = Store.tasks.stream()
                    .filter(t -> name.equals(owner(t)) && t.status == 2)
                    .count();

            int pct = Store.percent(done, mine);

            String role = Store.roles.get(name);

            JLabel nm = new JLabel(
                    role == null
                            ? name
                            : "<html>" + name
                            + " <font color='gray'>" + role + "</font></html>"
            );

            nm.setPreferredSize(new Dimension(150, 24));

            JLabel cnt = new JLabel(
                    mine == 0
                            ? "업무 없음"
                            : done + "/" + mine + " · " + pct + "%",
                    SwingConstants.RIGHT
            );

            cnt.setPreferredSize(new Dimension(110, 24));

            JPanel r = new JPanel(new BorderLayout(12, 0));
            r.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
            r.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

            r.add(nm, BorderLayout.WEST);
            r.add(new Bar(pct / 100.0, 14), BorderLayout.CENTER);
            r.add(cnt, BorderLayout.EAST);

            return r;
        }

        // 둥근 진행바
        static class Bar extends JComponent {
            final double ratio;
            final int h;

            Bar(double ratio, int h) {
                this.ratio = ratio;
                this.h = h;
                setPreferredSize(new Dimension(200, h + 4));
            }

            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();

                g.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );

                int w = getWidth();
                int y = (getHeight() - h) / 2;

                g.setColor(new Color(228, 230, 244));
                g.fillRoundRect(0, y, w, h, h, h);

                int fw = (int) Math.round(w * ratio);

                if (fw > 0) {
                    g.setColor(
                            ratio >= 1
                                    ? new Color(46, 160, 67)
                                    : Store.UI.PRIMARY
                    );

                    g.fillRoundRect(
                            0, y, Math.max(fw, h), h, h, h
                    );
                }

                g.dispose();
            }
        }
    }
}
