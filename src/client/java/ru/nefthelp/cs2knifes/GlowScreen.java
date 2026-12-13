package ru.nefthelp.cs2knifes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import ru.nefthelp.cs2knifes.glow.GlowSettings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public final class GlowScreen extends Screen {
    private static final Integer[] PALETTE = {
            0xFF55FFFF, 0xFFFF8C60, 0xFFFF20A0, 0xFF4C8DFF,
            0xFF7CFF6B, 0xFFFFE45E, 0xFFFFFFFF, 0xFFB07CFF
    };

    private final Screen parent;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;

    public GlowScreen(Screen parent) {
        super(Component.translatable("cs2_knifes.glow.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        GlowSettings settings = GlowSettings.get();
        boolean flame = settings.glowStyle.equals("Flame");
        boolean rim = settings.glowStyle.equals("Rimlight");
        int rows = 4;
        if (flame) rows += 2;
        if (rim) rows += settings.hitDelay ? 2 : 1;
        if (settings.colorMode.equals("Static")) rows += 1;
        if (settings.colorMode.equals("Fade")) rows += 2;

        panelWidth = Math.min(300, width - 16);
        panelHeight = Math.min(28 + rows * 24 + 34, height - 12);
        panelX = (width - panelWidth) / 2;
        panelY = (height - panelHeight) / 2;
        int left = panelX + 10;
        int inner = panelWidth - 20;
        int half = (inner - 6) / 2;
        int right = left + half + 6;

        int y = panelY + 28;
        addRenderableWidget(CycleButton.onOffBuilder(settings.enabled)
                .create(left, y, half, 20, label("enabled"), (button, value) -> settings.enabled = value));
        addRenderableWidget(CycleButton.builder(GlowScreen::modeLabel, settings.mode)
                .withValues(GlowSettings.Mode.KNIFE, GlowSettings.Mode.ALL)
                .displayOnlyValue()
                .create(right, y, half, 20, label("mode"), (button, value) -> settings.mode = value));
        y += 24;

        addRenderableWidget(CycleButton.builder(GlowScreen::styleLabel, settings.glowStyle)
                .withValues("Bloom", "Flame", "Rimlight")
                .displayOnlyValue()
                .create(left, y, half, 20, label("style"), (button, value) -> {
                    settings.glowStyle = value;
                    rebuildWidgets();
                }));
        addRenderableWidget(CycleButton.builder(GlowScreen::colorModeLabel, settings.colorMode)
                .withValues("Client", "Static", "Fade", "Texture")
                .displayOnlyValue()
                .create(right, y, half, 20, label("colorMode"), (button, value) -> {
                    settings.colorMode = value;
                    rebuildWidgets();
                }));
        y += 24;

        addRenderableWidget(new FloatSlider(left, y, inner, 20, "intensity", 0.0F, 1.0F, 0.05F,
                settings.intensity, value -> settings.intensity = value));
        y += 24;
        addRenderableWidget(new FloatSlider(left, y, inner, 20, "radius", 1.0F, 12.0F, 0.5F,
                settings.radius, value -> settings.radius = value));
        y += 24;

        if (flame) {
            addRenderableWidget(new FloatSlider(left, y, inner, 20, "flameHeight", 0.05F, 0.6F, 0.01F,
                    settings.flameHeight, value -> settings.flameHeight = value));
            y += 24;
            addRenderableWidget(new FloatSlider(left, y, inner, 20, "flameTrail", 0.0F, 1.0F, 0.05F,
                    settings.flameTrail, value -> settings.flameTrail = value));
            y += 24;
        }

        if (rim) {
            addRenderableWidget(CycleButton.onOffBuilder(settings.spring)
                    .create(left, y, half, 20, label("spring"), (button, value) -> settings.spring = value));
            addRenderableWidget(CycleButton.onOffBuilder(settings.hitDelay)
                    .create(right, y, half, 20, label("hitDelay"), (button, value) -> {
                        settings.hitDelay = value;
                        rebuildWidgets();
                    }));
            y += 24;
            if (settings.hitDelay) {
                addRenderableWidget(new FloatSlider(left, y, inner, 20, "hitDelayTime", 0.05F, 0.5F, 0.01F,
                        settings.hitDelayTime, value -> settings.hitDelayTime = value));
                y += 24;
            }
        }

        if (settings.colorMode.equals("Static")) {
            addRenderableWidget(colorButton(left, y, inner, "color", settings.color, value -> settings.color = value));
            y += 24;
        } else if (settings.colorMode.equals("Fade")) {
            addRenderableWidget(colorButton(left, y, inner, "color1", settings.fadeColor1,
                    value -> settings.fadeColor1 = value));
            y += 24;
            addRenderableWidget(colorButton(left, y, inner, "color2", settings.fadeColor2,
                    value -> settings.fadeColor2 = value));
            y += 24;
        }

        addRenderableWidget(Button.builder(label("done"), button -> onClose())
                .bounds(left, panelY + panelHeight - 28, inner, 20).build());
    }

    private CycleButton<Integer> colorButton(int x, int y, int width, String key, int current,
                                             Consumer<Integer> setter) {
        List<Integer> values = new ArrayList<>(Arrays.asList(PALETTE));
        if (!values.contains(current)) values.add(0, current);
        return CycleButton.builder(GlowScreen::colorLabel, current)
                .withValues(values)
                .displayOnlyValue()
                .create(x, y, width, 20, label(key), (button, value) -> setter.accept(value));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        graphics.fill(0, 0, width, height, 0xB0101218);
        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, 0xFF202633);
        graphics.outline(panelX, panelY, panelWidth, panelHeight, 0xFF4A5C71);
        graphics.centeredText(font, title, panelX + panelWidth / 2, panelY + 9, 0xFFF2F6FC);
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // The panel draws its own backdrop.
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        GlowSettings.get().write();
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private static Component label(String name) {
        return Component.translatable("cs2_knifes.glow." + name);
    }

    private static Component modeLabel(GlowSettings.Mode mode) {
        return Component.translatable("cs2_knifes.glow.mode." + (mode == GlowSettings.Mode.ALL ? "all" : "knife"));
    }

    private static Component styleLabel(String style) {
        return Component.translatable("cs2_knifes.glow.style." + style.toLowerCase(Locale.ROOT));
    }

    private static Component colorModeLabel(String mode) {
        return Component.translatable("cs2_knifes.glow.colorMode." + mode.toLowerCase(Locale.ROOT));
    }

    private static Component colorLabel(int color) {
        return Component.literal(String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF));
    }

    private static final class FloatSlider extends AbstractSliderButton {
        private final String key;
        private final float min;
        private final float max;
        private final float step;
        private final Consumer<Float> setter;

        FloatSlider(int x, int y, int width, int height, String key, float min, float max, float step,
                    float value, Consumer<Float> setter) {
            super(x, y, width, height, Component.empty(), (value - min) / (max - min));
            this.key = key;
            this.min = min;
            this.max = max;
            this.step = step;
            this.setter = setter;
            updateMessage();
        }

        private float actual() {
            float raw = this.min + (this.max - this.min) * (float) this.value;
            float snapped = Math.round(raw / this.step) * this.step;
            return Mth.clamp(snapped, this.min, this.max);
        }

        @Override
        protected void updateMessage() {
            setMessage(label(this.key).copy().append(": ")
                    .append(Component.literal(String.format(Locale.ROOT, "%.2f", actual()))));
        }

        @Override
        protected void applyValue() {
            this.setter.accept(actual());
        }
    }
}
