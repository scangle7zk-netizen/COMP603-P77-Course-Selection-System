package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.model.Course;

final class CourseAdminPanel extends JPanel {
    private final CourseManagementController controller;
    private final JLabel status;
    private final ViewSupport.Rows<Course> courses = new ViewSupport.Rows<>(course -> new Object[]{
            course.getCourseCode(), course.getCourseName(), course.getTeacherName(),
            course.getCredits(), course.getEnrolledCount(), course.getCapacity()},
            "Code", "Course", "Teacher", "Credits", "Enrolled", "Capacity");
    private final JTable table = courses.table("Manage courses");

    CourseAdminPanel(CourseManagementController controller, JLabel status) {
        super(new BorderLayout(0, 8));
        this.controller = controller;
        this.status = status;
        JButton edit = ViewSupport.button("Edit course", () -> edit(courses.selected(table)));
        JButton delete = ViewSupport.button("Delete course", this::delete);
        JButton roster = ViewSupport.button("View roster", this::roster);
        edit.setEnabled(false);
        delete.setEnabled(false);
        roster.setEnabled(false);
        table.getSelectionModel().addListSelectionListener(event -> {
            boolean selected = table.getSelectedRow() >= 0;
            edit.setEnabled(selected);
            delete.setEnabled(selected);
            roster.setEnabled(selected);
        });
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING));
        actions.add(ViewSupport.button("Add course", () -> edit(null)));
        actions.add(edit);
        actions.add(delete);
        actions.add(roster);
        add(actions, BorderLayout.NORTH);
        add(new JScrollPane(table));
    }

    void refresh() {
        courses.set(controller.listAllCourses());
    }

    private void edit(Course course) {
        JTextField code = new JTextField(course == null ? "" : course.getCourseCode(), 24);
        code.setEditable(course == null);
        JTextField name = new JTextField(course == null ? "" : course.getCourseName(), 24);
        JTextField teacher = new JTextField(course == null ? controller.getCurrentUser().getName()
                : course.getTeacherName(), 24);
        JSpinner credits = new JSpinner(new SpinnerNumberModel(course == null ? 3 : course.getCredits(), 1, 12, 1));
        JSpinner capacity = new JSpinner(new SpinnerNumberModel(course == null ? 30 : course.getCapacity(), 1, 500, 1));
        JTextField description = new JTextField(course == null ? "" : course.getDescription(), 24);
        var form = new ViewSupport.Form().field("Course code", code).field("Course name", name)
                .field("Teacher", teacher).field("Credits", credits).field("Capacity", capacity)
                .field("Description", description);
        ViewSupport.edit(this, course == null ? "Add course" : "Edit course", form, status,
                () -> course == null
                ? controller.createCourse(code.getText(), name.getText(), teacher.getText(),
                        (int) credits.getValue(), (int) capacity.getValue(), description.getText())
                : controller.updateCourse(course.getCourseCode(), name.getText(), teacher.getText(),
                        (int) credits.getValue(), (int) capacity.getValue(), description.getText()));
    }

    private void delete() {
        Course course = courses.selected(table);
        if (course != null && ViewSupport.confirm(this, "Delete course",
                "Delete " + course.getCourseCode() + " - " + course.getCourseName() + "?")) {
            ViewSupport.report(this, status, () -> controller.deleteCourse(course.getCourseCode()));
        }
    }

    private void roster() {
        Course course = courses.selected(table);
        if (course == null) {
            return;
        }
        try {
            List<String> ids = controller.getCourseRoster(course.getCourseCode());
            Object body = ids.isEmpty() ? "No students are enrolled."
                    : new JScrollPane(new JList<>(ids.toArray(String[]::new)));
            JOptionPane.showMessageDialog(this, body, course.getCourseCode() + " enrolment roster",
                    JOptionPane.INFORMATION_MESSAGE);
        } catch (DataAccessException exception) {
            exception.printStackTrace(System.err);
            ViewSupport.showError(this, "The enrolment roster could not be loaded.");
        }
    }
}
