package ru.nefthelp.cs2knifes.glow;

import net.minecraft.util.Mth;

public final class GlowColor {
    public static final int WHITE = rgba(255, 255, 255, 255);

    private GlowColor() {
    }

    public static int red(int color) {
        return color >> 16 & 0xFF;
    }

    public static int green(int color) {
        return color >> 8 & 0xFF;
    }

    public static int blue(int color) {
        return color & 0xFF;
    }

    public static int alpha(int color) {
        return color >>> 24;
    }

    public static int rgba(int red, int green, int blue, int alpha) {
        return (Mth.clamp(alpha, 0, 255) << 24) | (Mth.clamp(red, 0, 255) << 16)
                | (Mth.clamp(green, 0, 255) << 8) | Mth.clamp(blue, 0, 255);
    }

    public static int multiplyAlpha(int color, float factor) {
        return rgba(red(color), green(color), blue(color), Math.round(alpha(color) * factor));
    }

    public static int darken(int color, float factor) {
        return rgba(Math.round(red(color) * factor), Math.round(green(color) * factor),
                Math.round(blue(color) * factor), alpha(color));
    }

    public static int interpolate(int from, int to, float delta) {
        float clamped = Mth.clamp(delta, 0, 1);
        return rgba(Mth.lerpInt(clamped, red(from), red(to)), Mth.lerpInt(clamped, green(from), green(to)),
                Mth.lerpInt(clamped, blue(from), blue(to)), Mth.lerpInt(clamped, alpha(from), alpha(to)));
    }

    public static int fade(int periodMs, int offset, int from, int to) {
        int angle = (int) ((System.currentTimeMillis() / periodMs + offset) % 360L);
        int triangle = angle >= 180 ? 360 - angle : angle;
        return interpolate(from, to, triangle / 180.0F);
    }
}
