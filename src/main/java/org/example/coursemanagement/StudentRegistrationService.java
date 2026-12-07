package org.example.coursemanagement;

/** Student profile registration writes the shared business snapshot before returning success. */
public final class StudentRegistrationService {
    private final UserRegistrationService registrations;

    public StudentRegistrationService(BusinessRepository repository) {
        registrations = new UserRegistrationService(repository);
    }

    public RegistrationResult register(String studentId, String name, String password) {
        var result = registrations.register("STUDENT", studentId, name, password);
        return new RegistrationResult(result.successful(), studentId, name, Role.STUDENT,
                result.message(), result.auditResult());
    }

    public enum Role {
        STUDENT
    }

    /** The registration result deliberately excludes the password. */
    public record RegistrationResult(boolean successful, String studentId, String name, Role role,
                                     String message, String auditResult) {
    }
}
