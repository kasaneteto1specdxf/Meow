package com.example.auratrainer;

/**
 * Стабилизация поворота: после смены цели или резкого изменения направления
 * ждём, пока камера довернётся, и ещё два тика. Обычное ведение движущейся цели
 * задержку не перезапускает. Время здесь только в игровых тиках.
 */
final class RotationGate {
    static final int SETTLE_TICKS = 2;
    /** Скачок направления на цель за один тик, который считается новым поворотом. */
    static final double REAL_TURN_DEGREES = 30.0D;
    /** Камера «довернулась»; с запасом на Miss Chance (до 10° по yaw и 6° по pitch). */
    static final double ON_TARGET_DEGREES = 15.0D;
    /** Предохранитель: дольше этого доворот атаки не держит. */
    static final int MAX_TURN_TICKS = 20;

    private boolean turning;
    private boolean hasDirection;
    private long turnStartTick;
    private long readyTick;
    private double x;
    private double y;
    private double z;

    void onTargetChanged(long tick) {
        hasDirection = false;
        startTurn(tick);
    }

    private void startTurn(long tick) {
        turning = true;
        turnStartTick = tick;
        readyTick = tick + SETTLE_TICKS;
    }

    /**
     * Вызывается раз в тик после поворота камеры.
     *
     * @param dx,dy,dz вектор от глаз игрока до глаз цели
     * @param aimError сколько градусов камере ещё не хватает до цели
     */
    void update(long tick, double dx, double dy, double dz, double aimError) {
        // Вплотную (цель «внутри» игрока) направление скачет само по себе.
        if (Math.sqrt(dx * dx + dz * dz) < 0.5D) {
            hasDirection = false;
        } else {
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double nx = dx / length;
            double ny = dy / length;
            double nz = dz / length;
            if (hasDirection) {
                double dot = Math.max(-1.0D, Math.min(1.0D, nx * x + ny * y + nz * z));
                if (Math.toDegrees(Math.acos(dot)) > REAL_TURN_DEGREES) {
                    startTurn(tick);
                }
            }
            x = nx;
            y = ny;
            z = nz;
            hasDirection = true;
        }
        if (turning) {
            if (tick - turnStartTick >= MAX_TURN_TICKS) {
                turning = false;
            } else {
                readyTick = tick + SETTLE_TICKS;
                turning = aimError > ON_TARGET_DEGREES;
            }
        }
    }

    boolean isReady(long tick) {
        return tick >= readyTick;
    }

    void reset() {
        turning = false;
        hasDirection = false;
        readyTick = 0L;
    }
}
