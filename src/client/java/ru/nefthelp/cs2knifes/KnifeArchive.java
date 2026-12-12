package ru.nefthelp.cs2knifes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

final class KnifeArchive {
    private static final int ENTRY_LIMIT = 2 * 1024 * 1024;

    record Knife(String id, String label, String family, KnifeGeometry geometry, byte[] png) {
        static final Knife VANILLA = new Knife("vanilla", "", "vanilla", null, null);

        Component name() {
            return this == VANILLA ? Component.translatable("cs2_knifes.knife.vanilla") : Component.literal(label);
        }

        Identifier texture() {
            return Identifier.fromNamespaceAndPath(KnifesClient.ID, "imported/" + id);
        }
    }

    static List<Knife> load(Path archive) throws IOException {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            var index = parse(zip, "knives/index.json").getAsJsonArray();
            if (index.isEmpty() || index.size() > 256) {
                throw new IOException("Unexpected number of knife appearances");
            }

            Map<String, KnifeGeometry> geometries = new HashMap<>();
            Map<String, Knife> knives = new java.util.LinkedHashMap<>();
            for (JsonElement element : index) {
                JsonObject row = element.getAsJsonObject();
                String id = slug(row, "id");
                String family = slug(row, "geo");
                String animation = slug(row, "anim");
                String modelKey = family + "/" + animation;
                KnifeGeometry geometry = geometries.get(modelKey);
                if (geometry == null) {
                    var model = parse(zip, "knives/geo/" + family + ".json").getAsJsonObject();
                    var clips = parse(zip, "knives/anim/" + animation + ".json").getAsJsonObject();
                    geometry = KnifeGeometry.read(model, clips);
                    geometries.put(modelKey, geometry);
                }
                byte[] png = read(zip, "knives/textures/" + id + ".png");
                var pixels = java.nio.ByteBuffer.wrap(png);
                if (png.length < 24 || pixels.getLong(0) != 0x89504E470D0A1A0AL
                        || pixels.getInt(16) <= 0 || pixels.getInt(16) > 2048
                        || pixels.getInt(20) <= 0 || pixels.getInt(20) > 2048) {
                    throw new IOException("Invalid knife texture: " + id);
                }
                var knife = new Knife(id, row.get("name").getAsString(), family, geometry, png);
                if (knives.putIfAbsent(id, knife) != null) {
                    throw new IOException("Duplicate knife: " + id);
                }
            }

            var result = new ArrayList<Knife>(knives.size() + 1);
            result.add(Knife.VANILLA);
            result.addAll(knives.values());
            return List.copyOf(result);
        } catch (RuntimeException error) {
            throw new IOException("Could not read the knife archive", error);
        }
    }

    private static String slug(JsonObject object, String field) throws IOException {
        String value = object.get(field).getAsString();
        if (!value.matches("[a-z0-9_]{1,80}")) {
            throw new IOException("Invalid knife identifier");
        }
        return value;
    }

    private static JsonElement parse(ZipFile zip, String name) throws IOException {
        return JsonParser.parseString(new String(read(zip, name), StandardCharsets.UTF_8));
    }

    private static byte[] read(ZipFile zip, String name) throws IOException {
        var entry = zip.getEntry(name);
        if (entry == null || entry.getSize() > ENTRY_LIMIT) {
            throw new IOException("Missing or oversized archive entry: " + name);
        }
        try (var stream = zip.getInputStream(entry)) {
            byte[] data = stream.readNBytes(ENTRY_LIMIT + 1);
            if (data.length > ENTRY_LIMIT) {
                throw new IOException("Oversized archive entry: " + name);
            }
            return data;
        }
    }
}
