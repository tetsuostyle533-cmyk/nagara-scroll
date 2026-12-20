package com.kobatetsu.flowscroll;

public final class ScrollSpeedProfileTest {
    public static void main(String[] args) {
        int previous = 0;
        for (int level = 1; level <= 10; level++) {
            int rate = ScrollSpeedProfile.speedDpPerSecond(level);
            if (rate <= previous) throw new AssertionError("speed order");
            previous = rate;
            for (float density : new float[]{1f, 2.75f, 3.5f}) {
                ScrollMotion motion = new ScrollMotion(100, 1000, 100, density, 16 * density);
                ScrollMotion.Step first = motion.next(level);
                if (!first.newTouch || !first.continues || first.fromY - first.toY <= 16 * density)
                    throw new AssertionError("drag activation");
                float cursor = first.toY;
                boolean lifted = false;
                for (int i = 0; i < 2000; i++) {
                    ScrollMotion.Step step = motion.next(level);
                    if (step.newTouch || Math.abs(step.fromY - cursor) > 0.001)
                        throw new AssertionError("broken touch continuity");
                    if (step.toY < 100 || step.toY > step.fromY)
                        throw new AssertionError("out of bounds or reverse scroll");
                    if (!step.continues) {
                        if (step.fromY != step.toY || step.toY != 100)
                            throw new AssertionError("lift must not send another tap or move");
                        lifted = true; break;
                    }
                    if (step.toY != Math.round(step.toY) || step.durationMs < 1)
                        throw new AssertionError("pixel alignment");
                    if (step.durationMs > 1280) throw new AssertionError("stop response");
                    cursor = step.toY;
                }
                if (!lifted) throw new AssertionError("edge did not release");
            }
        }
        for (int hz : new int[]{60,90,120}) {
            double previousRate = 0;
            for (int level = 1; level <= 10; level++) {
                ScrollMotion m = new ScrollMotion(90, 2100.5f, 200.4f, 2.75f, 22, hz);
                ScrollMotion.Step start = m.next(level);
                if (start.fromY - start.toY != 23) throw new AssertionError("startup jump");
                ScrollMotion.Step segment = m.next(level);
                double rate = (segment.fromY - segment.toY) / (double)segment.durationMs;
                if (rate <= previousRate) throw new AssertionError("actual speed order");
                if (level >= 8 && segment.durationMs > 640) throw new AssertionError("fast stop");
                if (hz == 60 && level == 10 && rate < 0.249) throw new AssertionError("top speed");
                previousRate = rate;
                if (level != 6) continue;
                int sample = 1000 / hz;
                int last = 0, interval = 0, position = 0;
                for (int t = sample; t <= segment.durationMs; t += sample) {
                    int next = (int)Math.round(t * rate);
                    if (next == position) continue;
                    if (next != position + 1 || (interval != 0 && t - last != interval))
                        throw new AssertionError("irregular pixel cadence");
                    if (last != 0) interval = t - last;
                    last = t;
                    position = next;
                }
                if (position < 50 || interval > 22) throw new AssertionError("stalled motion");
            }
        }
        ScrollMotion longRun = new ScrollMotion(100, 10000, 100, 3, 24);
        longRun.next(6);
        int boundaries = 0;
        long elapsed = 0;
        while (elapsed < 60000) {
            ScrollMotion.Step s = longRun.next(6);
            if (!s.continues) throw new AssertionError("premature lift");
            elapsed += s.durationMs;
            boundaries++;
        }
        if (boundaries > 47) throw new AssertionError("too many callback boundaries");
        ScrollMotion edge = new ScrollMotion(10, 100, 50, 1, 8);
        edge.next(8);
        ScrollMotion.Step lastMove = edge.next(8);
        double expectedMs = (lastMove.fromY - lastMove.toY) * 8d;
        if (Math.abs(lastMove.durationMs - expectedMs) > 0.51)
            throw new AssertionError("edge decelerates");
        ScrollMotion.Step lift = edge.next(8);
        if (lift.continues || lift.fromY != lift.toY) throw new AssertionError("edge release");
        if (ScrollSpeedProfile.speedDpPerSecond(1) > 10) throw new AssertionError("level 1 too fast");
        ScrollMotion motion = new ScrollMotion(100, 1000, 100, 3, 24);
        motion.next(1);
        ScrollMotion.Step slow = motion.next(1), fast = motion.next(10);
        if (slow.toY != fast.fromY || fast.fromY - fast.toY <= slow.fromY - slow.toY)
            throw new AssertionError("speed change must retain touch and update next movement");
        if (ScrollSpeedProfile.clampLevel(-100) != 1 || ScrollSpeedProfile.clampLevel(100) != 10)
            throw new AssertionError("bounds");
        System.out.println("PASS: 10 speeds / 3 densities, continuous paths, constant motion, edge release, speed changes, callback budget, edge timing");
    }
}
