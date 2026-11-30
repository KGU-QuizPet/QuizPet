package main.java.com.quizpet.ui.screen;


import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import main.java.com.quizpet.ui.component.GameButton;
import main.java.com.quizpet.ui.component.GameButton.Variant;
import main.java.com.quizpet.ui.screen.HistoryPanel.WrongNoteView;
import main.java.com.quizpet.ui.screen.HistoryPanel.CategoryOption;
import static main.java.com.quizpet.ui.screen.RecordUi.*;
import static main.java.com.quizpet.ui.screen.RecordViewSupport.*;

final class WrongNotePanel extends JPanel {
    private final Segment wrongCategorySegment = new Segment();
    private final JLabel wrongAccuracyLabel = label(" ", BODY, INK_2);
    private final WrongNoteTableModel wrongModel = new WrongNoteTableModel();
    private final JTable wrongTable = new WideTable(wrongModel);
    private final JTextArea wrongDetailArea = textArea(BODY, INK);
    private final CardLayout wrongListPages = new CardLayout();
    private final JPanel wrongListArea = clear(wrongListPages);
    private final GameButton reviewButton = new GameButton("복습하기", Variant.PRIMARY, 52);
    private final JCheckBox needsReviewOnly = new JCheckBox("복습 필요만 보기");
    private final JLabel wrongEmptyLabel = new JLabel("아직 틀린 문제가 없습니다.", SwingConstants.CENTER);
    private final JLabel wrongErrorLabel = new JLabel(" ", SwingConstants.CENTER);
    private boolean reviewEnabled = true;
    private Runnable onWrongRefresh = () -> { };
    private Runnable onWrongBack = () -> { };
    private List<WrongNoteView.WrongItem> wrongItems = List.of();

    private boolean updatingFilters;
    private Runnable onGoMain = () -> { };
    private Consumer<String> onWrongNoteCategoryChanged = id -> { };
    private Consumer<List<String>> onReview = ids -> { };

    WrongNotePanel() {
        setLayout(new BorderLayout());
        add(buildWrongNotePage(), BorderLayout.CENTER);
        showWrongDetail(-1);
        updateReviewButton();
    }

    void setCategories(List<CategoryOption> categories) {
        List<CategoryOption> options = new ArrayList<>(categories);
        options.add(new CategoryOption("UNCLASSIFIED", "미분류"));
        wrongCategorySegment.setOptions(options);
    }

    private JComponent buildWrongNotePage() {
        JPanel page = page();

        JPanel titles = clear(null);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        JLabel title = label("오답노트", H1, INK);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrongAccuracyLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(Box.createVerticalStrut(4));
        titles.add(wrongAccuracyLabel);

        wrongCategorySegment.setOnChange(id -> onWrongNoteCategoryChanged.accept(id));
        needsReviewOnly.setOpaque(false);
        needsReviewOnly.setFont(SMALL.deriveFont(Font.BOLD));
        needsReviewOnly.setForeground(INK_2);
        needsReviewOnly.setFocusPainted(false);
        needsReviewOnly.addActionListener(e -> {
            if (!updatingFilters) {
                onWrongRefresh.run();
            }
        });
        GameButton refresh = new GameButton("다시 조회", Variant.GHOST, 40);
        refresh.addActionListener(e -> onWrongRefresh.run());
        JPanel filters = clear(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        filters.add(needsReviewOnly);
        filters.add(refresh);

        JPanel header = clear(new BorderLayout(GAP, 0));
        header.add(titles, BorderLayout.CENTER);
        JPanel filterBox = clear(new GridBagLayout());
        filterBox.add(filters);
        header.add(filterBox, BorderLayout.EAST);
        JPanel categoryRow = clear(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        categoryRow.add(wrongCategorySegment);
        JScrollPane categoryTabs = new JScrollPane(categoryRow,
                JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(0, wrongCategorySegment.getPreferredSize().height
                        + getHorizontalScrollBar().getPreferredSize().height);
            }
        };
        categoryTabs.setBorder(BorderFactory.createEmptyBorder());
        categoryTabs.setOpaque(false);
        categoryTabs.getViewport().setOpaque(false);
        header.add(categoryTabs, BorderLayout.SOUTH);
        page.add(header, BorderLayout.NORTH);

        styleTable(wrongTable);
        applyWidths(wrongTable, new int[][]{{36, 36}, {74, 74}, {140, Integer.MAX_VALUE}, {80, 80},
                {96, 110}, {104, 104}, {90, 140}}, new int[]{36, 74, 320, 80, 100, 104, 100});
        TableCellRenderer text = new TextCellRenderer() {
            @Override
            Object display(Object value, int column) {
                if (column == 3 && value instanceof Integer count) {
                    return count + "회";
                }
                if (column == 5) {
                    return value instanceof LocalDateTime time ? time.format(ANSWERED_AT_FORMAT) : "-";
                }
                return value;
            }

            @Override
            Color colorFor(int row, int column) {
                if (column == 4) {
                    String status = row < wrongItems.size() ? wrongItems.get(row).status() : "";
                    return "복습 필요".equals(status) ? ERR : "복습 완료".equals(status) ? OK_DARK : INK_2;
                }
                return column == 2 ? INK : INK_2;
            }

            @Override
            boolean bold(int column) {
                return column == 3 || column == 4;
            }

            @Override
            Font fontFor(int column) {
                return column == 6 ? CAPTION : null;
            }
        };
        for (int column = 2; column < 7; column++) {
            wrongTable.getColumnModel().getColumn(column).setCellRenderer(text);
        }
        TableCellRenderer checkbox = wrongTable.getDefaultRenderer(Boolean.class);
        wrongTable.getColumnModel().getColumn(0).setCellRenderer((table, value, selected, focus, row, column) -> {
            Component cell = checkbox.getTableCellRendererComponent(table, value, selected, focus, row, column);
            cell.setEnabled(wrongModel.isCellEditable(row, 0));
            if (cell instanceof JComponent component) component.setToolTipText(wrongModel.unavailableReason(row));
            return cell;
        });
        wrongTable.getColumnModel().getColumn(1).setCellRenderer(new PillCellRenderer());
        wrongTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showWrongDetail(wrongTable.getSelectedRow());
            }
        });
        wrongModel.addTableModelListener(e -> updateReviewButton());

        wrongListArea.add(tableScroll(wrongTable), CARD_TABLE);
        wrongEmptyLabel.setFont(BODY);
        wrongEmptyLabel.setForeground(INK_3);
        wrongListArea.add(wrongEmptyLabel, CARD_EMPTY);
        wrongErrorLabel.setFont(BODY);
        wrongErrorLabel.setForeground(ERR);
        wrongListArea.add(wrongErrorLabel, CARD_ERROR);

        Card listCard = new Card(new BorderLayout(0, 10), 16);
        listCard.add(label("문제를 선택하면 상세 이력을 볼 수 있어요", H2.deriveFont(17f), INK), BorderLayout.NORTH);
        listCard.add(wrongListArea, BorderLayout.CENTER);

        Card detailCard = new Card(new BorderLayout(0, 8), 16);
        detailCard.add(label("문제 상세 · 제출 이력", H2.deriveFont(17f), INK), BorderLayout.NORTH);
        wrongDetailArea.setFocusable(true);
        wrongDetailArea.setOpaque(true);
        wrongDetailArea.setBackground(SUNKEN);
        wrongDetailArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        detailCard.add(scroll(wrongDetailArea), BorderLayout.CENTER);

        listCard.setMinimumSize(new Dimension(0, 100));
        detailCard.setMinimumSize(new Dimension(0, 140));
        JSplitPane sections = split(JSplitPane.VERTICAL_SPLIT, listCard, detailCard, 0.45);
        sections.setDividerLocation(180);
        sections.addComponentListener(new java.awt.event.ComponentAdapter() {
            private boolean placed;

            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (!placed && sections.getHeight() > 0) {
                    placed = true;
                    sections.setDividerLocation(0.45);
                }
            }
        });
        sections.getAccessibleContext().setAccessibleName("오답 목록과 문제 상세 크기 조절");
        page.add(sections, BorderLayout.CENTER);

        GameButton backButton = new GameButton("이전", Variant.GHOST, 52);
        GameButton mainButton = new GameButton("메인으로", Variant.GHOST, 52);
        backButton.addActionListener(e -> onWrongBack.run());
        mainButton.addActionListener(e -> onGoMain.run());
        reviewButton.addActionListener(e -> {
            List<String> ids = checkedQuestionIds();
            if (!ids.isEmpty()) {
                onReview.accept(ids);
            }
        });
        page.add(buttonBar(backButton, mainButton, reviewButton), BorderLayout.SOUTH);
        return page;
    }

    void showWrongNote(WrongNoteView view) {
        Objects.requireNonNull(view, "WrongNoteView가 null입니다. 오답 목록을 먼저 받아오세요.");

        wrongCategorySegment.select(view.selectedCategoryId());
        wrongAccuracyLabel.setText(view.queryView()
                ? "오답 문제 " + view.items().size() + "개 / 전체 " + view.submissions() + "개"
                : "정답률 " + percent(view.accuracyPercent(), view.submissions()));
        wrongEmptyLabel.setText(view.filtered() ? "해당 조건의 오답 기록이 없습니다." : "아직 틀린 문제가 없습니다.");

        wrongItems = view.items();
        wrongModel.setItems(wrongItems);
        wrongListPages.show(wrongListArea, view.isEmpty() ? CARD_EMPTY : CARD_TABLE);
        showWrongDetail(-1);
        updateReviewButton();

        revalidate();
        repaint();
    }

    private void showWrongDetail(int row) {
        if (row < 0 || row >= wrongItems.size()) {
            wrongDetailArea.setText(wrongItems.isEmpty()
                    ? "오답이 생기면 여기에서 정답과 해설을 다시 볼 수 있어요."
                    : "문제를 클릭하면 문제 전체와 정답·해설이 보여요.");
            wrongDetailArea.setCaretPosition(0);
            return;
        }
        WrongNoteView.WrongItem item = wrongItems.get(row);
        if (!item.details().isEmpty()) {
            wrongDetailArea.setText(item.details() + unavailableDetail(row));
            wrongDetailArea.setCaretPosition(0);
            return;
        }
        wrongDetailArea.setText("문제: " + orDash(item.prompt())
                + "\n내 답: " + orDash(item.lastAnswer())
                + "    정답: " + orDash(item.correctAnswer())
                + "\n해설: " + orDash(item.explanation()) + unavailableDetail(row));
        wrongDetailArea.setCaretPosition(0);
    }

    private String unavailableDetail(int row) {
        String reason = wrongModel.unavailableReason(row);
        return reason == null ? "" : "\n\n복습 불가: " + reason;
    }

    void setReviewAvailability(Map<String, String> unavailableReasons) {
        wrongModel.unavailableReasons = Map.copyOf(unavailableReasons);
        updateReviewButton();
    }

    private List<String> checkedQuestionIds() {
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < wrongItems.size(); i++) {
            if (wrongModel.isChecked(i) && wrongModel.isCellEditable(i, 0)) {
                ids.add(wrongItems.get(i).questionId());
            }
        }
        return ids;
    }

    private void updateReviewButton() {
        int count = checkedQuestionIds().size();
        if (!reviewEnabled) {
            reviewButton.setEnabled(false);
            reviewButton.setText("복습 기능 준비 중");
            reviewButton.setToolTipText("선택 문제 복습 세션은 추후 지원합니다.");
            return;
        }
        reviewButton.setEnabled(count > 0);
        reviewButton.setText(count > 0 ? "복습하기 (" + count + ")" : "복습하기");
        reviewButton.setToolTipText(null);
    }

    void setWrongNeedsReviewOnly(boolean selected) {
        updatingFilters = true;
        try {
            needsReviewOnly.setSelected(selected);
        } finally {
            updatingFilters = false;
        }
    }

    boolean isNeedsReviewOnly() {
        return needsReviewOnly.isSelected();
    }

    String getWrongCategoryId() {
        return wrongCategorySegment.selectedId();
    }

    void setWrongCategoryId(String categoryId) {
        wrongCategorySegment.select(categoryId);
    }

    void setOnWrongNoteRefresh(Runnable action) {
        onWrongRefresh = Objects.requireNonNull(action);
    }

    void setOnWrongNoteBack(Runnable action) {
        onWrongBack = Objects.requireNonNull(action);
    }

    void setReviewEnabled(boolean enabled) {
        reviewEnabled = enabled;
        updateReviewButton();
    }

    void clearWrongNote() {
        updatingFilters = true;
        try {
            needsReviewOnly.setSelected(false);
            wrongCategorySegment.select(null);
        } finally {
            updatingFilters = false;
        }
        wrongItems = List.of();
        wrongModel.unavailableReasons = Map.of();
        wrongModel.setItems(wrongItems);
        showWrongDetail(-1);
        wrongAccuracyLabel.setText(" ");
        wrongErrorLabel.setText(" ");
        wrongEmptyLabel.setText("아직 틀린 문제가 없습니다.");
        wrongListPages.show(wrongListArea, CARD_EMPTY);
        updateReviewButton();
    }

    void showWrongNoteError(String message) {
        wrongItems = List.of();
        wrongModel.setItems(wrongItems);
        showWrongDetail(-1);
        wrongAccuracyLabel.setText("조회 실패");
        wrongErrorLabel.setText(html(message == null ? "오답 기록을 불러오지 못했습니다." : message));
        wrongListPages.show(wrongListArea, CARD_ERROR);
        updateReviewButton();
        revalidate();
        repaint();
    }

    void setOnGoMain(Runnable action) {
        this.onGoMain = (action != null) ? action : () -> { };
    }

    void setOnWrongNoteCategoryChanged(Consumer<String> action) {
        this.onWrongNoteCategoryChanged = (action != null) ? action : id -> { };
    }

    void setOnReview(Consumer<List<String>> action) {
        this.onReview = (action != null) ? action : ids -> { };
    }

    private static final class WrongNoteTableModel extends DefaultTableModel {
        private Map<String, String> unavailableReasons = Map.of();

        String unavailableReason(int row) {
            return row < 0 || row >= getRowCount() ? null : unavailableReasons.get(getValueAt(row, 6));
        }

        WrongNoteTableModel() {
            super(new Object[]{"", "분야", "문제", "오답 횟수", "복습 상태", "최근 풀이", "문제 ID"}, 0);
        }

        void setItems(List<WrongNoteView.WrongItem> items) {
            setRowCount(0);
            for (WrongNoteView.WrongItem item : items) {
                addRow(new Object[]{Boolean.FALSE, orDash(item.categoryName()), orDash(item.prompt()),
                        item.wrongCount(), item.status(), item.lastAnsweredAt(), item.questionId()});
            }
        }

        boolean isChecked(int row) {
            return row < getRowCount() && Boolean.TRUE.equals(getValueAt(row, 0));
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Boolean.class : column == 3 ? Integer.class : Object.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return column == 0 && unavailableReason(row) == null;
        }
    }

}
