package org.example.coursemanagement;

import com.formdev.flatlaf.FlatLightLaf;
import java.awt.EventQueue;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Locale;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.dao.DataAccessException;
import org.example.coursemanagement.dao.DatabaseManager;
import org.example.coursemanagement.view.CourseManagementFrame;

public final class CourseManagementGuiApp {
    private CourseManagementGuiApp() {
    }

    public static void main(String[] args) {
        JComponent.setDefaultLocale(Locale.ENGLISH);
        DatabaseManager database = DatabaseManager.getInstance();
        CourseManagementController controller;
        try {
            database.initialize();
            controller = CourseManagementController.createDefault();
        } catch (DataAccessException exception) {
            EventQueue.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "The course database could not open. Close any other running copy and try again.",
                    "Startup error", JOptionPane.ERROR_MESSAGE));
            exception.printStackTrace(System.err);
            return;
        }
        EventQueue.invokeLater(() -> {
            FlatLightLaf.setup();
            CourseManagementFrame frame = new CourseManagementFrame(controller);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent event) {
                    database.shutdownEngine();
                }
            });
            frame.setVisible(true);
        });
    }
}
