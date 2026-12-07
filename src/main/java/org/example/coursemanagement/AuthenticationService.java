package org.example.coursemanagement;

import java.util.Objects;
import java.util.Optional;

/** Establishes a process-local identity only after matching a persisted account credential. */
public final class AuthenticationService {
    private final BusinessRepository repository;
    private AuthenticatedUser current;

    public AuthenticationService(BusinessRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public Optional<AuthenticatedUser> authenticate(String role, String id, String password) {
        logout();
        if (role == null || id == null || id.isBlank() || password == null || password.isBlank()) {
            return Optional.empty();
        }
        return repository.users().stream()
                .filter(user -> user.role().equals(role) && user.id().equals(id))
                .filter(user -> PasswordHashes.matches(password, user.passwordSalt(), user.passwordHash()))
                .findFirst().map(user -> {
                    current = new AuthenticatedUser(repository, user.role(), user.id(), user.name());
                    return current;
                });
    }

    public void logout() {
        if (current != null) current.active = false;
        current = null;
    }

    /** Cannot be constructed by callers; instances are issued only after credential verification. */
    public static final class AuthenticatedUser {
        private final String role;
        private final String id;
        private final String name;
        private final BusinessRepository owner;
        private boolean active = true;

        private AuthenticatedUser(BusinessRepository owner, String role, String id, String name) {
            this.owner = owner;
            this.role = role;
            this.id = id;
            this.name = name;
        }

        public String role() { return role; }
        public String id() { return id; }
        public String name() { return name; }
        boolean belongsTo(BusinessRepository repository) { return active && owner == repository; }
    }
}
