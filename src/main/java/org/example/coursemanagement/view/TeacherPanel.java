package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import org.example.coursemanagement.controller.CourseManagementController;

final class TeacherPanel extends JPanel {
    private final CourseAdminPanel courses;
    private final ScheduleAdminPanel schedules;
    private final AuditPanel audit;

    TeacherPanel(CourseManagementController controller, JLabel status) {
        super(new BorderLayout());
        courses = new CourseAdminPanel(controller, status);
        schedules = new ScheduleAdminPanel(controller, status);
        audit = new AuditPanel(controller, status);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Courses", courses);
        tabs.addTab("Timetables", schedules);
        tabs.addTab("Audit log", audit);
        add(tabs);
    }

    void refresh() {
        courses.refresh();
        schedules.refresh();
        audit.refresh();
    }
}
