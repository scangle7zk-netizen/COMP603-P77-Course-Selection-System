package org.example.coursemanagement;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.EventQueue;
import javax.swing.JOptionPane;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.dao.DatabaseManager;
import org.example.coursemanagement.view.CourseManagementFrame;

public final class CourseManagementGuiApp {
    private CourseManagementGuiApp() {
    }

    public static void main(String[] args) {
        CourseManagementController controller;
        try {
            DatabaseManager.getInstance().initialize();
            controller = CourseManagementController.createDefault();
        } catch (DataAccessException exception) {
            EventQueue.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "The course database could not open. Close any other running copy and try again.",
                    "Startup error", JOptionPane.ERROR_MESSAGE));
            exception.printStackTrace(System.err);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(
                DatabaseManager.getInstance()::shutdownSafely, "derby-shutdown"));
        EventQueue.invokeLater(() -> {
            FlatLightLaf.setup();
            new CourseManagementFrame(controller).setVisible(true);
        });
    }
}
