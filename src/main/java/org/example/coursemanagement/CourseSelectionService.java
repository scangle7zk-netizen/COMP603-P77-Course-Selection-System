package org.example.coursemanagement;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/** M-04 validation and submission to the shared selection repository. */
final class CourseSelectionService {
    private final CourseSelectionRepository repository;

    public CourseSelectionService(CourseSelectionRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public SubmissionResult submit(String studentId, String courseName) {
        if (studentId == null || studentId.isBlank()) {
            return new SubmissionResult(false, studentId, courseName, "学号不能为空", "REJECTED");
        }
        if (courseName == null || !repository.courses().contains(courseName)) {
            return new SubmissionResult(false, studentId, courseName, "课程不在目录中", "REJECTED");
        }

        try {
            repository.append(new Selection(studentId, courseName));
        } catch (IOException exception) {
            return new SubmissionResult(false, studentId, courseName, "选课未保存：" + exception.getMessage(), "SAVE_FAILED");
        }
        return new SubmissionResult(true, studentId, courseName, "", "SUCCESS");
    }

    public List<Selection> selections() {
        return repository.selections();
    }

    public record Selection(String studentId, String courseName) {
    }

    public record SubmissionResult(boolean successful, String studentId, String courseName, String message,
                                   String auditResult) {
    }
}
