package com.android.launcher3.model;

/**
 * IDs are reserved on the UI thread before the model thread inserts the rows.
 * A late insert or a read of the stored maximum must not undo a pending reservation.
 */
final class ItemIdSequence {
    private int maxId = -1;

    synchronized boolean isInitialized() {
        return maxId >= 0;
    }

    synchronized void include(int id) {
        maxId = Math.max(maxId, id);
    }

    /** Atomically reserve consecutive IDs and return the first. No disk I/O under this lock. */
    synchronized int reserve(int count) {
        if (maxId < 0) throw new IllegalStateException("Item IDs not initialized");
        if (count < 1) throw new IllegalArgumentException("Empty ID reservation");
        int first = maxId + 1;
        maxId = Math.addExact(maxId, count);
        return first;
    }
}
