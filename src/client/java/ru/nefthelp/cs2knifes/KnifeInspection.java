package ru.nefthelp.cs2knifes;

final class KnifeInspection {
    private static final long REPEAT_HOLD_NANOS = 160_000_000L;

    final KnifeGeometry.Clip clip;
    private long startedAt;
    private boolean holding;
    private long releaseAfter;
    private ReturnToHold returning;

    KnifeInspection(KnifeGeometry.Clip clip, long now, boolean holding) {
        this.clip = clip;
        this.startedAt = now;
        this.holding = holding;
        this.releaseAfter = now;
    }

    float sample(long now) {
        if (returning != null && now - returning.startedAt() < returning.duration()) {
            float progress = (float) (now - returning.startedAt()) / returning.duration();
            float eased = progress * progress * (3 - 2 * progress);
            return returning.from() + (clip.hold().end() - returning.from()) * eased;
        }

        float elapsed = (now - startedAt) / 1_000_000_000f;
        if (!holding || elapsed <= clip.hold().end()) return elapsed;

        var hold = clip.hold();
        float length = hold.end() - hold.start();
        if (length <= 0) return hold.start();

        // Reverse within the hold so there is no jump between its two ends.
        float phase = (elapsed - hold.start()) % (2 * length);
        return hold.start() + Math.min(phase, 2 * length - phase);
    }

    void resume(long now) {
        if (holding) {
            if (now + REPEAT_HOLD_NANOS - releaseAfter > 0) releaseAfter = now + REPEAT_HOLD_NANOS;
            return;
        }

        float current = sample(now);
        float holdEnd = clip.hold().end();
        long reachedHoldAt;
        if (current > holdEnd) {
            // Come back through the same poses when the knife has already started to lower.
            long duration = nanos(Math.clamp((current - holdEnd) / 3.5f, 0.08f, 0.32f));
            returning = new ReturnToHold(now, duration, current);
            reachedHoldAt = now + duration;
        } else {
            reachedHoldAt = now + nanos(holdEnd - current);
        }
        startedAt = reachedHoldAt - nanos(holdEnd);
        releaseAfter = reachedHoldAt + REPEAT_HOLD_NANOS;
        holding = true;
    }

    void release(long now) {
        if (!holding || now - releaseAfter < 0) return;
        startedAt = now - nanos(sample(now));
        holding = false;
        returning = null;
    }

    private static long nanos(float seconds) {
        return Math.round(seconds * 1_000_000_000d);
    }

    private record ReturnToHold(long startedAt, long duration, float from) {}
}
