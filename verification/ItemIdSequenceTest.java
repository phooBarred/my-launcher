package com.android.launcher3.model;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicIntegerArray;

/** Run with javac/java. Exercises the exact ID sequence used by DatabaseHelper. */
public final class ItemIdSequenceTest {
    private static void require(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        ItemIdSequence ids = new ItemIdSequence();
        require(!ids.isInitialized());
        try {
            ids.reserve(1);
            throw new AssertionError("Uninitialized allocator accepted a reservation");
        } catch (IllegalStateException expected) {
            // Opening a database must establish the initial maximum first.
        }
        ids.include(40);
        int start = ids.reserve(19);
        require(start == 41);
        // Inserts for earlier members can complete after later IDs have been assigned.
        ids.include(start + 2);
        ids.include(start);
        require(ids.reserve(1) == 60);
        ids.include(200);
        require(ids.reserve(3) == 201);
        require(ids.reserve(1) == 204);

        int workers = 4;
        int iterations = 5000;
        int count = workers * iterations / 2 * (1 + 19);
        AtomicIntegerArray used = new AtomicIntegerArray(count);
        CountDownLatch go = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(workers + 1);
        List<Future<?>> jobs = new ArrayList<>();
        try {
            for (int w = 0; w < workers; w++) {
                jobs.add(pool.submit(() -> {
                    go.await();
                    for (int i = 0; i < iterations; i++) {
                        int size = (i & 1) == 0 ? 19 : 1;
                        int first = ids.reserve(size);
                        for (int member = size - 1; member >= 0; member--) {
                            int id = first + member;
                            require(used.compareAndSet(id - 205, 0, 1));
                            ids.include(id);
                        }
                    }
                    return null;
                }));
            }
            jobs.add(pool.submit(() -> {
                go.await();
                for (int i = 0; i < count; i++) ids.include(40 + i % 164);
                return null;
            }));
            go.countDown();
            for (Future<?> job : jobs) job.get();
        } finally {
            pool.shutdownNow();
        }
        require(ids.reserve(1) == 205 + count);
        for (int i = 0; i < count; i++) require(used.get(i) == 1);
        System.out.println(count + " distinct item IDs with overlapping reservations and inserts.");
    }
}
