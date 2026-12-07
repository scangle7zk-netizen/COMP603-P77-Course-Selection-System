package org.example.coursemanagement;

import java.io.IOException;
import java.util.Objects;

/** Registers a local profile; this does not authenticate identity or confer trusted permissions. */
final class UserRegistrationService {
    private final BusinessRepository repository;

    UserRegistrationService(BusinessRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    Result register(String role, String id, String name, String password) {
        try {
            if (!"STUDENT".equals(role) && !"TEACHER".equals(role)) {
                throw new IllegalArgumentException("注册角色无效");
            }
            requireText(id, role.equals("STUDENT") ? "学号" : "工号");
            requireText(name, "姓名");
            requireText(password, "密码");
            BusinessRules.requireNewUser(role, id, repository.users());
            repository.addUser(PasswordHashes.user(role, id, name, password));
            return new Result(true, "", "SUCCESS");
        } catch (IllegalArgumentException exception) {
            return new Result(false, exception.getMessage(), "REJECTED");
        } catch (IOException exception) {
            return new Result(false, "资料未保存：" + exception.getMessage(), "SAVE_FAILED");
        }
    }

    private static void requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + "不能为空或仅含空白");
        }
    }

    record Result(boolean successful, String message, String auditResult) { }
}
