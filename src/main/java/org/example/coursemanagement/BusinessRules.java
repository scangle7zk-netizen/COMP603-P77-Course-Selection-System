package org.example.coursemanagement;

import java.util.List;
import java.util.Set;

/** Shared domain invariants, also checked when restoring untrusted persistent data. */
final class BusinessRules {
    private BusinessRules() { }

    static void validateUser(BusinessRepository.User user) {
        if (user == null || user.role() == null || !Set.of("STUDENT", "TEACHER").contains(user.role())
                || blank(user.id()) || blank(user.name())) throw new IllegalArgumentException("角色、标识或姓名无效");
        PasswordHashes.validate(user.passwordSalt(), user.passwordHash());
    }

    static void requireNewUser(String role, String id, List<BusinessRepository.User> users) {
        if (users.stream().anyMatch(old -> old.role().equals(role) && old.id().equals(id))) {
            throw new IllegalArgumentException("同角色标识已存在");
        }
    }

    static void validateArrangement(BusinessRepository.Arrangement entry, List<String> courses) {
        if (entry == null || !courses.contains(entry.courseName())) throw new IllegalArgumentException("课程不在目录中");
        if (entry.weekday() < 1 || entry.weekday() > 7) throw new IllegalArgumentException("星期须为1至7");
        if (entry.startPeriod() < 1 || entry.endPeriod() < entry.startPeriod()) {
            throw new IllegalArgumentException("节次须为正整数且开始不晚于结束");
        }
        if (blank(entry.location())) throw new IllegalArgumentException("地点不能为空");
    }

    private static boolean blank(String value) { return value == null || value.isBlank(); }
}
