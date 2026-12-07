package org.example.coursemanagement;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** Selection query used by the authenticated business facade; legacy seams are package internal. */
final class ProtectedCourseSelectionQueryService {
    private final BiPredicate<CourseSelectionAuthorization.Identity, String> authorization;
    private final Function<String, CourseSelectionQueryService.QueryResult> queries;
    private final CourseSelectionAudit audit;

    public ProtectedCourseSelectionQueryService(CourseSelectionRepository repository) {
        this(repository, new CourseSelectionAudit());
    }

    ProtectedCourseSelectionQueryService(CourseSelectionRepository repository, CourseSelectionAudit audit) {
        this(new CourseSelectionAuthorization()::allowsQuery, new CourseSelectionQueryService(repository)::query, audit);
    }

    ProtectedCourseSelectionQueryService(
            BiPredicate<CourseSelectionAuthorization.Identity, String> authorization,
            Function<String, CourseSelectionQueryService.QueryResult> queries) {
        this(authorization, queries, new CourseSelectionAudit());
    }

    ProtectedCourseSelectionQueryService(
            BiPredicate<CourseSelectionAuthorization.Identity, String> authorization,
            Function<String, CourseSelectionQueryService.QueryResult> queries,
            CourseSelectionAudit audit) {
        this.authorization = Objects.requireNonNull(authorization);
        this.queries = Objects.requireNonNull(queries);
        this.audit = Objects.requireNonNull(audit);
    }

    /** Empty means no permission was granted; an allowed query can itself contain no records. */
    Optional<CourseSelectionQueryService.QueryResult> query(
            CourseSelectionAuthorization.Identity identity, String targetStudentId) {
        if (!authorization.test(identity, targetStudentId)) {
            audit.recordDeniedQuery(identity, targetStudentId);
            return Optional.empty();
        }
        return Optional.of(queries.apply(targetStudentId));
    }

    Optional<CourseSelectionQueryService.QueryResult> queryAuthenticated(
            AuthenticationService.AuthenticatedUser user, String targetStudentId) {
        if (!new BusinessAuthorization().allows(user, BusinessAuthorization.Operation.QUERY_SELECTIONS, targetStudentId)) {
            return Optional.empty();
        }
        return query(new CourseSelectionAuthorization.Identity(CourseSelectionAuthorization.Role.STUDENT, user.id()),
                targetStudentId);
    }
}
