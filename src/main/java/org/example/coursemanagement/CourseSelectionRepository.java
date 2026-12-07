package org.example.coursemanagement;

import java.io.IOException;
import java.util.List;

/** Shared catalogue and ordered selections. Append publishes only after a successful save. */
public interface CourseSelectionRepository {
    List<String> courses();

    List<CourseSelectionService.Selection> selections();

    void append(CourseSelectionService.Selection selection) throws IOException;
}
