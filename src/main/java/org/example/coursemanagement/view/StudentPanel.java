package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.model.Course;
import org.example.coursemanagement.model.CourseSelection;
import org.example.coursemanagement.model.StudentUser;
import org.example.coursemanagement.model.TimetableEntry;

final class StudentPanel extends JPanel {
    private final CourseManagementController controller;
    private final ViewSupport.Rows<Course> courses = new ViewSupport.Rows<>(course -> new Object[]{
            course.getCourseCode(), course.getCourseName(), course.getTeacherName(), course.getCredits(),
            course.getRemainingSeats()}, "Code", "Course", "Teacher", "Credits", "Seats available");
    private final ViewSupport.Rows<CourseSelection> selections = new ViewSupport.Rows<>(selection -> new Object[]{
            selection.getCourseCode(), selection.getCourseName(), selection.getTeacherName(), selection.getCredits()},
            "Code", "Course", "Teacher", "Credits");
    private final WeeklyScheduleGridPanel schedule = new WeeklyScheduleGridPanel();
    private final JComboBox<String> scheduleFilter = new JComboBox<>();
    private List<TimetableEntry> personalEntries = List.of();
    private boolean updatingScheduleFilter;
    private final JTable courseTable = courses.table("Course catalogue");
    private final JTable enrollmentTable = selections.table("My enrolments");
    private final JTextField search = new JTextField(24);
    private final JProgressBar credits;
    private final JLabel status;
    private String activeSearch = "";

    StudentPanel(CourseManagementController controller, JLabel status) {
        super(new BorderLayout());
        this.controller = controller;
        this.status = status;
        StudentUser student = (StudentUser) controller.getCurrentUser();
        credits = new JProgressBar(0, student.getMaxCredits());
        credits.setStringPainted(true);
        credits.getAccessibleContext().setAccessibleName("Credit usage");
        JPanel summary = new JPanel(new BorderLayout(10, 0));
        summary.setBorder(BorderFactory.createEmptyBorder(0, 2, 10, 2));
        JLabel creditLabel = new JLabel("Credit usage");
        creditLabel.setLabelFor(credits);
        summary.add(creditLabel, BorderLayout.WEST);
        summary.add(credits);
        add(summary, BorderLayout.NORTH);

        var enrollTools = new JPanel(new FlowLayout(FlowLayout.LEADING));
        JLabel searchLabel = new JLabel("Find courses");
        searchLabel.setLabelFor(search);
        enrollTools.add(searchLabel);
        enrollTools.add(search);
        search.addActionListener(event -> search());
        enrollTools.add(ViewSupport.button("Search", this::search));
        enrollTools.add(ViewSupport.button("Clear search", () -> {
            search.setText("");
            search();
        }));
        enrollTools.add(rowAction(courseTable, "Enrol in selected course", this::enrol));

        var dropTools = new JPanel(new FlowLayout(FlowLayout.LEADING));
        dropTools.add(rowAction(enrollmentTable, "Drop selected course", this::drop));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Course catalogue", tablePage(enrollTools, courseTable));
        tabs.addTab("My enrolments", tablePage(dropTools, enrollmentTable));
        tabs.addTab("My timetable", schedulePage());
        add(tabs);
    }

    private JPanel tablePage(JPanel tools, JTable table) {
        JPanel page = new JPanel(new BorderLayout(0, 8));
        page.add(tools, BorderLayout.NORTH);
        page.add(new JScrollPane(table));
        return page;
    }

    void refresh() {
        courses.set(findCourses(activeSearch));
        selections.set(controller.getMySelections());
        personalEntries = controller.getMyPersonalSchedule();
        refreshScheduleOptions();
        int used = controller.getMyTotalCredits();
        credits.setValue(used);
        credits.setString(used + " / " + credits.getMaximum() + " credits");
    }

    private JPanel schedulePage() {
        JPanel page = new JPanel(new BorderLayout(0, 8));
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING));
        JLabel label = new JLabel("Timetable");
        label.setLabelFor(scheduleFilter);
        tools.add(label);
        tools.add(scheduleFilter);
        scheduleFilter.addActionListener(event -> {
            if (!updatingScheduleFilter) {
                showSchedule();
            }
        });
        page.add(tools, BorderLayout.NORTH);
        page.add(schedule);
        return page;
    }

    private void refreshScheduleOptions() {
        Object previous = scheduleFilter.getSelectedItem();
        List<String> timetableIds = personalEntries.stream().map(TimetableEntry::getTimetableId)
                .distinct().sorted().toList();
        updatingScheduleFilter = true;
        try {
            scheduleFilter.removeAllItems();
            scheduleFilter.addItem("All timetables");
            timetableIds.forEach(scheduleFilter::addItem);
            if (timetableIds.contains(previous)) {
                scheduleFilter.setSelectedItem(previous);
            }
        } finally {
            updatingScheduleFilter = false;
        }
        showSchedule();
    }

    private void showSchedule() {
        Object selected = scheduleFilter.getSelectedItem();
        schedule.setEntries(scheduleFilter.getSelectedIndex() <= 0 ? personalEntries : personalEntries.stream()
                .filter(entry -> entry.getTimetableId().equals(selected)).toList());
    }

    private List<Course> findCourses(String query) {
        return query.isEmpty() ? controller.listAllCourses() : controller.searchCourses(query);
    }

    private void search() {
        String query = search.getText().strip();
        try {
            List<Course> matches = findCourses(query);
            activeSearch = query;
            courses.set(matches);
            status.setText(matches.isEmpty() ? "No courses match your search."
                    : matches.size() + (matches.size() == 1 ? " course found." : " courses found."));
        } catch (DataAccessException exception) {
            exception.printStackTrace(System.err);
            ViewSupport.showError(this, "The course search could not be completed.");
        }
    }

    private JButton rowAction(JTable table, String label, Runnable action) {
        JButton button = ViewSupport.button(label, action);
        button.setEnabled(false);
        table.getSelectionModel().addListSelectionListener(event -> button.setEnabled(table.getSelectedRow() >= 0));
        return button;
    }

    private void enrol() {
        Course course = courses.selected(courseTable);
        if (course != null) {
            ViewSupport.report(this, status, () -> controller.enrollInCourse(course.getCourseCode()));
        }
    }

    private void drop() {
        CourseSelection selection = selections.selected(enrollmentTable);
        if (selection != null && ViewSupport.confirm(this, "Confirm course drop",
                "Drop " + selection.getCourseCode() + " - " + selection.getCourseName() + "?")) {
            ViewSupport.report(this, status, () -> controller.dropCourse(selection.getCourseCode()));
        }
    }
}
