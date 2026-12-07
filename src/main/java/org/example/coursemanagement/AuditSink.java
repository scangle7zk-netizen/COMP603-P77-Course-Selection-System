package org.example.coursemanagement;

import java.io.IOException;

/** Writes one operation outcome without storing passwords or business details. */
@FunctionalInterface
interface AuditSink {
    void append(String operation, String role, String actor, String target, String result) throws IOException;
}
