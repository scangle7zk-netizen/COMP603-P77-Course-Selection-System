package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.model.AuditEntry;

final class AuditPanel extends JPanel {
    private static final int LIMIT = 200;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");
    private final CourseManagementController controller;
    private final JLabel status;
    private final JTextField keyword = new JTextField(22);
    private final ViewSupport.Rows<AuditEntry> entries = new ViewSupport.Rows<>(entry -> new Object[]{
            TIME_FORMAT.format(entry.getLoggedAt()), entry.getOperation(), entry.getActorRole(), entry.getActorId(),
            entry.getTarget(), entry.getResult(), entry.getDetails()},
            "Time", "Operation", "Role", "Account", "Target", "Result", "Details");
    private String activeKeyword = "";

    AuditPanel(CourseManagementController controller, JLabel status) {
        super(new BorderLayout(0, 8));
        this.controller = controller;
        this.status = status;
        var table = entries.table("Audit records");
        table.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_OFF);
        int[] widths = {152, 170, 120, 100, 126, 100, 430};
        for (int column = 0; column < widths.length; column++) {
            table.getColumnModel().getColumn(column).setPreferredWidth(widths[column]);
        }
        JLabel label = new JLabel("Find activity");
        label.setLabelFor(keyword);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING));
        actions.add(label);
        actions.add(keyword);
        keyword.addActionListener(event -> search());
        actions.add(ViewSupport.button("Search audit log", this::search));
        actions.add(new JLabel("Up to " + LIMIT + " recent records"));
        add(actions, BorderLayout.NORTH);
        add(new JScrollPane(table));
    }

    void refresh() {
        entries.set(controller.getRecentAuditLogs(activeKeyword, LIMIT));
    }

    private void search() {
        String search = keyword.getText().strip();
        try {
            var records = controller.getRecentAuditLogs(search, LIMIT);
            activeKeyword = search;
            entries.set(records);
            status.setText(records.size() + " audit records shown.");
        } catch (DataAccessException exception) {
            exception.printStackTrace(System.err);
            ViewSupport.showError(this, "The audit log could not be loaded.");
        }
    }
}
