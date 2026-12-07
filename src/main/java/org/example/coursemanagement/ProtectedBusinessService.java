package org.example.coursemanagement;

import java.io.IOException;
import java.util.Objects;
import java.util.Optional;
import java.util.List;

/** Enforces the same role policy for each CUI business entry before reading or changing business data. */
public final class ProtectedBusinessService {
    private final BusinessRepository repository;
    private final BusinessAuthorization authorization = new BusinessAuthorization();
    private final CourseSelectionService submissions;
    private final TimetableQueryService timetables;
    private final ProtectedCourseSelectionQueryService protectedQueries;
    private final TimetableArrangementService arrangements;

    public ProtectedBusinessService(BusinessRepository repository) {
        this.repository = Objects.requireNonNull(repository);
        submissions = new CourseSelectionService(repository);
        timetables = new TimetableQueryService(repository);
        protectedQueries = new ProtectedCourseSelectionQueryService(repository);
        arrangements = new TimetableArrangementService(repository);
    }

    public Optional<TimetableQueryService.Timetable> queryTimetable(
            AuthenticationService.AuthenticatedUser user, String id) {
        require(user, BusinessAuthorization.Operation.QUERY_TIMETABLE, null);
        return timetables.query(id);
    }

    public void arrange(AuthenticationService.AuthenticatedUser user, String id,
                        BusinessRepository.Arrangement entry) throws IOException {
        require(user, BusinessAuthorization.Operation.ARRANGE_TIMETABLE, id);
        arrangements.arrange(id, entry);
    }

    TimetableArrangementService.Result arrangeInput(AuthenticationService.AuthenticatedUser user, String id,
                                                     TimetableArrangementService.Input input) {
        require(user, BusinessAuthorization.Operation.ARRANGE_TIMETABLE, id);
        return arrangements.submit(id, input);
    }

    ArrangementOptions arrangementOptions(AuthenticationService.AuthenticatedUser user) {
        require(user, BusinessAuthorization.Operation.ARRANGE_TIMETABLE, null);
        return new ArrangementOptions(repository.timetables().stream().map(BusinessRepository.Timetable::id).toList(),
                repository.catalogue());
    }

    record ArrangementOptions(List<String> timetableIds, List<BusinessRepository.Course> courses) {
        ArrangementOptions {
            timetableIds = List.copyOf(timetableIds);
            courses = List.copyOf(courses);
        }
    }

    public CourseSelectionService.SubmissionResult submitSelection(
            AuthenticationService.AuthenticatedUser user, String course) {
        require(user, BusinessAuthorization.Operation.SUBMIT_SELECTION, user == null ? null : user.id());
        return submissions.submit(user.id(), course);
    }

    public Optional<CourseSelectionQueryService.QueryResult> querySelections(
            AuthenticationService.AuthenticatedUser user, String targetStudentId) {
        require(user, BusinessAuthorization.Operation.QUERY_SELECTIONS, targetStudentId);
        return protectedQueries.queryAuthenticated(user, targetStudentId);
    }

    private void require(AuthenticationService.AuthenticatedUser user, BusinessAuthorization.Operation operation,
                         String target) {
        if (!isPersisted(user) || !authorization.allows(user, operation, target)) {
            throw new AccessDeniedException(user == null ? "请先登录" : denial(operation));
        }
    }

    void checkAccess(AuthenticationService.AuthenticatedUser user, BusinessAuthorization.Operation operation,
                     String target) {
        require(user, operation, target);
    }

    private boolean isPersisted(AuthenticationService.AuthenticatedUser user) {
        return user != null && user.belongsTo(repository) && repository.users().stream().anyMatch(saved -> saved.role().equals(user.role())
                && saved.id().equals(user.id()) && saved.name().equals(user.name()));
    }

    private static String denial(BusinessAuthorization.Operation operation) {
        return switch (operation) {
            case ARRANGE_TIMETABLE -> "仅老师可以安排课表";
            case SUBMIT_SELECTION -> "仅学生可以提交本人选课";
            case QUERY_SELECTIONS -> "仅学生可以查询本人选课";
            case QUERY_TIMETABLE -> "当前账号无权查询课表";
        };
    }

    public static final class AccessDeniedException extends IllegalStateException {
        private static final long serialVersionUID = 1L;
        AccessDeniedException(String message) { super(message); }
    }
}
