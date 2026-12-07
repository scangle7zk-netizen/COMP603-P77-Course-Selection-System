package org.example.coursemanagement;

/** M-05 allow rule for querying a student's own course selections. */
public final class CourseSelectionAuthorization {
    public boolean allowsQuery(Identity identity, String targetStudentId) {
        return identity != null
                && identity.role() == Role.STUDENT
                && identity.studentId() != null
                && !identity.studentId().isBlank()
                && targetStudentId != null
                && !targetStudentId.isBlank()
                && identity.studentId().equals(targetStudentId);
    }

    /** The caller must establish this identity; constructing it does not authenticate a user. */
    public record Identity(Role role, String studentId) {
    }

    public enum Role {
        STUDENT, TEACHER
    }
}
