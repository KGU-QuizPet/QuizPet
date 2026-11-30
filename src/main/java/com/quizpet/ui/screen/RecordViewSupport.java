package main.java.com.quizpet.ui.screen;

import main.java.com.quizpet.model.MultipleChoiceQuestion;
import main.java.com.quizpet.model.Question;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JViewport;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.plaf.basic.BasicSplitPaneDivider;
import javax.swing.plaf.basic.BasicSplitPaneUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static main.java.com.quizpet.ui.screen.RecordUi.*;

final class RecordViewSupport {
    static final DateTimeFormatter ANSWERED_AT_FORMAT = DateTimeFormatter.ofPattern("MM.dd HH:mm");
    static final int TABLE_ROW_HEIGHT = 44;
    static final int CELL_PAD = 8;
    static final String CARD_TABLE = "TABLE";
    static final String CARD_EMPTY = "EMPTY";
    static final String CARD_ERROR = "ERROR";

    private RecordViewSupport() { }

    static JPanel page() {
        JPanel page = clear(new BorderLayout(0, GAP));
        page.setOpaque(true);
        page.setBackground(BG);
        page.setBorder(BorderFactory.createEmptyBorder(PAD_Y, PAD_X, PAD_Y, PAD_X));
        return page;
    }

    static JSplitPane split(int orientation, JComponent first, JComponent second, double weight) {
        JSplitPane columns = new JSplitPane(orientation, first, second);
        columns.setResizeWeight(weight);
        columns.setContinuousLayout(true);
        columns.setOpaque(false);
        columns.setBorder(BorderFactory.createEmptyBorder());
        columns.setDividerSize(GAP);
        columns.setUI(new BasicSplitPaneUI() {
            @Override
            public BasicSplitPaneDivider createDefaultDivider() {
                return new BasicSplitPaneDivider(this) {
                    @Override
                    public void paint(Graphics g) {
                    }
                };
            }
        });
        columns.setBorder(BorderFactory.createEmptyBorder());
        return columns;
    }

    static JComponent buttonBar(JComponent left, JComponent right1, JComponent right2) {
        JPanel bar = clear(new BorderLayout());
        if (left != null) {
            JPanel leftBox = clear(new GridBagLayout());
            leftBox.add(left);
            bar.add(leftBox, BorderLayout.WEST);
        }
        JPanel rightBox = clear(new GridBagLayout());
        GridBagConstraints gap = new GridBagConstraints();
        gap.insets = new Insets(0, 14, 0, 0);
        for (JComponent c : new JComponent[]{right1, right2}) {
            if (c != null) {
                rightBox.add(c, gap);
            }
        }
        bar.add(rightBox, BorderLayout.EAST);
        return bar;
    }

    static JLabel emptyMessage(String text) {
        JLabel label = label(text, BODY, INK_3);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    static JTextArea textArea(Font font, Color color) {
        JTextArea area = new JTextArea();
        area.setFont(font);
        area.setForeground(color);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        return area;
    }

    static JScrollPane scroll(JComponent view) {
        JScrollPane scroll = new JScrollPane(view,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    static JScrollPane detailScroll(JTextArea area, int visibleLines) {
        JScrollPane scroll = scroll(area);
        int lineHeight = area.getFontMetrics(area.getFont()).getHeight();
        Insets insets = area.getInsets();
        scroll.setPreferredSize(new Dimension(0, lineHeight * visibleLines + insets.top + insets.bottom));
        return scroll;
    }

    static JScrollPane fitScroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.getHorizontalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    static JScrollPane tableScroll(JTable table) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(SURFACE);
        JPanel corner = new JPanel();
        corner.setBackground(SURFACE);
        scroll.setCorner(JScrollPane.UPPER_RIGHT_CORNER, corner);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    static void styleTable(JTable table) {
        table.setRowHeight(TABLE_ROW_HEIGHT);
        table.setFont(BODY);
        table.setForeground(INK);
        table.setBackground(SURFACE);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(TRACK);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionBackground(BRAND_SOFT);
        table.setSelectionForeground(INK);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focused, int row, int column) {
                JLabel cell = (JLabel) super.getTableCellRendererComponent(t, value, false, false, row, column);
                cell.setFont(CAPTION);
                cell.setForeground(INK_3);
                cell.setBackground(SURFACE);
                cell.setHorizontalAlignment("EXP".equals(value) ? SwingConstants.RIGHT : SwingConstants.LEFT);
                cell.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 2, 0, LINE),
                        BorderFactory.createEmptyBorder(10, CELL_PAD, 10, CELL_PAD)));
                return cell;
            }
        });
    }

    static void applyWidths(JTable table, int[][] minMax, int[] preferred) {
        for (int i = 0; i < minMax.length; i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            column.setMinWidth(minMax[i][0]);
            column.setMaxWidth(minMax[i][1]);
            column.setPreferredWidth(preferred[i]);
        }
    }

    static String html(String text) {
        return "<html><div style='text-align:center'>"
                + text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") + "</div></html>";
    }

    static String percent(double percent, int submissions) {
        if (submissions <= 0) {
            return "0%";
        }
        return String.format("%.1f%%", percent);
    }

    static String answerText(Question question, String answer) {
        if (question instanceof MultipleChoiceQuestion choice && answer != null) {
            List<String> options = choice.getOptions();
            for (int i = 0; i < options.size(); i++) {
                if (answer.equals(String.valueOf(i + 1))) {
                    return (i + 1) + ". " + options.get(i);
                }
            }
        }
        return answer;
    }

    static String orDash(String text) {
        return (text == null || text.isBlank()) ? "-" : text;
    }

    static final class WideTable extends JTable {
        WideTable(DefaultTableModel model) {
            super(model);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() instanceof JViewport viewport && viewport.getWidth() >= getMinimumSize().width;
        }
    }

    abstract static class TextCellRenderer extends DefaultTableCellRenderer {
        TextCellRenderer() {
            putClientProperty("html.disable", Boolean.TRUE);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            JLabel cell = (JLabel) super.getTableCellRendererComponent(table, display(value, column),
                    selected, false, row, column);
            cell.setBorder(BorderFactory.createEmptyBorder(0, CELL_PAD, 0, CELL_PAD));
            Font font = fontFor(column);
            cell.setFont(font != null ? font : bold(column) ? BODY_BOLD : BODY);
            cell.setHorizontalAlignment(rightAligned(column) ? SwingConstants.RIGHT : SwingConstants.LEFT);
            cell.setForeground(colorFor(row, column));
            String raw = value == null ? "" : value.toString();
            cell.setToolTipText("<html>" + raw.replace("&", "&amp;").replace("<", "&lt;")
                    .replace(">", "&gt;").replace("\n", "<br>") + "</html>");
            return cell;
        }

        Object display(Object value, int column) {
            return value;
        }

        abstract Color colorFor(int row, int column);

        boolean bold(int column) {
            return false;
        }

        boolean rightAligned(int column) {
            return false;
        }

        Font fontFor(int column) {
            return null;
        }
    }

    static final class PillCellRenderer extends JPanel implements TableCellRenderer {
        private final Pill pill = new Pill(" ", INK_3, Color.WHITE, CAPTION);

        PillCellRenderer() {
            super(new GridBagLayout());
            GridBagConstraints cell = new GridBagConstraints();
            cell.anchor = GridBagConstraints.WEST;
            cell.weightx = 1;
            cell.insets = new Insets(0, CELL_PAD, 0, 0);
            add(pill, cell);
        }

        @Override
        public void setBounds(int x, int y, int width, int height) {
            super.setBounds(x, y, width, height);
            doLayout();
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            String name = String.valueOf(value);
            pill.set(name, categoryColor(name), Color.WHITE);
            setBackground(selected ? table.getSelectionBackground() : table.getBackground());
            return this;
        }
    }

}
