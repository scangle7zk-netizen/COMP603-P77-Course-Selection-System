package org.example.coursemanagement.service;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.example.coursemanagement.dao.AuditLogDAO;
import org.example.coursemanagement.dao.CourseDAO;
import org.example.coursemanagement.dao.SelectionDAO;
import org.example.coursemanagement.dao.TimetableDAO;
import org.example.coursemanagement.model.AbstractUser;
import org.example.coursemanagement.model.AuditEntry;
import org.example.coursemanagement.model.CourseSelection;
import org.example.coursemanagement.model.Timetable;
import org.example.coursemanagement.model.TimetableEntry;

/**
 * Business service for timetable management and room/course scheduling conflict detection.
 */
public class TimetableService {
    private final TimetableDAO timetableDAO;
    private final CourseDAO courseDAO;
    private final SelectionDAO selectionDAO;
    private final AuditLogDAO auditLogDAO;
    private final DataChangePublisher publisher;

    public TimetableService(TimetableDAO timetableDAO, CourseDAO courseDAO, SelectionDAO selectionDAO,
                            AuditLogDAO auditLogDAO, DataChangePublisher publisher) {
        this.timetableDAO = timetableDAO;
        this.courseDAO = courseDAO;
        this.selectionDAO = selectionDAO;
        this.auditLogDAO = auditLogDAO;
        this.publisher = publisher;
    }

    public List<Timetable> listTimetables() {
        return timetableDAO.findAllTimetables();
    }

    public List<TimetableEntry> getEntries(String timetableId) {
        if (timetableId == null || timetableId.isBlank()) {
            return List.of();
        }
        return timetableDAO.findEntriesByTimetable(timetableId);
    }

    public List<TimetableEntry> getPersonalSchedule(String studentId) {
        List<String> enrolledCodes = selectionDAO.findByStudentId(studentId).stream()
                .map(CourseSelection::getCourseCode)
                .collect(Collectors.toList());
        return timetableDAO.findEntriesByCourses(enrolledCodes);
    }

    public ServiceResult<Timetable> createTimetable(AbstractUser actor, String timetableId, String title) {
        if (actor == null || !actor.canArrangeTimetable()) {
            logDenied(actor, "CREATE_TIMETABLE", timetableId, "Only teachers can create timetables.");
            return ServiceResult.fail("Access denied: only teachers can create timetables.");
        }
        String cleanId = timetableId == null ? "" : timetableId.trim().toUpperCase();
        if (cleanId.isEmpty() || !cleanId.matches("[A-Z0-9_-]{3,40}")) {
            return ServiceResult.fail("Timetable ID must be 3-40 alphanumeric/hyphen characters (e.g., TT-2026-S3).");
        }
        if (title == null || title.isBlank()) {
            return ServiceResult.fail("Timetable title cannot be empty.");
        }
        if (timetableDAO.findTimetableById(cleanId).isPresent()) {
            return ServiceResult.fail("Timetable '" + cleanId + "' already exists.");
        }
        Timetable created = new Timetable(cleanId, title.trim());
        timetableDAO.insertTimetable(created);
        auditLogDAO.insert(new AuditEntry("CREATE_TIMETABLE", actor.getRole().name(), actor.getId(),
                cleanId, "SUCCESS", "Created timetable: " + created.getTitle()));
        publisher.notifyListeners(DataChangeType.TIMETABLE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Timetable '" + cleanId + "' created.", created);
    }

    public ServiceResult<TimetableEntry> addArrangement(AbstractUser actor, String timetableId, String courseCode,
                                                        int weekday, int startPeriod, int endPeriod, String location) {
        if (actor == null || !actor.canArrangeTimetable()) {
            logDenied(actor, "ARRANGE_TIMETABLE", timetableId, "Only teachers can arrange timetables.");
            return ServiceResult.fail("Access denied: only teachers can arrange timetables.");
        }
        String validation = validateSlotInput(timetableId, courseCode, weekday, startPeriod, endPeriod, location);
        if (validation != null) {
            return ServiceResult.fail(validation);
        }

        TimetableEntry candidate = new TimetableEntry(timetableId, courseCode, weekday, startPeriod, endPeriod, location);
        String conflict = findConflict(timetableId, candidate, -1);
        if (conflict != null) {
            auditLogDAO.insert(new AuditEntry("ARRANGE_TIMETABLE", actor.getRole().name(), actor.getId(),
                    timetableId, "REJECTED", conflict));
            publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
            return ServiceResult.fail(conflict);
        }

        int newId = timetableDAO.insertEntry(candidate);
        TimetableEntry saved = timetableDAO.findEntryById(newId).orElse(candidate);
        auditLogDAO.insert(new AuditEntry("ARRANGE_TIMETABLE", actor.getRole().name(), actor.getId(),
                timetableId, "SUCCESS", "Scheduled " + saved.getCourseCode() + " on " + saved.getWeekdayName()
                + " " + saved.getPeriodRange() + " at " + saved.getLocation()));
        publisher.notifyListeners(DataChangeType.TIMETABLE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Schedule entry added successfully.", saved);
    }

    public ServiceResult<TimetableEntry> updateArrangement(AbstractUser actor, int entryId, String courseCode,
                                                           int weekday, int startPeriod, int endPeriod, String location) {
        if (actor == null || !actor.canArrangeTimetable()) {
            logDenied(actor, "UPDATE_ARRANGEMENT", String.valueOf(entryId), "Only teachers can modify timetables.");
            return ServiceResult.fail("Access denied: only teachers can modify timetables.");
        }
        Optional<TimetableEntry> existingOpt = timetableDAO.findEntryById(entryId);
        if (existingOpt.isEmpty()) {
            return ServiceResult.fail("Timetable entry #" + entryId + " does not exist.");
        }
        String timetableId = existingOpt.get().getTimetableId();
        String validation = validateSlotInput(timetableId, courseCode, weekday, startPeriod, endPeriod, location);
        if (validation != null) {
            return ServiceResult.fail(validation);
        }

        TimetableEntry candidate = new TimetableEntry(entryId, timetableId, courseCode, courseCode, "",
                weekday, startPeriod, endPeriod, location);
        String conflict = findConflict(timetableId, candidate, entryId);
        if (conflict != null) {
            return ServiceResult.fail(conflict);
        }

        timetableDAO.updateEntry(candidate);
        TimetableEntry updated = timetableDAO.findEntryById(entryId).orElse(candidate);
        auditLogDAO.insert(new AuditEntry("UPDATE_ARRANGEMENT", actor.getRole().name(), actor.getId(),
                timetableId, "SUCCESS", "Updated entry #" + entryId + " (" + updated.getCourseCode() + ")."));
        publisher.notifyListeners(DataChangeType.TIMETABLE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Schedule entry updated successfully.", updated);
    }

    public ServiceResult<Void> deleteArrangement(AbstractUser actor, int entryId) {
        if (actor == null || !actor.canArrangeTimetable()) {
            logDenied(actor, "DELETE_ARRANGEMENT", String.valueOf(entryId), "Only teachers can delete timetable entries.");
            return ServiceResult.fail("Access denied: only teachers can delete timetable entries.");
        }
        Optional<TimetableEntry> existingOpt = timetableDAO.findEntryById(entryId);
        if (existingOpt.isEmpty()) {
            return ServiceResult.fail("Timetable entry #" + entryId + " not found.");
        }
        TimetableEntry existing = existingOpt.get();
        timetableDAO.deleteEntry(entryId);
        auditLogDAO.insert(new AuditEntry("DELETE_ARRANGEMENT", actor.getRole().name(), actor.getId(),
                existing.getTimetableId(), "SUCCESS", "Removed " + existing.getCourseCode()
                + " (" + existing.getWeekdayName() + " " + existing.getPeriodRange() + ")."));
        publisher.notifyListeners(DataChangeType.TIMETABLE_CHANGED);
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
        return ServiceResult.ok("Schedule entry deleted.");
    }

    private String validateSlotInput(String timetableId, String courseCode, int weekday,
                                     int startPeriod, int endPeriod, String location) {
        if (timetableId == null || timetableId.isBlank()
                || timetableDAO.findTimetableById(timetableId).isEmpty()) {
            return "Selected timetable does not exist.";
        }
        if (courseCode == null || courseCode.isBlank() || courseDAO.findByCode(courseCode).isEmpty()) {
            return "Selected course does not exist in the catalogue.";
        }
        if (weekday < 1 || weekday > 7) {
            return "Weekday must be between 1 (Monday) and 7 (Sunday).";
        }
        if (startPeriod < 1 || startPeriod > 12 || endPeriod < 1 || endPeriod > 12) {
            return "Periods must be between 1 and 12.";
        }
        if (endPeriod < startPeriod) {
            return "End period cannot be earlier than start period.";
        }
        if (location == null || location.isBlank()) {
            return "Location/Room cannot be empty.";
        }
        return null;
    }

    private String findConflict(String timetableId, TimetableEntry candidate, int excludeEntryId) {
        List<TimetableEntry> existing = timetableDAO.findEntriesByTimetable(timetableId);
        Set<String> candidateStudents = Set.copyOf(selectionDAO.findStudentIdsByCourse(candidate.getCourseCode()));
        for (TimetableEntry entry : existing) {
            if (entry.getEntryId() == excludeEntryId) {
                continue;
            }
            if (!entry.overlapsTime(candidate)) {
                continue;
            }
            if (entry.getLocation().equalsIgnoreCase(candidate.getLocation())) {
                return "Room conflict: " + entry.getLocation() + " is already booked by "
                        + entry.getCourseCode() + " on " + entry.getWeekdayName() + " " + entry.getPeriodRange() + ".";
            }
            if (entry.getCourseCode().equalsIgnoreCase(candidate.getCourseCode())) {
                return "Course conflict: " + entry.getCourseCode() + " is already scheduled on "
                        + entry.getWeekdayName() + " " + entry.getPeriodRange() + ".";
            }
            if (!candidateStudents.isEmpty() && selectionDAO.findStudentIdsByCourse(entry.getCourseCode())
                    .stream().anyMatch(candidateStudents::contains)) {
                return "Student timetable conflict: students enrolled in both " + candidate.getCourseCode()
                        + " and " + entry.getCourseCode() + " already have a class on "
                        + entry.getWeekdayName() + " " + entry.getPeriodRange() + ".";
            }
        }
        return null;
    }

    private void logDenied(AbstractUser actor, String op, String target, String details) {
        String role = actor == null ? "UNAUTHENTICATED" : actor.getRole().name();
        String id = actor == null ? "NONE" : actor.getId();
        auditLogDAO.insert(new AuditEntry(op, role, id, target == null ? "UNSPECIFIED" : target, "DENIED", details));
        publisher.notifyListeners(DataChangeType.AUDIT_CHANGED);
    }
}
