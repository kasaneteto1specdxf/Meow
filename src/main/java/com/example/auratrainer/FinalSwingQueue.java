package com.example.auratrainer;

import java.util.ArrayDeque;
import java.util.Queue;

/** Клиент-потоковая очередь завершающих взмахов с фиксированной задержкой. */
final class FinalSwingQueue {
    static final long DELAY_NANOS = 80_000_000L;
    private final Queue<Long> deadlines = new ArrayDeque<Long>();

    void schedule(long nowNanos) {
        deadlines.add(nowNanos + DELAY_NANOS);
    }

    /** Возвращает число действий, срок которых наступил; каждое удаляется ровно один раз. */
    int pollDue(long nowNanos) {
        int due = 0;
        while (!deadlines.isEmpty() && nowNanos - deadlines.peek() >= 0L) {
            deadlines.remove();
            due++;
        }
        return due;
    }

    void clear() {
        deadlines.clear();
    }

    int size() {
        return deadlines.size();
    }
}
