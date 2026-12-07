package org.example.coursemanagement.service;

/**
 * Observer interface implemented by GUI views to refresh when underlying data changes.
 */
@FunctionalInterface
public interface DataChangeListener {
    void onDataChanged(DataChangeType changeType);
}
