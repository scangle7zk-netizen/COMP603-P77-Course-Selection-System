package org.example.coursemanagement.service;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Subject in the Observer pattern. Decouples business services from Swing views.
 */
public class DataChangePublisher {
    private final List<DataChangeListener> listeners = new CopyOnWriteArrayList<>();

    public void addListener(DataChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void removeListener(DataChangeListener listener) {
        listeners.remove(listener);
    }

    public void notifyListeners(DataChangeType changeType) {
        for (DataChangeListener listener : listeners) {
            listener.onDataChanged(changeType);
        }
    }
}
