package com.example.auratrainer;

import java.util.Locale;

/** Диагностика: реальные интервалы между вызовами атаки и причины пропусков. */
final class AttackStats {
    enum Block {
        NONE, SCREEN_OPEN, NO_TARGET, TARGET_INVALID, ROTATION_WAIT
    }

    private static final int WINDOW = 100;

    private final long[] intervals = new long[WINDOW];
    private final int[] blockCounts = new int[Block.values().length];
    private int size;
    private int next;
    private long lastAttack;
    private boolean hasLast;
    private long total;
    private Block current = Block.NONE;
    private Block lastBlock = Block.NONE;
    private float cps;
    private boolean inconsistent;

    void configure(float newCps, boolean newInconsistent) {
        if (newCps != cps || newInconsistent != inconsistent) {
            reset();
            cps = newCps;
            inconsistent = newInconsistent;
        }
    }

    void attack(long now) {
        if (hasLast) {
            intervals[next] = now - lastAttack;
            next = (next + 1) % WINDOW;
            size = Math.min(WINDOW, size + 1);
        }
        lastAttack = now;
        hasLast = true;
        total++;
        current = Block.NONE;
    }

    /**
     * Считаются эпизоды, а не кадры. Без цели и при открытом меню измерение
     * прерывается; ожидание поворота честно входит в интервал.
     */
    void blocked(Block block) {
        if (block != Block.ROTATION_WAIT) {
            hasLast = false;
        }
        if (block != current) {
            blockCounts[block.ordinal()]++;
            current = block;
            lastBlock = block;
        }
    }

    long totalAttacks() {
        return total;
    }

    int samples() {
        return size;
    }

    double averageCps() {
        long sum = 0L;
        for (int i = 0; i < size; i++) {
            sum += intervals[i];
        }
        return sum == 0L ? 0.0D : size * 1_000_000_000.0D / sum;
    }

    double minMillis() {
        long min = size == 0 ? 0L : Long.MAX_VALUE;
        for (int i = 0; i < size; i++) {
            min = Math.min(min, intervals[i]);
        }
        return min / 1_000_000.0D;
    }

    double maxMillis() {
        long max = 0L;
        for (int i = 0; i < size; i++) {
            max = Math.max(max, intervals[i]);
        }
        return max / 1_000_000.0D;
    }

    String cpsLine() {
        return String.format(Locale.ROOT, "Actual CPS: %.1f (%d intervals)", averageCps(), size);
    }

    String intervalLine() {
        return String.format(Locale.ROOT, "Interval min/max: %.1f / %.1f ms", minMillis(), maxMillis());
    }

    String blockLine() {
        return "Skip: now " + current + ", last " + lastBlock + " x" + blockCounts[lastBlock.ordinal()];
    }

    void reset() {
        size = 0;
        next = 0;
        total = 0L;
        hasLast = false;
        current = Block.NONE;
        lastBlock = Block.NONE;
        for (int i = 0; i < blockCounts.length; i++) {
            blockCounts[i] = 0;
        }
    }
}
