package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.model.Course;
import org.example.coursemanagement.model.Timetable;
import org.example.coursemanagement.model.TimetableEntry;
import org.example.coursemanagement.service.ServiceResult;

final class ScheduleAdminPanel extends JPanel {
    private final CourseManagementController controller;
    private final JLabel status;
    private final JComboBox<Timetable> timetable = new JComboBox<>();
    private final ViewSupport.Rows<TimetableEntry> entries = TimetableViews.entryRows();
    private final JTable table = entries.table("Timetable entries");
    private final WeeklyScheduleGridPanel grid = new WeeklyScheduleGridPanel();
    private final JButton add;
    private final JButton edit;
    private final JButton remove;
    private boolean selecting;

    ScheduleAdminPanel(CourseManagementController controller, JLabel status) {
        super(new BorderLayout(0, 8));
        this.controller = controller;
        this.status = status;
        add = ViewSupport.button("Add slot", () -> editSlot(null));
        edit = ViewSupport.button("Edit slot", () -> editSlot(entries.selected(table)));
        remove = ViewSupport.button("Remove slot", this::deleteSlot);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEADING));
        JLabel label = new JLabel("Timetable");
        label.setLabelFor(timetable);
        actions.add(label);
        actions.add(timetable);
        actions.add(ViewSupport.button("New timetable", this::createTimetable));
        actions.add(add);
        timetable.addActionListener(event -> {
            if (!selecting) {
                try {
                    refreshEntries();
                } catch (DataAccessException exception) {
                    exception.printStackTrace(System.err);
                    entries.set(List.of());
                    grid.setEntries(List.of());
                    updateActions();
                    ViewSupport.showError(this, "The selected timetable could not be loaded.");
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(event -> updateActions());
        updateActions();
        add(actions, BorderLayout.NORTH);
        JPanel list = new JPanel(new BorderLayout(0, 8));
        JPanel editActions = new JPanel(new FlowLayout(FlowLayout.LEADING));
        editActions.add(edit);
        editActions.add(remove);
        list.add(editActions, BorderLayout.NORTH);
        list.add(new JScrollPane(table));
        JTabbedPane views = new JTabbedPane();
        views.addTab("Weekly grid", grid);
        views.addTab("Edit slots", list);
        add(views);
    }

    void refresh() {
        Timetable previous = (Timetable) timetable.getSelectedItem();
        List<Timetable> all = controller.listTimetables();
        var model = new DefaultComboBoxModel<>(all.toArray(Timetable[]::new));
        if (previous != null) {
            all.stream().filter(value -> value.getTimetableId().equals(previous.getTimetableId()))
                    .findFirst().ifPresent(model::setSelectedItem);
        }
        selecting = true;
        try {
            timetable.setModel(model);
        } finally {
            selecting = false;
        }
        refreshEntries();
    }

    private void refreshEntries() {
        Timetable selected = (Timetable) timetable.getSelectedItem();
        List<TimetableEntry> current = selected == null ? List.of() : controller.getTimetableEntries(selected.getTimetableId());
        entries.set(current);
        grid.setEntries(current);
        updateActions();
    }

    private void updateActions() {
        boolean hasRow = table.getSelectedRow() >= 0;
        add.setEnabled(timetable.getSelectedItem() != null);
        edit.setEnabled(hasRow);
        remove.setEnabled(hasRow);
    }

    private void createTimetable() {
        JTextField id = new JTextField(20);
        JTextField title = new JTextField(20);
        var form = new ViewSupport.Form().field("Timetable ID", id).field("Title", title);
        ViewSupport.edit(this, "New timetable", form, status, () -> controller.createTimetable(id.getText(), title.getText()));
    }

    private void editSlot(TimetableEntry entry) {
        Timetable selected = (Timetable) timetable.getSelectedItem();
        if (selected == null) {
            return;
        }
        List<Course> catalogue;
        try {
            catalogue = controller.listAllCourses();
        } catch (DataAccessException exception) {
            exception.printStackTrace(System.err);
            ViewSupport.showError(this, "The course catalogue could not be loaded.");
            return;
        }
        if (catalogue.isEmpty()) {
            ViewSupport.showError(this, "Add a course before scheduling a class.");
            return;
        }
        JComboBox<Course> course = new JComboBox<>(catalogue.toArray(Course[]::new));
        course.setPreferredSize(new Dimension(335, course.getPreferredSize().height));
        JComboBox<String> weekday = new JComboBox<>(WeeklyScheduleGridPanel.DAYS);
        if (entry != null) {
            catalogue.stream().filter(item -> item.getCourseCode().equals(entry.getCourseCode()))
                    .findFirst().ifPresent(course::setSelectedItem);
            weekday.setSelectedIndex(entry.getWeekday() - 1);
        }
        JSpinner start = new JSpinner(new SpinnerNumberModel(entry == null ? 1 : entry.getStartPeriod(), 1, 12, 1));
        JSpinner end = new JSpinner(new SpinnerNumberModel(entry == null ? 1 : entry.getEndPeriod(), 1, 12, 1));
        JTextField room = new JTextField(entry == null ? "" : entry.getLocation(), 20);
        var form = new ViewSupport.Form().field("Course", course).field("Day", weekday)
                .field("First period", start).field("Last period", end).field("Room", room);
        ViewSupport.edit(this, entry == null ? "Add slot" : "Edit slot", form, status, () -> {
            Course selectedCourse = (Course) course.getSelectedItem();
            if (selectedCourse == null) {
                return ServiceResult.fail("Select a course.");
            }
            String code = selectedCourse.getCourseCode();
            int day = weekday.getSelectedIndex() + 1;
            int first = (int) start.getValue();
            int last = (int) end.getValue();
            return entry == null
                    ? controller.addArrangement(selected.getTimetableId(), code, day, first, last, room.getText())
                    : controller.updateArrangement(entry.getEntryId(), code, day, first, last, room.getText());
        });
    }

    private void deleteSlot() {
        TimetableEntry entry = entries.selected(table);
        if (entry != null && ViewSupport.confirm(this, "Remove slot", "Remove " + entry.getCourseCode() + " on "
                + entry.getWeekdayName() + " (" + entry.getPeriodRange() + ")?")) {
            ViewSupport.report(this, status, () -> controller.deleteArrangement(entry.getEntryId()));
        }
    }
}
