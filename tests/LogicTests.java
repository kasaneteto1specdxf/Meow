package com.example.auratrainer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.locks.LockSupport;

/** Тесты логики без Minecraft и без зависимостей. Запуск: sh tests/run-tests.sh [realtime] */
public final class LogicTests {
    private static final long MS = 1_000_000L;
    private static final int[] CPS_VALUES = {1, 5, 10, 13, 15, 20};
    private static int checks;
    private static int failures;

    public static void main(String[] args) {
        intervals();
        simulatedFrames();
        pauseAndChange();
        rotationGate();
        targetSwitcher();
        finalSwingQueue();
        friends();
        combined();
        System.out.println("Checks: " + checks + ", failures: " + failures);
        if (args.length > 0 && args[0].equals("realtime")) {
            realtime();
        }
        if (failures > 0) {
            System.exit(1);
        }
    }

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    private static void intervals() {
        CpsScheduler scheduler = new CpsScheduler(new Random(1));
        check(CpsScheduler.baseIntervalNanos(10) == 100 * MS, "10 CPS = 100 ms");
        check(CpsScheduler.baseIntervalNanos(20) == 50 * MS, "20 CPS = 50 ms");
        check(CpsScheduler.baseIntervalNanos(1) == 1000 * MS, "1 CPS = 1000 ms");
        check(Math.abs(CpsScheduler.baseIntervalNanos(13) - 76_923_077L) <= 1, "13 CPS = 76.9 ms");
        check(Math.abs(CpsScheduler.baseIntervalNanos(15) - 66_666_667L) <= 1, "15 CPS = 66.7 ms");
        for (int cps : CPS_VALUES) {
            long base = CpsScheduler.baseIntervalNanos(cps);
            long min = Long.MAX_VALUE;
            long max = 0;
            double sum = 0;
            int n = 100_000;
            for (int i = 0; i < n; i++) {
                long v = scheduler.nextIntervalNanos(cps, true);
                min = Math.min(min, v);
                max = Math.max(max, v);
                sum += v;
                check(scheduler.nextIntervalNanos(cps, false) == base, "stable has no randomness");
            }
            check(min >= base / 2 && min < base * 0.51, "inconsistent min " + cps);
            check(max <= base * 3 / 2 + 1 && max > base * 1.49, "inconsistent max " + cps);
            check(Math.abs(sum / n / base - 1.0) < 0.01, "inconsistent mean " + cps);
        }
    }

    /** Кадры идут с заданным FPS и небольшим разбросом; часы виртуальные. */
    private static void simulatedFrames() {
        System.out.println("Simulated frames, average CPS over 600 s:");
        for (int fps : new int[]{40, 60, 120, 240}) {
            for (int mode = 0; mode < 2; mode++) {
                StringBuilder line = new StringBuilder(String.format(Locale.ROOT, "  %3d FPS %-12s", fps,
                        mode == 0 ? "stable" : "inconsistent"));
                for (int cps : CPS_VALUES) {
                    CpsScheduler scheduler = new CpsScheduler(new Random(cps * 31L + fps));
                    Random jitter = new Random(7);
                    long frame = 1_000_000_000L / fps;
                    long now = 0;
                    long last = -1;
                    long maxError = 0;
                    int count = 0;
                    while (now < 600_000L * MS) {
                        if (scheduler.poll(now, cps, mode == 1)) {
                            if (last >= 0 && mode == 0) {
                                maxError = Math.max(maxError,
                                        Math.abs(now - last - CpsScheduler.baseIntervalNanos(cps)));
                            }
                            last = now;
                            count++;
                        }
                        now += (long) (frame * (0.9 + 0.2 * jitter.nextDouble()));
                    }
                    double actual = count / 600.0;
                    line.append(String.format(Locale.ROOT, " %d->%.2f", cps, actual));
                    check(Math.abs(actual - cps) / cps < 0.02, "average " + cps + " @" + fps + " mode " + mode);
                    check(maxError <= frame * 11 / 10 + 1, "stable jitter within one frame " + cps + " @" + fps);
                }
                System.out.println(line);
            }
        }
    }

    private static void pauseAndChange() {
        CpsScheduler s = new CpsScheduler(new Random(2));
        check(s.poll(0, 13, false), "first hit is immediate");
        check(!s.poll(10 * MS, 13, false), "no double hit");
        check(s.poll(5000 * MS, 13, false), "hit right after a pause");
        check(!s.poll(5001 * MS, 13, false), "no burst after a pause");
        CpsScheduler slow = new CpsScheduler(new Random(3));
        slow.poll(0, 1, false);
        check(slow.poll(10 * MS, 20, false), "new CPS applies at once");
        check(slow.poll(20 * MS, 20, true), "new mode applies at once");
    }

    private static void rotationGate() {
        RotationGate g = new RotationGate();
        g.onTargetChanged(10);
        g.update(10, 0, 0, 3, 0);
        check(!g.isReady(10) && !g.isReady(11) && g.isReady(12), "exactly 2 ticks after target change");

        // Ведение движущейся цели (10° за тик) и микродрожание не перезапускают задержку.
        for (long t = 12; t < 500; t++) {
            long k = t - 12; // с направления 0°, дальше по 10° каждые два тика + дрожание
            double a = Math.toRadians(k / 2 * 10 + (k % 2) * 0.001);
            g.update(t, 3 * Math.sin(a), 0, 3 * Math.cos(a), 1);
            check(g.isReady(t), "tracking never re-arms, tick " + t);
        }

        g.reset();
        g.update(1, 0, 0, 3, 0);
        g.update(2, 3, 0, 0, 0);
        check(!g.isReady(2) && !g.isReady(3) && g.isReady(4), "90 degree jump re-arms for 2 ticks");

        // Камера доворачивается 9 тиков: ждём доворот + 2 тика.
        g.reset();
        g.onTargetChanged(100);
        for (long t = 100; t <= 108; t++) {
            g.update(t, 0, 0, 3, 180 - (t - 99) * 20);
        }
        check(!g.isReady(108) && g.isReady(110), "waits until the turn ends");

        g.reset();
        g.onTargetChanged(0);
        long t = 0;
        while (!g.isReady(t) && t < 1000) {
            g.update(t, 0, 0, 3, 170);
            t++;
        }
        check(t <= RotationGate.MAX_TURN_TICKS + RotationGate.SETTLE_TICKS, "never blocks forever");

        g.reset();
        Random r = new Random(4);
        for (long i = 1; i < 200; i++) {
            g.update(i, r.nextDouble() * 0.4 - 0.2, -0.1, r.nextDouble() * 0.4 - 0.2, 5);
            check(g.isReady(i), "point blank does not re-arm");
        }
    }

    private static void targetSwitcher() {
        TargetSwitcher<String> s = new TargetSwitcher<String>();
        check(!s.update(0, false, 0, null, 0) && s.get() == null, "no targets");
        check(s.update(MS, false, 0, "a", 3) && "a".equals(s.get()), "first target immediately");
        check(!s.update(100 * MS, true, 3, "b", 1), "no switch before 200 ms");
        check(!s.update(300 * MS, true, 3, "b", 2.8), "no switch for a tiny distance difference");
        check(s.update(300 * MS, true, 3, "b", 1), "switch after 200 ms");
        check(s.update(310 * MS, false, 0, "c", 2), "dead or friend target is replaced at once");
        check(!s.update(320 * MS, false, 0, null, 0) && s.get() == null, "target removed");

        s.reset();
        s.update(0, false, 0, "a", 4);
        s.update(50 * MS, false, 0, null, 0);
        check(!s.update(100 * MS, false, 0, "a", 4) && "a".equals(s.get()), "same target back is not a switch");

        s.reset();
        int switches = 0;
        for (int i = 0; i < 100; i++) {
            double wobble = i % 2 == 0 ? 0.1 : -0.1;
            String current = s.get();
            String best = wobble > 0 ? "a" : "b";
            if (s.update(i * 50 * MS, current != null, 3, best, 3 - Math.abs(wobble))) {
                switches++;
            }
        }
        check(switches == 1, "no flapping between equal players, switches=" + switches);
    }


    private static void finalSwingQueue() {
        FinalSwingQueue queue = new FinalSwingQueue();
        queue.schedule(1_000L);
        check(queue.size() == 1, "one final swing queued");
        check(queue.pollDue(1_000L + 79_999_999L) == 0, "final swing waits full 80 ms");
        check(queue.pollDue(1_000L + 80_000_000L) == 1, "final swing fires at 80 ms");
        check(queue.pollDue(1_000L + 180_000_000L) == 0, "final swing fires only once");

        queue.schedule(0L);
        queue.schedule(10L);
        check(queue.pollDue(80_000_000L) == 1, "first queued final swing fires independently");
        check(queue.pollDue(80_000_010L) == 1, "second queued final swing fires independently");
        queue.clear();
        check(queue.size() == 0, "reset clears pending final swings");
    }

    private static void friends() {
        List<String> list = new ArrayList<String>(Arrays.asList(
                FriendNames.normalize("Steve"), FriendNames.normalize("[VIP] Alex_1"),
                FriendNames.normalize("Armor Stand")));
        String[] yes = {"Steve", "STEVE", "  steve ", "\u00A7aSte\u00A7lve\u00A7r", "\u00A7zSteve\u00A7",
                "Ste\u200Bve", "[MVP] Steve [20]", "\u00A7cRED\u00A7r Steve", "alex_1", "[VIP]\u00A0Alex_1",
                "armor  stand"};
        String[] no = {"Steve2", "Stev", "Herobrine", "[Steve] Herobrine", "VIP", "Alex", "", null,
                "\u00A7a"};
        for (String name : yes) {
            check(FriendNames.matches(list, name), "friend: " + name);
        }
        for (String name : no) {
            check(!FriendNames.matches(list, name), "not a friend: " + name);
        }
        check(!FriendNames.matches(new ArrayList<String>(), "Steve"), "empty list");
    }

    /** Все три таймера вместе: 120 FPS, 20 TPS, два движущихся противника. */
    private static void combined() {
        for (int mode = 0; mode < 2; mode++) {
            for (int cps : CPS_VALUES) {
                TargetSwitcher<String> switcher = new TargetSwitcher<String>();
                RotationGate gate = new RotationGate();
                CpsScheduler scheduler = new CpsScheduler(new Random(cps));
                long tick = 0;
                long nextTick = 0;
                int attacks = 0;
                int switches = 0;
                for (long now = 0; now < 120_000L * MS; now += 8_333_333L) {
                    while (now >= nextTick) {
                        nextTick += 50 * MS;
                        tick++;
                        double a = 3.0 + Math.sin(tick / 7.0);
                        double b = 3.0 - Math.sin(tick / 7.0);
                        String best = a < b ? "a" : "b";
                        double currentDistance = "a".equals(switcher.get()) ? a : b;
                        if (switcher.update(now, switcher.get() != null, currentDistance, best, Math.min(a, b))) {
                            gate.onTargetChanged(tick);
                            switches++;
                        }
                        double angle = Math.toRadians(20 * Math.sin(tick / 5.0));
                        gate.update(tick, 3 * Math.sin(angle), 0, 3 * Math.cos(angle), 0);
                    }
                    if (gate.isReady(tick) && scheduler.poll(now, cps, mode == 1)) {
                        attacks++;
                    }
                }
                // Каждая смена цели по требованию стоит 2 тика (0.1 с) без ударов.
                double expected = cps * (120.0 - switches * 0.1) / 120.0;
                double actual = attacks / 120.0;
                check(actual > expected * 0.97 && actual < cps * 1.02,
                        "combined " + cps + " mode " + mode + " = " + actual + ", switches " + switches);
            }
        }
    }

    /** Настоящие часы System.nanoTime, цикл кадров около 120 FPS, 6 с на случай. */
    private static void realtime() {
        System.out.println("Real clock, ~120 FPS, 6 s per case:");
        long frame = 8_333_333L;
        for (int mode = 0; mode < 2; mode++) {
            for (int cps : new int[]{5, 10, 13, 15, 20}) {
                CpsScheduler scheduler = new CpsScheduler(new Random());
                AttackStats stats = new AttackStats();
                stats.configure(cps, mode == 1);
                long start = System.nanoTime();
                long nextFrame = start;
                long now;
                while ((now = System.nanoTime()) - start < 6000 * MS) {
                    if (scheduler.poll(now, cps, mode == 1)) {
                        stats.attack(now);
                    }
                    nextFrame += frame;
                    while (System.nanoTime() < nextFrame) {
                        LockSupport.parkNanos(nextFrame - System.nanoTime());
                    }
                }
                System.out.printf(Locale.ROOT, "  %-12s set %2d | actual %5.2f | min %6.1f | max %6.1f | n=%d%n",
                        mode == 0 ? "stable" : "inconsistent", cps, stats.averageCps(),
                        stats.minMillis(), stats.maxMillis(), stats.samples());
            }
        }
    }
}
