package ru.nefthelp.cs2knifes.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import ru.nefthelp.cs2knifes.KnifesClient;

public final class HandGlow {
    private static final int ACCENT = 0xFF4C8DFF;
    private static final HandGlow INSTANCE = new HandGlow();

    private HandGlow() {
    }

    public static HandGlow get() {
        return INSTANCE;
    }

    public void render(float partialTicks, PoseStack pose, FirstPersonHandsAndItemsRenderer renderer,
                       LocalPlayer player, int light) {
        GlowSettings settings = GlowSettings.get();
        if (!settings.enabled || !shouldGlow(player, settings)) return;
        int color = glowColor(settings);
        if (color >>> 24 == 0) return;
        float radius = settings.radius;
        if (settings.glowStyle.equals("Flame")) {
            GlowRenderer.INSTANCE.renderHandFlame(pose, partialTicks, renderer, player, light, color, radius,
                    settings.intensity, settings.flameHeight, settings.flameTrail,
                    settings.colorMode.equals("Texture"));
        } else if (settings.glowStyle.equals("Rimlight")) {
            if (!settings.spring && !settings.hitDelay) {
                GlowRenderer.INSTANCE.renderHandRim(pose, partialTicks, renderer, player, light, color, radius);
            } else {
                GlowRenderer.INSTANCE.renderHandGhost(pose, partialTicks, renderer, player, light, color, radius,
                        settings.spring, settings.hitDelay, settings.hitDelayTime);
            }
        } else {
            GlowRenderer.INSTANCE.renderHandGlow(pose, partialTicks, renderer, player, light, color, radius);
        }
    }

    private boolean shouldGlow(LocalPlayer player, GlowSettings settings) {
        if (settings.mode == GlowSettings.Mode.ALL) {
            return !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty();
        }
        return KnifesClient.canRenderFirstPerson(player.getMainHandItem())
                || KnifesClient.canRenderFirstPerson(player.getOffhandItem());
    }

    private int glowColor(GlowSettings settings) {
        int base;
        switch (settings.colorMode) {
            case "Static" -> base = settings.color;
            case "Fade" -> base = GlowColor.fade(10, 0, settings.fadeColor1, settings.fadeColor2);
            case "Texture" -> base = GlowColor.WHITE;
            default -> base = GlowColor.fade(10, 0, ACCENT, GlowColor.darken(ACCENT, 0.25F));
        }
        return GlowColor.multiplyAlpha(base, settings.intensity);
    }
}
