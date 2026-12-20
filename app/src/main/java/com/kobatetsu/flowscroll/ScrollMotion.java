package com.kobatetsu.flowscroll;

/** Plans contiguous movement; all normal segments retain the same touch. */
final class ScrollMotion {
    // Use whole pixel steps. On 60/120 Hz Android samples every 16/8 ms.
    private static final int SEGMENT_MS = 1280;
    private final int sampleMs;
    static final class Step {
        final float x, fromY, toY;
        final long durationMs;
        final boolean newTouch, continues;
        Step(float x, float from, float to, long duration, boolean first, boolean more) {
            this.x = x; fromY = from; toY = to; durationMs = duration;
            newTouch = first; continues = more;
        }
    }
    private final float x, top, density;
    private float y;
    private final float initialDistance;
    private boolean first = true, atTop;

    ScrollMotion(float x, float bottom, float top, float density, float touchSlopPx) {
        this(x, bottom, top, density, touchSlopPx, 60f);
    }

    ScrollMotion(float x, float bottom, float top, float density, float touchSlopPx, float hz) {
        sampleMs = hz >= 30 && hz <= 240 ? (int)(1000f / hz) : 16;
        if (bottom <= top || top < 0 || density <= 0 || touchSlopPx < 0)
            throw new IllegalArgumentException("invalid swipe lane");
        this.x = x; y = Math.round(bottom); this.top = Math.round(top); this.density = density;
        initialDistance = Math.min(y - this.top, (float)Math.ceil(touchSlopPx) + 1f);
    }
    // Level 6 is the previous smooth setting. Whole groups prevent rounding drift.
    private static final int[] PIXELS    = {1,1,1,1,3,1,3,2,3,4};
    private static final int[] INTERVALS = {6,4,3,2,4,1,2,1,1,1};

    Step next(int level) {
        if (atTop) return new Step(x, y, y, 60, false, false);
        float from = y;
        boolean newTouch = first;
        // Integer groups of samples preserve phase across segment boundaries.
        int index = ScrollSpeedProfile.clampLevel(level) - 1;
        int pixels = PIXELS[index];
        int base = Math.max(1, Math.round(16f / sampleMs));
        int samples = base * INTERVALS[index];
        int tick = sampleMs * samples;
        int ticks = Math.max(1, (level >= 8 ? 640 : SEGMENT_MS) / tick);
        float distance = first ? initialDistance : Math.min(y - top, ticks * pixels);
        long duration = first ? 5L * sampleMs : Math.max(1L, Math.round(distance * tick / pixels));
        y = Math.max(top, y - distance);
        first = false;
        atTop = y <= top;
        return new Step(x, from, y, duration, newTouch, true);
    }
}
