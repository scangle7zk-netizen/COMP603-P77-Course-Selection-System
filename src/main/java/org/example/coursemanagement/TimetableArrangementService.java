package org.example.coursemanagement;

import java.io.IOException;
import java.util.Objects;

/** Validates arrangement commands and distinguishes business rejection from persistence failure. */
final class TimetableArrangementService {
    private final BusinessRepository repository;

    TimetableArrangementService(BusinessRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    void arrange(String id, BusinessRepository.Arrangement entry) throws IOException {
        BusinessRules.validateArrangement(entry, repository.courses());
        if (repository.timetables().stream().noneMatch(table -> table.id().equals(id))) {
            throw new IllegalArgumentException("课表不存在");
        }
        repository.arrange(id, entry);
    }

    Result submit(String id, Input input) {
        try {
            arrange(id, new BusinessRepository.Arrangement(input.course(), Integer.parseInt(input.weekday()),
                    Integer.parseInt(input.start()), Integer.parseInt(input.end()), input.location()));
            return new Result(true, "", "SUCCESS");
        } catch (NumberFormatException exception) {
            return new Result(false, "星期和节次须为整数", "REJECTED");
        } catch (IllegalArgumentException exception) {
            return new Result(false, exception.getMessage(), "REJECTED");
        } catch (IOException exception) {
            return new Result(false, "课表未保存：" + exception.getMessage(), "SAVE_FAILED");
        }
    }

    record Input(String course, String weekday, String start, String end, String location) { }
    record Result(boolean successful, String message, String auditResult) { }
}
