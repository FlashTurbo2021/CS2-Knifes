package ru.nefthelp.cs2knifes.glow;

import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class GlowSettings {
    public enum Mode { KNIFE, ALL }

    private static final Logger LOGGER = LoggerFactory.getLogger("cs2_knifes/glow");
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("cs2-knifes-glow.properties");
    private static final GlowSettings INSTANCE = new GlowSettings();

    public boolean enabled = true;
    public String glowStyle = "Bloom";
    public boolean spring = false;
    public boolean hitDelay = false;
    public float hitDelayTime = 0.12f;
    public String colorMode = "Client";
    public int color = 0xFF55FFFF;
    public int fadeColor1 = 0xFFFF8C60;
    public int fadeColor2 = 0xFFFF20A0;
    public float intensity = 1.0f;
    public float radius = 4.0f;
    public float flameHeight = 0.25f;
    public float flameTrail = 0.05f;
    public Mode mode = Mode.KNIFE;

    private GlowSettings() {
    }

    public static GlowSettings get() {
        return INSTANCE;
    }

    public static void load() {
        INSTANCE.read();
    }

    private void read() {
        Properties properties = new Properties();
        boolean existed = Files.isRegularFile(FILE);
        if (existed) {
            try (Reader reader = Files.newBufferedReader(FILE)) {
                properties.load(reader);
            } catch (IOException error) {
                LOGGER.warn("Could not read the glow config", error);
            }
        }
        enabled = bool(properties, "handglow.enabled", enabled);
        glowStyle = text(properties, "handglow.glowStyle", glowStyle);
        spring = bool(properties, "handglow.spring", spring);
        hitDelay = bool(properties, "handglow.hitDelay", hitDelay);
        hitDelayTime = number(properties, "handglow.hitDelayTime", hitDelayTime);
        colorMode = text(properties, "handglow.colorMode", colorMode);
        color = color(properties, "handglow.color", color);
        fadeColor1 = color(properties, "handglow.fadeColor1", fadeColor1);
        fadeColor2 = color(properties, "handglow.fadeColor2", fadeColor2);
        intensity = number(properties, "handglow.intensity", intensity);
        radius = number(properties, "handglow.radius", radius);
        flameHeight = number(properties, "handglow.flameHeight", flameHeight);
        flameTrail = number(properties, "handglow.flameTrail", flameTrail);
        mode = properties.getProperty("handglow.mode", mode.name()).trim().equalsIgnoreCase("All") ? Mode.ALL : Mode.KNIFE;
        if (!existed) write();
    }

    public void write() {
        Properties properties = new Properties();
        properties.setProperty("handglow.enabled", Boolean.toString(enabled));
        properties.setProperty("handglow.glowStyle", glowStyle);
        properties.setProperty("handglow.spring", Boolean.toString(spring));
        properties.setProperty("handglow.hitDelay", Boolean.toString(hitDelay));
        properties.setProperty("handglow.hitDelayTime", Float.toString(hitDelayTime));
        properties.setProperty("handglow.colorMode", colorMode);
        properties.setProperty("handglow.color", hex(color));
        properties.setProperty("handglow.fadeColor1", hex(fadeColor1));
        properties.setProperty("handglow.fadeColor2", hex(fadeColor2));
        properties.setProperty("handglow.intensity", Float.toString(intensity));
        properties.setProperty("handglow.radius", Float.toString(radius));
        properties.setProperty("handglow.flameHeight", Float.toString(flameHeight));
        properties.setProperty("handglow.flameTrail", Float.toString(flameTrail));
        properties.setProperty("handglow.mode", mode == Mode.ALL ? "All" : "Knife");
        try {
            Files.createDirectories(FILE.getParent());
            try (Writer writer = Files.newBufferedWriter(FILE)) {
                properties.store(writer, "CS2 Knifes hand glow. Same keys and defaults as the Sadness Hand Glow feature.");
            }
        } catch (IOException error) {
            LOGGER.warn("Could not save the glow config", error);
        }
    }

    private static boolean bool(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(key);
        return value == null ? fallback : Boolean.parseBoolean(value.trim());
    }

    private static String text(Properties properties, String key, String fallback) {
        String value = properties.getProperty(key);
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static float number(Properties properties, String key, float fallback) {
        String value = properties.getProperty(key);
        if (value == null) return fallback;
        try {
            return Float.parseFloat(value.trim());
        } catch (NumberFormatException error) {
            return fallback;
        }
    }

    private static int color(Properties properties, String key, int fallback) {
        String value = properties.getProperty(key);
        if (value == null) return fallback;
        try {
            return (int) Long.parseLong(value.trim().replace("#", ""), 16);
        } catch (NumberFormatException error) {
            return fallback;
        }
    }

    private static String hex(int value) {
        return String.format("%08X", value);
    }
}
