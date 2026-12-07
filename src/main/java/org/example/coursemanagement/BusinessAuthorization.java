package org.example.coursemanagement;

/** The small role matrix for the real business entry points. */
final class BusinessAuthorization {
    boolean allows(AuthenticationService.AuthenticatedUser user, Operation operation, String targetId) {
        if (user == null || user.id() == null || user.id().isBlank()) return false;
        return switch (operation) {
            case QUERY_TIMETABLE -> is(user, "STUDENT") || is(user, "TEACHER");
            case ARRANGE_TIMETABLE -> is(user, "TEACHER");
            case SUBMIT_SELECTION -> is(user, "STUDENT") && user.id().equals(targetId);
            case QUERY_SELECTIONS -> is(user, "STUDENT") && user.id().equals(targetId);
        };
    }

    private boolean is(AuthenticationService.AuthenticatedUser user, String role) {
        return role.equals(user.role());
    }

    enum Operation { QUERY_TIMETABLE, ARRANGE_TIMETABLE, SUBMIT_SELECTION, QUERY_SELECTIONS }
}
