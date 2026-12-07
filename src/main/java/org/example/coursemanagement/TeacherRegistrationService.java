package org.example.coursemanagement;

/** Teacher profile registration does not verify teaching qualification or authenticate a session. */
public final class TeacherRegistrationService {
    private final UserRegistrationService registrations;

    public TeacherRegistrationService(BusinessRepository repository) {
        registrations = new UserRegistrationService(repository);
    }

    public RegistrationResult register(String teacherId, String name, String password) {
        var result = registrations.register("TEACHER", teacherId, name, password);
        return new RegistrationResult(result.successful(), teacherId, name, Role.TEACHER,
                result.message(), result.auditResult());
    }

    public enum Role {
        TEACHER
    }

    /** The registration result deliberately excludes the password. */
    public record RegistrationResult(boolean successful, String teacherId, String name, Role role,
                                     String message, String auditResult) {
    }
}
