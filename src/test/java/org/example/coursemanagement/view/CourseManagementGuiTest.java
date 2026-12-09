package org.example.coursemanagement.view;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JProgressBar;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DatabaseManager;
import org.example.coursemanagement.model.Course;
import org.example.coursemanagement.model.Timetable;
import org.example.coursemanagement.model.TimetableEntry;
import org.example.coursemanagement.model.UserRole;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class CourseManagementGuiTest {
    @Rule
    public final TemporaryFolder temporary = new TemporaryFolder();

    private DatabaseManager database;
    private CourseManagementController controller;
    private CourseManagementFrame frame;

    @Before
    public void start() throws Exception {
        assumeFalse("The Swing window tests require a graphical desktop.", GraphicsEnvironment.isHeadless());
        Path path = temporary.getRoot().toPath().resolve("course-db");
        database = DatabaseManager.getInstance();
        database.configureForTesting(path);
        database.initialize();
        openWindow();
    }

    @After
    public void stop() throws Exception {
        if (frame != null) {
            onEdt(frame::dispose);
        }
        if (database != null) {
            database.resetToDefaultPath();
        }
    }

    @Test
    public void studentSearchesEnrolsAndConfirmsDropAgainstDerby() throws Exception {
        onEdt(() -> {
            signIn("Student · S001", UserRole.STUDENT);
            assertCredits("4 / 15 credits");
            field(frame, "Find courses", JTextField.class).setText("COMP610");
            button(frame, "Search").doClick();
            JTable catalogue = table("Course catalogue");
            assertEquals(1, catalogue.getRowCount());
            assertEquals("COMP610", catalogue.getValueAt(0, 0));
            assertFalse(button(frame, "Enrol in selected course").isEnabled());
            selectRow(catalogue, "COMP610", 0);
            button(frame, "Enrol in selected course").doClick();
        });
        flushRefresh();
        onEdt(() -> {
            assertCredits("8 / 15 credits");
            assertEquals(1, table("Course catalogue").getRowCount());
            tab(frame, "My timetable");
            assertGridCourse("COMP610", 3, 2);
            assertGridCourse("COMP610", 4, 2);
            tab(frame, "My enrolments");
            JTable enrolled = table("My enrolments");
            assertEquals(2, enrolled.getRowCount());
            selectRow(enrolled, "COMP610", 0);
            dialog("Confirm course drop", button(frame, "Drop selected course"), pane ->
                    pane.setValue(JOptionPane.NO_OPTION));
            assertEquals(2, enrolled.getRowCount());
            assertCredits("8 / 15 credits");
            dialog("Confirm course drop", button(frame, "Drop selected course"), pane ->
                    pane.setValue(JOptionPane.YES_OPTION));
        });
        flushRefresh();
        onEdt(() -> {
            assertEquals(1, table("My enrolments").getRowCount());
            assertCredits("4 / 15 credits");
            tab(frame, "My timetable");
            assertTrue(gridEntries(3, 2).isEmpty());
        });

        onEdt(frame::dispose);
        database.shutdownSafely();
        database.initialize();
        openWindow();
        onEdt(() -> {
            signIn("Student · S001", UserRole.STUDENT);
            tab(frame, "My enrolments");
            assertEquals("COMP603", table("My enrolments").getValueAt(0, 0));
            assertCredits("4 / 15 credits");
        });
    }

    @Test
    public void teacherSchedulesEditsAndRemovesWithGridAndAuditRefresh() throws Exception {
        onEdt(() -> {
            signIn("Teacher · T001", UserRole.TEACHER);
            tab(frame, "Timetables");
            JComboBox<?> timetable = field(frame, "Timetable", JComboBox.class);
            selectItem(timetable, item -> item instanceof Timetable value
                    && value.getTimetableId().equals("TT-2026-S2"));
            assertTrue(gridEntries(6, 7).isEmpty());
            dialog("Add slot", button(frame, "Add slot"), pane -> {
                selectItem(field(pane, "Course", JComboBox.class), item -> item instanceof Course value
                        && value.getCourseCode().equals("COMP610"));
                field(pane, "Day", JComboBox.class).setSelectedItem("Sunday");
                field(pane, "First period", JSpinner.class).setValue(6);
                field(pane, "Last period", JSpinner.class).setValue(7);
                field(pane, "Room", JTextField.class).setText("GUI-101");
                pane.setValue(JOptionPane.OK_OPTION);
            });
        });
        flushRefresh();
        onEdt(() -> {
            assertGridCourse("COMP610", 6, 7);
            assertGridCourse("COMP610", 7, 7);
            assertEquals("GUI-101", gridEntries(7, 7).get(0).getLocation());

            tab(frame, "Edit slots");
            selectRow(table("Timetable entries"), "COMP610", 1);
            dialog("Edit slot", button(frame, "Edit slot"), pane -> {
                assertEquals("Sunday", field(pane, "Day", JComboBox.class).getSelectedItem());
                assertEquals(7, field(pane, "Last period", JSpinner.class).getValue());
                field(pane, "Room", JTextField.class).setText("GUI-202");
                pane.setValue(JOptionPane.OK_OPTION);
            });
        });
        flushRefresh();
        onEdt(() -> {
            tab(frame, "Weekly grid");
            assertEquals("GUI-202", gridEntries(7, 7).get(0).getLocation());
            tab(frame, "Edit slots");
            selectRow(table("Timetable entries"), "COMP610", 1);
            dialog("Remove slot", button(frame, "Remove slot"), pane -> pane.setValue(JOptionPane.YES_OPTION));
        });
        flushRefresh();
        onEdt(() -> {
            tab(frame, "Weekly grid");
            assertTrue(gridEntries(6, 7).isEmpty());
            tab(frame, "Audit log");
            field(frame, "Find activity", JTextField.class).setText("DELETE_ARRANGEMENT");
            button(frame, "Search audit log").doClick();
            JTable audit = table("Audit records");
            assertEquals(1, audit.getRowCount());
            assertEquals("DELETE_ARRANGEMENT", audit.getValueAt(0, 1));
            assertEquals("SUCCESS", audit.getValueAt(0, 5));
            button(frame, "Sign out").doClick();
            assertFalse(controller.isLoggedIn());
            assertTrue(button(frame, "Sign in").isEnabled());
        });
    }

    private void openWindow() throws Exception {
        controller = CourseManagementController.createDefault();
        onEdt(() -> {
            JComponent.setDefaultLocale(Locale.ENGLISH);
            FlatLightLaf.setup();
            frame = new CourseManagementFrame(controller);
            frame.setLocation(-4000, -4000);
            frame.setVisible(true);
        });
    }

    private void signIn(String demoButton, UserRole expectedRole) {
        button(frame, demoButton).doClick();
        assertFalse(controller.isLoggedIn());
        button(frame, "Sign in").doClick();
        assertNotNull(controller.getCurrentUser());
        assertEquals(expectedRole, controller.getCurrentUser().getRole());
    }

    private void assertCredits(String expected) {
        assertEquals(expected, component(frame, JProgressBar.class, item -> true).getString());
    }

    private void assertGridCourse(String courseCode, int period, int day) {
        assertTrue(gridEntries(period, day).stream().anyMatch(entry -> entry.getCourseCode().equals(courseCode)));
    }

    @SuppressWarnings("unchecked")
    private List<TimetableEntry> gridEntries(int period, int day) {
        return (List<TimetableEntry>) table("Weekly schedule grid").getValueAt(period - 1, day);
    }

    private JTable table(String name) {
        return component(frame, JTable.class, item -> name.equals(item.getName()));
    }

    private static void selectItem(JComboBox<?> combo, Predicate<Object> matches) {
        for (int index = 0; index < combo.getItemCount(); index++) {
            if (matches.test(combo.getItemAt(index))) {
                combo.setSelectedIndex(index);
                return;
            }
        }
        fail("Expected choice was not in the dropdown.");
    }

    private static void selectRow(JTable table, String value, int column) {
        for (int row = 0; row < table.getRowCount(); row++) {
            if (value.equals(table.getValueAt(row, column))) {
                table.setRowSelectionInterval(row, row);
                return;
            }
        }
        fail("Could not find table row for " + value);
    }

    private static void tab(Container parent, String title) {
        JTabbedPane tabs = component(parent, JTabbedPane.class, item -> item.indexOfTab(title) >= 0);
        tabs.setSelectedIndex(tabs.indexOfTab(title));
    }

    private static JButton button(Container parent, String text) {
        return component(parent, JButton.class, item -> text.equals(item.getText()));
    }

    private static <T extends Component> T field(Container parent, String label, Class<T> type) {
        JLabel component = component(parent, JLabel.class,
                item -> label.equals(item.getText()) && type.isInstance(item.getLabelFor()));
        return type.cast(component.getLabelFor());
    }

    private static <T extends Component> T component(Container parent, Class<T> type, Predicate<T> matches) {
        T found = find(parent, type, matches);
        if (found == null) {
            throw new AssertionError("Missing Swing component of type " + type.getSimpleName());
        }
        return found;
    }

    private static <T extends Component> T find(Container parent, Class<T> type, Predicate<T> matches) {
        for (Component child : parent.getComponents()) {
            if (type.isInstance(child) && matches.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T nested = find(container, type, matches);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private void dialog(String title, JButton trigger, Consumer<JOptionPane> action) {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        AtomicReference<JDialog> handled = new AtomicReference<>();
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5);
        Timer timer = new Timer(20, event -> {
            for (Window window : frame.getOwnedWindows()) {
                if (window instanceof JDialog dialog && dialog.isShowing() && title.equals(dialog.getTitle())) {
                    if (dialog == handled.get()) {
                        continue;
                    }
                    try {
                        if (!handled.compareAndSet(null, dialog)) {
                            JLabel error = component(dialog, JLabel.class, label -> label.getText() != null
                                    && label.getText().startsWith("<html><div"));
                            throw new AssertionError("Dialog reopened with validation error: " + error.getText());
                        }
                        action.accept(component(dialog, JOptionPane.class, item -> true));
                    } catch (AssertionError | RuntimeException exception) {
                        failure.set(exception);
                        dialog.dispose();
                    }
                    return;
                }
            }
            if (System.nanoTime() > deadline) {
                ((Timer) event.getSource()).stop();
                failure.set(new AssertionError("Expected dialog was not shown: " + title));
                for (Window window : frame.getOwnedWindows()) {
                    window.dispose();
                }
            }
        });
        timer.start();
        try {
            trigger.doClick();
        } finally {
            timer.stop();
        }
        if (failure.get() != null) {
            throw new AssertionError("Could not complete dialog " + title, failure.get());
        }
        assertNotNull("Expected dialog was not shown: " + title, handled.get());
    }

    private static void onEdt(Runnable action) throws Exception {
        SwingUtilities.invokeAndWait(action);
    }

    private static void flushRefresh() throws Exception {
        onEdt(() -> { });
        onEdt(() -> { });
    }
}
