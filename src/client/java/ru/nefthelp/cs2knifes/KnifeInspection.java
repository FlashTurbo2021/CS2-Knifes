package ru.nefthelp.cs2knifes;

final class KnifeInspection {
    final KnifeGeometry.Clip clip;
    private long startedAt;
    private boolean holding;

    KnifeInspection(KnifeGeometry.Clip clip, long now, boolean holding) {
        this.clip = clip;
        this.startedAt = now;
        this.holding = holding;
    }

    float sample(long now) {
        float elapsed = (now - startedAt) / 1_000_000_000f;
        if (!holding || elapsed <= clip.hold().end()) return elapsed;

        var hold = clip.hold();
        float length = hold.end() - hold.start();
        if (length <= 0) return hold.start();

        // Reverse within the hold so there is no jump between its two ends.
        float phase = (elapsed - hold.start()) % (2 * length);
        return hold.start() + Math.min(phase, 2 * length - phase);
    }

    void release(long now) {
        if (!holding) return;
        startedAt = now - Math.round(sample(now) * 1_000_000_000d);
        holding = false;
    }
}
