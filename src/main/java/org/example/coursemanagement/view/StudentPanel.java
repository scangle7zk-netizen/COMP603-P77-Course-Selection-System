package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.model.Course;
import org.example.coursemanagement.model.CourseSelection;
import org.example.coursemanagement.model.TimetableEntry;

final class StudentPanel extends JPanel {
    private final CourseManagementController controller;
    private final ViewSupport.Rows<Course> courses = new ViewSupport.Rows<>(course -> new Object[]{
            course.getCourseCode(), course.getCourseName(), course.getTeacherName(), course.getCredits(),
            course.getRemainingSeats()}, "Code", "Course", "Teacher", "Credits", "Seats available");
    private final ViewSupport.Rows<CourseSelection> selections = new ViewSupport.Rows<>(selection -> new Object[]{
            selection.getCourseCode(), selection.getCourseName(), selection.getTeacherName(), selection.getCredits()},
            "Code", "Course", "Teacher", "Credits");
    private final ViewSupport.Rows<TimetableEntry> schedule = TimetableViews.entryRows();

    StudentPanel(CourseManagementController controller, JLabel status) {
        super(new BorderLayout());
        this.controller = controller;

        JTextField enrollCode = new JTextField(10);
        var enrollTools = new JPanel(new FlowLayout(FlowLayout.LEADING));
        enrollTools.add(new JLabel("Course code"));
        enrollTools.add(enrollCode);
        enrollTools.add(ViewSupport.button("Enrol", () -> ViewSupport.report(this, status,
                () -> controller.enrollInCourse(enrollCode.getText()))));

        JTextField dropCode = new JTextField(10);
        var dropTools = new JPanel(new FlowLayout(FlowLayout.LEADING));
        dropTools.add(new JLabel("Course code"));
        dropTools.add(dropCode);
        dropTools.add(ViewSupport.button("Drop course", () -> ViewSupport.report(this, status,
                () -> controller.dropCourse(dropCode.getText()))));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Course catalogue", tablePage(enrollTools, courses.table("Course catalogue")));
        tabs.addTab("My enrolments", tablePage(dropTools, selections.table("My enrolments")));
        tabs.addTab("My timetable", new JScrollPane(schedule.table("Personal timetable")));
        add(tabs);
    }

    private JPanel tablePage(JPanel tools, javax.swing.JTable table) {
        JPanel page = new JPanel(new BorderLayout(0, 8));
        page.add(tools, BorderLayout.NORTH);
        page.add(new JScrollPane(table));
        return page;
    }

    void refresh() {
        courses.set(controller.listAllCourses());
        selections.set(controller.getMySelections());
        schedule.set(controller.getMyPersonalSchedule());
    }
}
