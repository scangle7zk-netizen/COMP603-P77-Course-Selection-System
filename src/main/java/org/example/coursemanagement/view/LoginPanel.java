package org.example.coursemanagement.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.util.Arrays;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import org.example.coursemanagement.controller.CourseManagementController;
import org.example.coursemanagement.model.StudentUser;
import org.example.coursemanagement.model.UserRole;
import org.example.coursemanagement.service.ServiceResult;

final class LoginPanel extends JPanel {
    private final JComboBox<UserRole> role = rolePicker();
    private final JTextField id = new JTextField(20);
    private final JPasswordField password = new JPasswordField(20);
    private final JButton signIn;

    LoginPanel(CourseManagementController controller, JLabel status, Runnable signedIn) {
        super(new GridBagLayout());
        var form = new ViewSupport.Form().field("Role", role).field("Account ID", id).field("Password", password);
        signIn = ViewSupport.button("Sign in", () -> {
            ServiceResult<?> result = ViewSupport.attempt(() -> controller.login(
                    (UserRole) role.getSelectedItem(), id.getText(), readPassword(password)));
            password.setText("");
            if (result.isSuccess()) {
                signedIn.run();
            } else {
                ViewSupport.showError(this, result.getMessage());
                password.requestFocusInWindow();
            }
        });
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
        buttons.add(ViewSupport.button("Register account", () -> register(controller, status)));
        buttons.add(signIn);
        JPanel card = new JPanel(new BorderLayout(0, 14));
        card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(new java.awt.Color(210, 218, 229)),
                BorderFactory.createEmptyBorder(20, 24, 20, 24)));
        card.add(new JLabel("Sign in to your course account"), BorderLayout.NORTH);
        card.add(form, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout(0, 8));
        footer.add(buttons, BorderLayout.NORTH);
        footer.add(demoAccounts(), BorderLayout.SOUTH);
        card.add(footer, BorderLayout.SOUTH);
        add(card);
    }

    JButton signInButton() {
        return signIn;
    }

    private JPanel demoAccounts() {
        JPanel accounts = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 6));
        accounts.setBorder(BorderFactory.createTitledBorder("Local demo accounts"));
        accounts.add(ViewSupport.button("Student · S001", () -> fillDemo(UserRole.STUDENT, "S001", "student123")));
        accounts.add(ViewSupport.button("Teacher · T001", () -> fillDemo(UserRole.TEACHER, "T001", "teacher123")));
        return accounts;
    }

    private void fillDemo(UserRole demoRole, String demoId, String demoPassword) {
        role.setSelectedItem(demoRole);
        id.setText(demoId);
        password.setText(demoPassword);
        signIn.requestFocusInWindow();
    }

    private void register(CourseManagementController controller, JLabel status) {
        JComboBox<UserRole> registerRole = rolePicker();
        registerRole.setSelectedItem(role.getSelectedItem());
        JTextField registrationId = new JTextField(20);
        JTextField name = new JTextField(20);
        JPasswordField registrationPassword = new JPasswordField(20);
        JSpinner maxCredits = new JSpinner(new SpinnerNumberModel(StudentUser.DEFAULT_MAX_CREDITS, 3, 30, 1));
        JTextField department = new JTextField(20);
        maxCredits.setEnabled(registerRole.getSelectedItem() == UserRole.STUDENT);
        department.setEnabled(registerRole.getSelectedItem() == UserRole.TEACHER);
        registerRole.addActionListener(event -> {
            boolean student = registerRole.getSelectedItem() == UserRole.STUDENT;
            maxCredits.setEnabled(student);
            department.setEnabled(!student);
        });
        var form = new ViewSupport.Form().field("Role", registerRole).field("Account ID", registrationId)
                .field("Full name", name).field("Password", registrationPassword)
                .field("Student credit limit", maxCredits).field("Teacher department", department);
        ViewSupport.edit(this, "Register account", form, status, () -> {
            if (registerRole.getSelectedItem() == UserRole.STUDENT) {
                return controller.registerStudent(registrationId.getText(), name.getText(),
                        readPassword(registrationPassword), (int) maxCredits.getValue());
            }
            return controller.registerTeacher(registrationId.getText(), name.getText(),
                    readPassword(registrationPassword), department.getText());
        });
        registrationPassword.setText("");
    }

    private static JComboBox<UserRole> rolePicker() {
        JComboBox<UserRole> roles = new JComboBox<>(UserRole.values());
        roles.setRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean selected, boolean focus) {
                return super.getListCellRendererComponent(list,
                        value instanceof UserRole userRole ? userRole.getDisplayName() : value,
                        index, selected, focus);
            }
        });
        return roles;
    }

    private static String readPassword(JPasswordField field) {
        char[] value = field.getPassword();
        try {
            return new String(value);
        } finally {
            Arrays.fill(value, '\0');
        }
    }
}
