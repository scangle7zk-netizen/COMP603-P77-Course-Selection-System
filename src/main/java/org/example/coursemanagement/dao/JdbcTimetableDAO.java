package org.example.coursemanagement.dao;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.example.coursemanagement.model.Timetable;
import org.example.coursemanagement.model.TimetableEntry;

/**
 * Apache Derby JDBC implementation of {@link TimetableDAO}.
 */
public class JdbcTimetableDAO extends BaseJdbcDAO implements TimetableDAO {
    private static final String ENTRY_SELECT =
            "SELECT e.ENTRY_ID, e.TIMETABLE_ID, e.COURSE_CODE, c.COURSE_NAME, c.TEACHER_NAME, "
                    + "e.WEEKDAY, e.START_PERIOD, e.END_PERIOD, e.LOCATION "
                    + "FROM TIMETABLE_ENTRIES e "
                    + "JOIN COURSES c ON e.COURSE_CODE = c.COURSE_CODE ";

    public JdbcTimetableDAO(DatabaseManager dbManager) {
        super(dbManager);
    }

    @Override
    public List<Timetable> findAllTimetables() {
        String sql = "SELECT TIMETABLE_ID, TITLE FROM TIMETABLES ORDER BY TIMETABLE_ID";
        List<Timetable> list = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Timetable(rs.getString("TIMETABLE_ID"), rs.getString("TITLE")));
            }
            return list;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to fetch timetables.", ex);
        }
    }

    @Override
    public Optional<Timetable> findTimetableById(String timetableId) {
        if (timetableId == null || timetableId.isBlank()) {
            return Optional.empty();
        }
        String sql = "SELECT TIMETABLE_ID, TITLE FROM TIMETABLES WHERE TIMETABLE_ID = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, timetableId.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(new Timetable(rs.getString("TIMETABLE_ID"), rs.getString("TITLE")))
                        : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to find timetable " + timetableId, ex);
        }
    }

    @Override
    public void insertTimetable(Timetable timetable) {
        String sql = "INSERT INTO TIMETABLES (TIMETABLE_ID, TITLE) VALUES (?, ?)";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, timetable.getTimetableId());
            ps.setString(2, timetable.getTitle());
            ps.executeUpdate();
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to insert timetable " + timetable.getTimetableId(), ex);
        }
    }

    @Override
    public List<TimetableEntry> findEntriesByTimetable(String timetableId) {
        String sql = ENTRY_SELECT
                + "WHERE e.TIMETABLE_ID = ? "
                + "ORDER BY e.WEEKDAY, e.START_PERIOD, e.COURSE_CODE";
        List<TimetableEntry> entries = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, timetableId.trim().toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(mapEntry(rs));
                }
            }
            return entries;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load entries for timetable " + timetableId, ex);
        }
    }

    @Override
    public List<TimetableEntry> findEntriesByCourses(Collection<String> courseCodes) {
        if (courseCodes == null || courseCodes.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> normalized = courseCodes.stream()
                .filter(c -> c != null && !c.isBlank())
                .map(c -> c.trim().toUpperCase())
                .distinct()
                .collect(Collectors.toList());
        if (normalized.isEmpty()) {
            return Collections.emptyList();
        }
        String placeholders = normalized.stream().map(c -> "?").collect(Collectors.joining(", "));
        String sql = ENTRY_SELECT
                + "WHERE e.COURSE_CODE IN (" + placeholders + ") "
                + "ORDER BY e.WEEKDAY, e.START_PERIOD, e.COURSE_CODE";
        List<TimetableEntry> entries = new ArrayList<>();
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            for (int i = 0; i < normalized.size(); i++) {
                ps.setString(i + 1, normalized.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    entries.add(mapEntry(rs));
                }
            }
            return entries;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to load timetable entries for selected courses.", ex);
        }
    }

    @Override
    public Optional<TimetableEntry> findEntryById(int entryId) {
        String sql = ENTRY_SELECT + "WHERE e.ENTRY_ID = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setInt(1, entryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapEntry(rs)) : Optional.empty();
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to find timetable entry " + entryId, ex);
        }
    }

    @Override
    public int insertEntry(TimetableEntry entry) {
        String sql = "INSERT INTO TIMETABLE_ENTRIES (TIMETABLE_ID, COURSE_CODE, WEEKDAY, START_PERIOD, END_PERIOD, LOCATION) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, entry.getTimetableId());
            ps.setString(2, entry.getCourseCode());
            ps.setInt(3, entry.getWeekday());
            ps.setInt(4, entry.getStartPeriod());
            ps.setInt(5, entry.getEndPeriod());
            ps.setString(6, entry.getLocation());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to insert timetable entry for " + entry.getCourseCode(), ex);
        }
    }

    @Override
    public void updateEntry(TimetableEntry entry) {
        String sql = "UPDATE TIMETABLE_ENTRIES "
                + "SET COURSE_CODE = ?, WEEKDAY = ?, START_PERIOD = ?, END_PERIOD = ?, LOCATION = ? "
                + "WHERE ENTRY_ID = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setString(1, entry.getCourseCode());
            ps.setInt(2, entry.getWeekday());
            ps.setInt(3, entry.getStartPeriod());
            ps.setInt(4, entry.getEndPeriod());
            ps.setString(5, entry.getLocation());
            ps.setInt(6, entry.getEntryId());
            int updated = ps.executeUpdate();
            if (updated == 0) {
                throw new DataAccessException("Timetable entry not found for update: " + entry.getEntryId());
            }
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to update timetable entry " + entry.getEntryId(), ex);
        }
    }

    @Override
    public boolean deleteEntry(int entryId) {
        String sql = "DELETE FROM TIMETABLE_ENTRIES WHERE ENTRY_ID = ?";
        try (PreparedStatement ps = connection().prepareStatement(sql)) {
            ps.setInt(1, entryId);
            return ps.executeUpdate() > 0;
        } catch (SQLException ex) {
            throw new DataAccessException("Failed to delete timetable entry " + entryId, ex);
        }
    }

    private TimetableEntry mapEntry(ResultSet rs) throws SQLException {
        return new TimetableEntry(
                rs.getInt("ENTRY_ID"),
                rs.getString("TIMETABLE_ID"),
                rs.getString("COURSE_CODE"),
                rs.getString("COURSE_NAME"),
                rs.getString("TEACHER_NAME"),
                rs.getInt("WEEKDAY"),
                rs.getInt("START_PERIOD"),
                rs.getInt("END_PERIOD"),
                rs.getString("LOCATION")
        );
    }
}
