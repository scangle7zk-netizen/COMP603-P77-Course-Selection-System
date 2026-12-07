package org.example.coursemanagement;

import java.util.List;
import java.util.Objects;

/** M-04 read-only queries of the same repository used by submission. */
final class CourseSelectionQueryService {
    private final CourseSelectionRepository repository;

    public CourseSelectionQueryService(CourseSelectionRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public QueryResult query(String studentId) {
        if (studentId == null || studentId.isBlank()) {
            return new QueryResult(false, List.of());
        }

        return new QueryResult(true, repository.selections().stream()
                .filter(selection -> selection.studentId().equals(studentId))
                .toList());
    }

    public record QueryResult(boolean valid, List<CourseSelectionService.Selection> selections) {
    }
}
