package org.example.coursemanagement.dao;

import java.util.List;
import java.util.Optional;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.UserRole;

/**
 * Data Access Object interface for persisted Student and Teacher accounts.
 */
public interface UserDAO {
    Optional<AbstractUser> findByRoleAndId(UserRole role, String userId);

    List<AbstractUser> findAll();

    void insert(AbstractUser user);
}
