package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;
import org.example.coursemanagement.model.TimetableEntry;

final class WeeklyScheduleGridPanel extends JPanel {
    static final String[] DAYS = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
    private static final int PERIODS = 12;
    private static final int SLOT_HEIGHT = 34;
    private static final Color[] COURSE_COLORS = {
            new Color(213, 232, 251), new Color(218, 240, 228), new Color(249, 233, 199),
            new Color(234, 222, 249), new Color(250, 223, 229), new Color(207, 236, 239)
    };

    private final WeekModel model = new WeekModel();
    private final JTable table = new JTable(model);
    private final JLabel summary = new JLabel("No scheduled classes.");

    WeeklyScheduleGridPanel() {
        super(new BorderLayout(0, 8));
        table.setName("Weekly schedule grid");
        table.getAccessibleContext().setAccessibleName("Weekly schedule grid");
        table.setDefaultRenderer(List.class, new SlotRenderer());
        table.setRowSelectionAllowed(false);
        table.setCellSelectionEnabled(false);
        table.setIntercellSpacing(new Dimension(1, 1));
        table.setShowGrid(true);
        table.setGridColor(new Color(224, 230, 237));
        table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setMinWidth(55);
        table.getColumnModel().getColumn(0).setMaxWidth(70);
        table.getColumnModel().getColumn(0).setPreferredWidth(65);
        for (int day = 1; day <= DAYS.length; day++) {
            table.getColumnModel().getColumn(day).setPreferredWidth(108);
        }
        summary.setBorder(BorderFactory.createEmptyBorder(3, 4, 4, 0));
        add(new JScrollPane(table));
        add(summary, BorderLayout.SOUTH);
        setEntries(List.of());
    }

    void setEntries(List<TimetableEntry> entries) {
        model.setEntries(entries);
        for (int period = 0; period < PERIODS; period++) {
            int count = 1;
            for (int day = 0; day < DAYS.length; day++) {
                count = Math.max(count, model.slot(period, day).size());
            }
            table.setRowHeight(period, count * SLOT_HEIGHT);
        }
        summary.setText(entries.isEmpty() ? "No scheduled classes."
                : entries.size() + (entries.size() == 1 ? " scheduled class." : " scheduled classes."));
    }

    private static final class WeekModel extends AbstractTableModel {
        private final List<List<List<TimetableEntry>>> slots = new ArrayList<>();

        WeekModel() {
            for (int period = 0; period < PERIODS; period++) {
                List<List<TimetableEntry>> week = new ArrayList<>();
                for (String day : DAYS) {
                    week.add(new ArrayList<>());
                }
                slots.add(week);
            }
        }

        void setEntries(List<TimetableEntry> entries) {
            for (List<List<TimetableEntry>> week : slots) {
                week.forEach(List::clear);
            }
            for (TimetableEntry entry : entries) {
                for (int period = entry.getStartPeriod(); period <= entry.getEndPeriod(); period++) {
                    slot(period - 1, entry.getWeekday() - 1).add(entry);
                }
            }
            fireTableDataChanged();
        }

        List<TimetableEntry> slot(int period, int day) {
            return slots.get(period).get(day);
        }

        @Override
        public int getRowCount() {
            return PERIODS;
        }

        @Override
        public int getColumnCount() {
            return DAYS.length + 1;
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? "Period" : DAYS[column - 1];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Integer.class : List.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            return column == 0 ? row + 1 : List.copyOf(slot(row, column - 1));
        }
    }

    private static final class SlotRenderer extends JPanel implements TableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                boolean focus, int row, int column) {
            removeAll();
            List<?> entries = (List<?>) value;
            setBackground(column > 5 ? new Color(245, 247, 251) : Color.WHITE);
            setLayout(new GridLayout(Math.max(1, entries.size()), 1, 0, 1));
            var tooltip = new java.util.StringJoiner(" | ");
            for (Object item : entries) {
                TimetableEntry entry = (TimetableEntry) item;
                String label = entry.getCourseCode() + " / " + entry.getLocation();
                JLabel card = new JLabel(label, SwingConstants.CENTER);
                card.putClientProperty("html.disable", Boolean.TRUE);
                card.setOpaque(true);
                card.setForeground(ViewSupport.INK);
                card.setBackground(COURSE_COLORS[Math.floorMod(entry.getCourseCode().hashCode(), COURSE_COLORS.length)]);
                card.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
                tooltip.add(entry.getCourseCode() + " " + entry.getCourseName() + ", " + entry.getLocation()
                        + ", " + entry.getPeriodRange() + ", " + entry.getTimetableId());
                add(card);
            }
            setToolTipText(entries.isEmpty() ? null : tooltip.toString());
            return this;
        }
    }
}
