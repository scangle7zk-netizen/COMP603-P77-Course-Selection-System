package org.example.coursemanagement.view;

import java.awt.Color;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.text.ParseException;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.service.ServiceResult;

final class ViewSupport {
    static final Color INK = new Color(30, 49, 74);
    static final Color ACCENT = new Color(38, 85, 153);

    private ViewSupport() {
    }

    static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(event -> action.run());
        return button;
    }

    static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(parent, message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Action could not be completed", JOptionPane.ERROR_MESSAGE);
    }

    static ServiceResult<?> attempt(Supplier<ServiceResult<?>> operation) {
        try {
            return operation.get();
        } catch (DataAccessException exception) {
            exception.printStackTrace(System.err);
            return ServiceResult.fail("A database error interrupted the action. Refresh and check the current data before retrying.");
        }
    }

    static void report(Component parent, JLabel status, Supplier<ServiceResult<?>> operation) {
        ServiceResult<?> result = attempt(operation);
        if (result.isSuccess()) {
            status.setText(result.getMessage());
        } else {
            showError(parent, result.getMessage());
        }
    }

    static void edit(Component parent, String title, Form form, JLabel status,
                     Supplier<ServiceResult<?>> operation) {
        JLabel error = new JLabel(" ");
        error.setForeground(new Color(156, 42, 42));
        form.addError(error);
        while (JOptionPane.showConfirmDialog(parent, form, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            ServiceResult<?> result;
            try {
                form.commitSpinners();
                result = attempt(operation);
            } catch (ParseException exception) {
                result = ServiceResult.fail("Enter a whole number within the range for each numeric field.");
            }
            if (result.isSuccess()) {
                status.setText(result.getMessage());
                return;
            }
            error.setText("<html><div style='width: 300px'>" + result.getMessage().replace("&", "&amp;")
                    .replace("<", "&lt;").replace(">", "&gt;") + "</div></html>");
        }
    }

    static final class Form extends JPanel {
        private int row;

        Form() {
            super(new GridBagLayout());
        }

        Form field(String title, JComponent field) {
            JLabel label = new JLabel(title);
            label.setLabelFor(field);
            GridBagConstraints labelConstraints = constraints(0);
            labelConstraints.anchor = GridBagConstraints.LINE_END;
            add(label, labelConstraints);
            GridBagConstraints fieldConstraints = constraints(1);
            fieldConstraints.weightx = 1;
            fieldConstraints.fill = GridBagConstraints.HORIZONTAL;
            add(field, fieldConstraints);
            row++;
            return this;
        }

        void addError(JLabel error) {
            GridBagConstraints constraints = constraints(0);
            constraints.gridwidth = 2;
            constraints.fill = GridBagConstraints.HORIZONTAL;
            constraints.weightx = 1;
            add(error, constraints);
        }

        void commitSpinners() throws ParseException {
            for (Component component : getComponents()) {
                if (component instanceof JSpinner spinner) {
                    spinner.commitEdit();
                }
            }
        }

        private GridBagConstraints constraints(int column) {
            GridBagConstraints constraints = new GridBagConstraints();
            constraints.gridx = column;
            constraints.gridy = row;
            constraints.insets = new Insets(5, 5, 5, 5);
            return constraints;
        }
    }

    static final class Rows<T> extends AbstractTableModel {
        private final String[] columns;
        private final Function<T, Object[]> values;
        private List<T> rows = List.of();

        Rows(Function<T, Object[]> values, String... columns) {
            this.values = values;
            this.columns = columns;
        }

        JTable table(String name) {
            JTable table = new JTable(this);
            table.setName(name);
            table.getAccessibleContext().setAccessibleName(name);
            table.setAutoCreateRowSorter(true);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setFillsViewportHeight(true);
            table.setRowHeight(27);
            return table;
        }

        void set(List<T> items) {
            rows = List.copyOf(items);
            fireTableDataChanged();
        }

        T selected(JTable table) {
            int viewRow = table.getSelectedRow();
            return viewRow < 0 ? null : rows.get(table.convertRowIndexToModel(viewRow));
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return columns.length;
        }

        @Override
        public String getColumnName(int column) {
            return columns[column];
        }

        @Override
        public Object getValueAt(int row, int column) {
            return values.apply(rows.get(row))[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return rows.isEmpty() ? Object.class : values.apply(rows.get(0))[column].getClass();
        }
    }
}
