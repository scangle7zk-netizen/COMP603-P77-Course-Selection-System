package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.model.Timetable;
import org.example.coursemanagement.model.TimetableEntry;
import org.example.coursemanagement.service.ServiceResult;

final class ScheduleAdminPanel extends JPanel {
    private final CourseManagementController controller;
    private final JLabel status;
    private final JComboBox<Timetable> timetable = new JComboBox<>();
    private final ViewSupport.Rows<TimetableEntry> entries = TimetableViews.entryRows();
    private final JTable table = entries.table("Timetable entries");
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
        actions.add(edit);
        actions.add(remove);
        timetable.addActionListener(event -> {
            if (!selecting) {
                try {
                    refreshEntries();
                } catch (DataAccessException exception) {
                    exception.printStackTrace(System.err);
                    entries.set(List.of());
                    updateActions();
                    ViewSupport.showError(this, "The selected timetable could not be loaded.");
                }
            }
        });
        table.getSelectionModel().addListSelectionListener(event -> updateActions());
        updateActions();
        add(actions, BorderLayout.NORTH);
        add(new JScrollPane(table));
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
        entries.set(selected == null ? List.of() : controller.getTimetableEntries(selected.getTimetableId()));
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
        JTextField course = new JTextField(entry == null ? "" : entry.getCourseCode(), 20);
        JTextField weekday = new JTextField(entry == null ? "" : String.valueOf(entry.getWeekday()), 20);
        JTextField start = new JTextField(entry == null ? "" : String.valueOf(entry.getStartPeriod()), 20);
        JTextField end = new JTextField(entry == null ? "" : String.valueOf(entry.getEndPeriod()), 20);
        JTextField room = new JTextField(entry == null ? "" : entry.getLocation(), 20);
        var form = new ViewSupport.Form().field("Course code", course).field("Weekday (1–7)", weekday)
                .field("First period", start).field("Last period", end).field("Room", room);
        ViewSupport.edit(this, entry == null ? "Add slot" : "Edit slot", form, status, () -> {
            try {
                int day = Integer.parseInt(weekday.getText().strip());
                int first = Integer.parseInt(start.getText().strip());
                int last = Integer.parseInt(end.getText().strip());
                return entry == null
                        ? controller.addArrangement(selected.getTimetableId(), course.getText(), day, first, last, room.getText())
                        : controller.updateArrangement(entry.getEntryId(), course.getText(), day, first, last, room.getText());
            } catch (NumberFormatException exception) {
                return ServiceResult.fail("Weekday and periods must be whole numbers.");
            }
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
