package com.example.auratrainer;

import java.util.Random;

/**
 * Таймер CPS и ничего больше: отвечает на вопрос «пора ли бить».
 * Всё время в наносекундах (System.nanoTime). Не знает о тиках, целях и повороте.
 */
final class CpsScheduler {
    private final Random random;
    private boolean scheduled;
    private long deadline;
    private float lastCps;
    private boolean lastInconsistent;

    CpsScheduler(Random random) {
        this.random = random;
    }

    /** Базовый интервал: 13 CPS -> 76 923 077 нс (≈76.9 мс). */
    static long baseIntervalNanos(float cps) {
        double clamped = Math.max(1.0D, Math.min(20.0D, cps));
        return Math.round(1_000_000_000.0D / clamped);
    }

    /** (1000 / CPS) * random(0.5, 1.5), результат в наносекундах. */
    long nextIntervalNanos(float cps, boolean inconsistent) {
        long base = baseIntervalNanos(cps);
        return inconsistent ? Math.round(base * (0.5D + random.nextDouble())) : base;
    }

    /**
     * true — бить сейчас (и сразу назначается следующий дедлайн).
     * Следующий дедлайн отсчитывается от предыдущего, а не от момента опроса,
     * поэтому задержка кадра не накапливается и не снижает средний CPS.
     * После настоящей паузы (нет цели, ожидание поворота) фаза начинается заново,
     * чтобы пропущенные удары не выдавались пачкой.
     */
    boolean poll(long now, float cps, boolean inconsistent) {
        if (cps != lastCps || inconsistent != lastInconsistent) {
            scheduled = false;
            lastCps = cps;
            lastInconsistent = inconsistent;
        }
        if (scheduled && now - deadline < 0L) {
            return false;
        }
        boolean keepPhase = scheduled && now - deadline <= baseIntervalNanos(cps) / 2L;
        deadline = (keepPhase ? deadline : now) + nextIntervalNanos(cps, inconsistent);
        scheduled = true;
        return true;
    }

    void reset() {
        scheduled = false;
    }
}
