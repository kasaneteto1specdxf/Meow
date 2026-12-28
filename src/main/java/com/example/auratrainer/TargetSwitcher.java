package com.example.auratrainer;

/** Выбор и смена цели. Свой таймер (200 мс), на частоту ударов не влияет. */
final class TargetSwitcher<T> {
    static final long MIN_SWITCH_NANOS = 200_000_000L;
    /** Новая цель должна быть ближе текущей хотя бы на столько блоков. */
    static final double SWITCH_MARGIN = 0.5D;

    private T current;
    private T previous;
    private long lastSwitch;

    T get() {
        return current;
    }

    /**
     * @param currentValid текущая цель жива, в мире, в радиусе и не друг
     * @param candidate    ближайшая подходящая цель или null
     * @return true, если цель стала другим игроком (возвращение той же цели не в счёт)
     */
    boolean update(long now, boolean currentValid, double currentDistance, T candidate, double candidateDistance) {
        if (current != null && currentValid) {
            if (candidate == null || candidate == current
                    || candidateDistance + SWITCH_MARGIN > currentDistance
                    || now - lastSwitch < MIN_SWITCH_NANOS) {
                return false;
            }
        }
        // Пропавшую, мёртвую или добавленную в друзья цель меняем сразу.
        boolean changed = candidate != null && candidate != previous;
        current = candidate;
        if (changed) {
            lastSwitch = now;
            previous = candidate;
        }
        return changed;
    }

    void reset() {
        current = null;
        previous = null;
    }
}
