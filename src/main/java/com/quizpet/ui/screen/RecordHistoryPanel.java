package main.java.com.quizpet.ui.screen;

import main.java.com.quizpet.model.Category;
import main.java.com.quizpet.ui.component.CategoryAccuracyChart;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.Scrollable;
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
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import main.java.com.quizpet.ui.component.GameButton;
import main.java.com.quizpet.ui.component.GameButton.Variant;
import main.java.com.quizpet.ui.screen.HistoryPanel.HistoryView;
import main.java.com.quizpet.ui.screen.HistoryPanel.CategoryOption;
import static main.java.com.quizpet.ui.screen.RecordUi.*;
import static main.java.com.quizpet.ui.screen.RecordViewSupport.*;

final class RecordHistoryPanel extends JPanel {
    private static final int COL_MY_ANSWER = 3;
    private static final int COL_RESULT = 4;
    private static final int COL_EXP = 5;
    private static final String WRONG_COUNT_UNKNOWN = "오답노트 수를 확인할 수 없습니다.";
    private final Segment recordSegment = new Segment();
    private final JLabel accuracyTitle = label("전체 정답률", SMALL.deriveFont(Font.BOLD), INK_2);
    private final JLabel totalCountValue = label("0", KPI, INK);
    private final JLabel accuracyValue = label("0%", KPI, OK_DARK);
    private final JLabel totalXpValue = label("0", KPI, EXP_DARK);
    private final JLabel wrongCountValue = label("—", KPI, ERR);
    private final CategoryAccuracyChart categoryAccuracyChart = new CategoryAccuracyChart();
    private final DefaultTableModel recordModel = readOnlyModel("일시", "분야", "문제", "내 답", "결과", "EXP");
    private final JTable recordTable = new WideTable(recordModel);
    private final CardLayout recordListPages = new CardLayout();
    private final JPanel recordListArea = clear(recordListPages);
    private final JLabel recordErrorLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JTextArea recordDetailArea = textArea(SMALL, INK);
    private final GameButton wrongNoteButton = new GameButton("오답노트", Variant.GHOST, 52);
    private List<HistoryView.RecordRow> recordRows = List.of();

    private Runnable onGoMain = () -> { };
    private Consumer<String> onCategoryChanged = id -> { };
    private Consumer<String> onOpenWrongNote = id -> { };

    RecordHistoryPanel() {
        setLayout(new BorderLayout());
        add(buildRecordPage(), BorderLayout.CENTER);
        recordSegment.setOnChange(id -> onCategoryChanged.accept(id));
        showRecordDetail(-1);
    }

    void setCategories(List<CategoryOption> categories) {
        recordSegment.setOptions(categories);
    }

    private JComponent buildRecordPage() {
        JPanel page = page();

        JPanel header = clear(new BorderLayout());
        header.add(label("학습 기록", H1, INK), BorderLayout.WEST);
        header.add(recordSegment, BorderLayout.EAST);
        page.add(header, BorderLayout.NORTH);

        JPanel kpis = new KpiGrid();
        kpis.add(kpiCard(kpiTitle("총 학습 횟수"), totalCountValue, "회", "총 학습 횟수"));
        kpis.add(kpiCard(accuracyTitle, accuracyValue, null, "정답률"));
        kpis.add(kpiCard(kpiTitle("누적 EXP"), totalXpValue, null, "누적 EXP"));
        kpis.add(kpiCard(kpiTitle("전체 오답노트"), wrongCountValue, "문제", "전체 오답노트"));
        wrongCountValue.setToolTipText(WRONG_COUNT_UNKNOWN);

        Card ratesCard = new Card(new BorderLayout(), 4);
        ratesCard.add(categoryAccuracyChart, BorderLayout.CENTER);

        Card historyCard = new Card(new BorderLayout(0, 8), 16);
        JPanel historyHeader = clear(new BorderLayout());
        historyHeader.add(label("풀이 이력", H2.deriveFont(18f), INK), BorderLayout.WEST);
        historyHeader.add(label("최근 " + HistoryPanel.RECENT_LIMIT + "건 · 최신순", SMALL, INK_2), BorderLayout.EAST);
        historyCard.add(historyHeader, BorderLayout.NORTH);
        setUpRecordTable();
        recordListArea.add(tableScroll(recordTable), CARD_TABLE);
        recordListArea.add(emptyMessage("아직 학습 기록이 없습니다."), CARD_EMPTY);
        recordErrorLabel.setFont(BODY);
        recordErrorLabel.setForeground(ERR);
        recordListArea.add(recordErrorLabel, CARD_ERROR);
        historyCard.add(recordListArea, BorderLayout.CENTER);
        historyCard.add(detailScroll(recordDetailArea, 3), BorderLayout.SOUTH);

        ratesCard.setMinimumSize(new Dimension(180, 200));
        historyCard.setMinimumSize(new Dimension(220, 200));
        ratesCard.setPreferredSize(new Dimension(0, 0));
        historyCard.setPreferredSize(new Dimension(0, 0));
        JSplitPane columns = split(JSplitPane.HORIZONTAL_SPLIT, ratesCard, historyCard, 0.4);

        JPanel center = new FitPanel(new BorderLayout(0, GAP));
        center.add(kpis, BorderLayout.NORTH);
        center.add(columns, BorderLayout.CENTER);
        page.add(fitScroll(center), BorderLayout.CENTER);

        GameButton mainButton = new GameButton("메인으로", Variant.GHOST, 52);
        mainButton.addActionListener(e -> onGoMain.run());
        wrongNoteButton.addActionListener(e -> onOpenWrongNote.accept(recordSegment.selectedId()));
        page.add(buttonBar(null, mainButton, wrongNoteButton), BorderLayout.SOUTH);
        return page;
    }

    private void setUpRecordTable() {
        styleTable(recordTable);
        int[][] widths = {{98, 98}, {74, 74}, {120, Integer.MAX_VALUE}, {60, 180}, {52, 52}, {66, 66}};
        applyWidths(recordTable, widths, new int[]{98, 74, 300, 90, 52, 66});
        TableCellRenderer text = new TextCellRenderer() {
            @Override
            Color colorFor(int row, int column) {
                HistoryView.RecordRow r = row < recordRows.size() ? recordRows.get(row) : null;
                if (column == 0 || column == COL_MY_ANSWER) {
                    return INK_2;
                }
                if (column == COL_RESULT && r != null) {
                    return r.correct() ? OK_DARK : ERR;
                }
                if (column == COL_EXP && r != null) {
                    return r.earnedXp() > 0 ? EXP_DARK : INK_3;
                }
                return INK;
            }

            @Override
            boolean bold(int column) {
                return column == COL_RESULT || column == COL_EXP;
            }

            @Override
            boolean rightAligned(int column) {
                return column == COL_EXP;
            }
        };
        for (int column : new int[]{0, 2, COL_MY_ANSWER, COL_RESULT, COL_EXP}) {
            recordTable.getColumnModel().getColumn(column).setCellRenderer(text);
        }
        recordTable.getColumnModel().getColumn(1).setCellRenderer(new PillCellRenderer());
        recordTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showRecordDetail(recordTable.getSelectedRow());
            }
        });
    }

    void showHistory(HistoryView view, Integer wrongCount) {
        if (wrongCount != null && wrongCount < 0) {
            throw new IllegalArgumentException("오답 수는 음수일 수 없습니다.");
        }
        Objects.requireNonNull(view, "HistoryView가 null입니다. 학습 통계를 먼저 받아오세요.");

        wrongCountValue.setText(wrongCount == null ? "—" : wrongCount.toString());
        wrongCountValue.setToolTipText(wrongCount == null ? WRONG_COUNT_UNKNOWN
                : "전체 분야에서 한 번이라도 틀린 고유 문제 수입니다. 복습 완료도 포함합니다.");
        rebuildCategoryRates(view);
        recordSegment.select(view.selectedCategoryId());
        Category selected = view.selectedCategoryId() == null ? null : category(view.selectedCategoryId());
        accuracyTitle.setText(selected == null ? "전체 정답률" : selected.getName() + " 정답률");

        totalCountValue.setText(String.valueOf(view.totalSubmissions()));
        accuracyValue.setText(percent(view.accuracyPercent(), view.totalSubmissions()));
        totalXpValue.setText(String.valueOf(view.totalXp()));

        recordRows = view.recentRecords();
        recordModel.setRowCount(0);
        for (HistoryView.RecordRow row : recordRows) {
            recordModel.addRow(new Object[]{
                    row.answeredAt() == null ? "-" : row.answeredAt().format(ANSWERED_AT_FORMAT),
                    orDash(row.categoryName()),
                    orDash(row.prompt()),
                    orDash(row.myAnswer()),
                    row.correct() ? "정답" : "오답",
                    row.earnedXp() > 0 ? "+" + row.earnedXp() : (row.correct() ? "재정답" : "—")
            });
        }
        showRecordDetail(-1);
        recordListPages.show(recordListArea, recordRows.isEmpty() ? CARD_EMPTY : CARD_TABLE);

        revalidate();
        repaint();
    }

    void showHistoryError(String message) {
        totalCountValue.setText("—");
        accuracyValue.setText("—");
        totalXpValue.setText("—");
        wrongCountValue.setText("—");
        wrongCountValue.setToolTipText(WRONG_COUNT_UNKNOWN);
        categoryAccuracyChart.showError(message == null || message.isBlank()
                ? "분야별 정답률을 불러오지 못했습니다." : message);
        recordRows = List.of();
        recordModel.setRowCount(0);
        recordDetailArea.setText(" ");
        String text = message == null || message.isBlank()
                ? "학습 기록을 불러오지 못했습니다. 다시 시도해 주세요."
                : message;
        recordErrorLabel.setText(html(text));
        recordListPages.show(recordListArea, CARD_ERROR);

        revalidate();
        repaint();
    }

    private void rebuildCategoryRates(HistoryView view) {
        List<CategoryAccuracyChart.CategoryData> data = view.categoryRates().stream()
                .map(rate -> new CategoryAccuracyChart.CategoryData(Category.valueOf(rate.categoryId()),
                        rate.submissions(), rate.accuracyPercent())).toList();
        categoryAccuracyChart.setData(data, view.unavailableCategories());
    }

    private void showRecordDetail(int row) {
        if (row < 0 || row >= recordRows.size()) {
            recordDetailArea.setText("기록을 클릭하면 문제 전체를 볼 수 있어요.");
            recordDetailArea.setCaretPosition(0);
            return;
        }
        HistoryView.RecordRow r = recordRows.get(row);
        recordDetailArea.setText("분야: " + orDash(r.categoryName()) + " / 풀이 시각: " + r.answeredAt()
                + "\n결과: " + (r.correct() ? "정답" : "오답") + " / 획득 EXP: " + r.earnedXp()
                + "\n\n문제: " + orDash(r.prompt()) + "\n내 답: " + orDash(r.myAnswer()));
        recordDetailArea.setCaretPosition(0);
    }

    void setWrongNoteEnabled(boolean enabled) {
        wrongNoteButton.setEnabled(enabled);
        wrongNoteButton.setToolTipText(enabled ? null : "오답노트는 추후 지원 예정입니다.");
    }

    void setOnGoMain(Runnable action) {
        this.onGoMain = (action != null) ? action : () -> { };
    }

    void setOnCategoryChanged(Consumer<String> action) {
        this.onCategoryChanged = (action != null) ? action : id -> { };
    }

    void setOnOpenWrongNote(Consumer<String> action) {
        this.onOpenWrongNote = (action != null) ? action : id -> { };
    }

    private static JLabel kpiTitle(String text) {
        return label(text, SMALL.deriveFont(Font.BOLD), INK_2);
    }

    private static JComponent kpiCard(JLabel title, JLabel value, String unit, String accessibleName) {
        value.getAccessibleContext().setAccessibleName(accessibleName);
        Card card = new Card(new BorderLayout(0, 2), 16);
        card.add(title, BorderLayout.NORTH);
        JPanel valueRow = clear(new FlowLayout(FlowLayout.LEFT, 4, 0));
        valueRow.add(value);
        if (unit != null) {
            valueRow.add(label(unit, BODY_BOLD, INK_3));
        }
        card.add(valueRow, BorderLayout.CENTER);
        return card;
    }

    private static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private static final class KpiGrid extends JPanel {
        KpiGrid() {
            super(new java.awt.GridLayout(1, 4, 14, 14));
            setOpaque(false);
        }

        private int rows() {
            if (getWidth() <= 0) {
                return 1;
            }
            int cellWidth = (getWidth() - 3 * 14) / 4;
            for (Component card : getComponents()) {
                if (card.getPreferredSize().width > cellWidth) {
                    return 2;
                }
            }
            return 1;
        }

        @Override
        public void doLayout() {
            int rows = rows();
            java.awt.GridLayout grid = (java.awt.GridLayout) getLayout();
            if (grid.getRows() != rows) {
                grid.setRows(rows);
                grid.setColumns(rows == 1 ? 4 : 2);
                revalidate();
            }
            super.doLayout();
        }

        @Override
        public Dimension getPreferredSize() {
            int width = 0;
            int height = 0;
            for (Component card : getComponents()) {
                width = Math.max(width, card.getPreferredSize().width);
                height = Math.max(height, card.getPreferredSize().height);
            }
            int rows = rows();
            return new Dimension(width * 2 + 14, rows * height + (rows - 1) * 14);
        }
    }

    private static final class FitPanel extends JPanel implements Scrollable {
        private static final int MIN_CONTENT_WIDTH = 760;
        private static final int MIN_CONTENT_HEIGHT = 460;
        FitPanel(java.awt.LayoutManager layout) {
            super(layout);
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return new Dimension(MIN_CONTENT_WIDTH, MIN_CONTENT_HEIGHT);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(MIN_CONTENT_WIDTH, MIN_CONTENT_HEIGHT);
        }

        @Override
        public int getScrollableUnitIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(java.awt.Rectangle visible, int orientation, int direction) {
            return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() instanceof JViewport viewport && viewport.getWidth() >= MIN_CONTENT_WIDTH;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport viewport && viewport.getHeight() >= MIN_CONTENT_HEIGHT;
        }
    }

}
