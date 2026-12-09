package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.UserRole;
import org.example.coursemanagement.service.DataChangeListener;
import org.example.coursemanagement.service.ServiceResult;

public final class CourseManagementFrame extends JFrame {
    private final CourseManagementController controller;
    private final JPanel content = new JPanel(new BorderLayout());
    private final JLabel status = new JLabel(" ");
    private final DataChangeListener listener = change -> SwingUtilities.invokeLater(this::queueRefresh);
    private Runnable refresh;
    private boolean refreshPending;

    public CourseManagementFrame(CourseManagementController controller) {
        super("Course Selection System");
        this.controller = controller;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(790, 590));
        setSize(1060, 760);
        setLocationRelativeTo(null);
        content.setBorder(BorderFactory.createEmptyBorder(22, 26, 18, 26));
        setContentPane(content);
        status.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        controller.addDataChangeListener(listener);
        showLogin();
    }

    private void showLogin() {
        refresh = null;
        status.setText(" ");
        LoginPanel login = new LoginPanel(controller, status, this::showDashboard);
        show("Course Selection System", null, login);
        getRootPane().setDefaultButton(login.signInButton());
    }

    private void showDashboard() {
        AbstractUser user = controller.getCurrentUser();
        JLabel session = new JLabel(user.getName() + "  |  " + user.getRole().getDisplayName());
        JPanel right = new JPanel();
        right.add(session);
        right.add(ViewSupport.button("Sign out", () -> {
            var outcome = ViewSupport.attempt(() -> {
                controller.logout();
                return ServiceResult.ok("Signed out.");
            });
            if (outcome.isSuccess()) {
                showLogin();
                status.setText(outcome.getMessage());
            } else {
                ViewSupport.showError(this, outcome.getMessage());
            }
        }));
        getRootPane().setDefaultButton(null);
        status.setText(" ");
        if (user.getRole() == UserRole.STUDENT) {
            StudentPanel student = new StudentPanel(controller, status);
            refresh = student::refresh;
            show("Student dashboard", right, student);
        } else {
            TeacherPanel teacher = new TeacherPanel(controller, status);
            refresh = teacher::refresh;
            show("Teacher dashboard", right, teacher);
        }
        refreshDashboard();
    }

    private void show(String title, JPanel actions, JPanel body) {
        content.removeAll();
        JPanel header = new JPanel(new BorderLayout());
        header.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));
        JLabel heading = new JLabel(title);
        heading.setFont(heading.getFont().deriveFont(Font.BOLD, 25f));
        heading.setForeground(ViewSupport.INK);
        header.add(heading, BorderLayout.WEST);
        if (actions != null) {
            header.add(actions, BorderLayout.EAST);
        }
        content.add(header, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);
        content.add(status, BorderLayout.SOUTH);
        content.revalidate();
        content.repaint();
    }

    private void queueRefresh() {
        if (!refreshPending && refresh != null && isDisplayable()) {
            refreshPending = true;
            SwingUtilities.invokeLater(() -> {
                refreshPending = false;
                refreshDashboard();
            });
        }
    }

    private void refreshDashboard() {
        if (refresh != null) {
            try {
                refresh.run();
            } catch (DataAccessException exception) {
                exception.printStackTrace(System.err);
                status.setText("Could not refresh the data. Sign out and back in to retry.");
            }
        }
    }

    @Override
    public void dispose() {
        controller.removeDataChangeListener(listener);
        if (controller.isLoggedIn()) {
            try {
                controller.logout();
            } catch (DataAccessException exception) {
                exception.printStackTrace(System.err);
            }
        }
        super.dispose();
    }
}
