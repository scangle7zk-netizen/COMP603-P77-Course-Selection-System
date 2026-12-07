package org.example.coursemanagement;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** M-05 instance-local audit of denied student queries for another student's selections. */
final class CourseSelectionAudit {
    private final Clock clock;
    private final List<Entry> entries = new ArrayList<>();

    CourseSelectionAudit() {
        this(Clock.systemUTC());
    }

    CourseSelectionAudit(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    void recordDeniedQuery(CourseSelectionAuthorization.Identity identity, String targetStudentId) {
        if (identity == null
                || identity.role() != CourseSelectionAuthorization.Role.STUDENT
                || identity.studentId() == null || identity.studentId().isBlank()
                || targetStudentId == null || targetStudentId.isBlank()
                || identity.studentId().equals(targetStudentId)) {
            return;
        }
        entries.add(new Entry(clock.instant(), Operation.QUERY_COURSE_SELECTIONS,
                identity.role(), identity.studentId(), targetStudentId, Outcome.DENIED));
    }

    /** Internal verification snapshot, independent of subsequent appends. */
    List<Entry> snapshot() {
        return List.copyOf(entries);
    }

    record Entry(Instant occurredAt, Operation operation, CourseSelectionAuthorization.Role actorRole,
                 String actorStudentId, String targetStudentId, Outcome outcome) {
    }

    enum Operation {
        QUERY_COURSE_SELECTIONS
    }

    enum Outcome {
        DENIED
    }
}
