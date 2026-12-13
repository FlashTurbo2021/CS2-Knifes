package ru.nefthelp.cs2knifes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

record KnifeGeometry(List<Bone> bones, List<Clip> inspections, Clip idle, ArmAnchor rightArm, ArmAnchor leftArm,
                     Vector3f viewOrigin, Vector3f center, float fit, boolean lengthAlongX) {
    record ArmAnchor(int bone, Vector3f center) {}
    record Bone(String name, int parent, Vector3f pivot, Vector3f rotation, List<Face> faces) {}
    record Face(Vector3f[] vertices, Vector3f normal, float u, float v, float width, float height) {}
    record Keyframe(Vector3f before, Vector3f after, boolean smooth) {}
    record Track(NavigableMap<Float, Keyframe> keys) {
        Vector3f at(float time, float neutral) {
            if (keys.isEmpty()) return new Vector3f(neutral);
            var low = keys.floorEntry(time);
            var high = keys.higherEntry(time);
            if (low == null) return new Vector3f(high.getValue().before());
            if (high == null) return new Vector3f(low.getValue().after());
            float fraction = (time - low.getKey()) / (high.getKey() - low.getKey());
            var start = low.getValue().after();
            var end = high.getValue().before();
            if (!high.getValue().smooth()) return new Vector3f(start).lerp(end, fraction);
            var prior = keys.lowerEntry(low.getKey());
            var following = keys.higherEntry(high.getKey());
            var before = prior == null ? start : prior.getValue().after();
            var after = following == null ? end : following.getValue().before();
            return new Vector3f(start).hermite(new Vector3f(end).sub(before).mul(0.5f),
                    end, new Vector3f(after).sub(start).mul(0.5f), fraction, new Vector3f());
        }
    }
    record Movement(Track position, Track rotation, Track scale) {}
    record Clip(float duration, Map<String, Movement> movement) {}

    static KnifeGeometry read(JsonObject model, JsonObject animations) {
        var geometry = model.getAsJsonArray("minecraft:geometry").get(0).getAsJsonObject();
        var description = geometry.getAsJsonObject("description");
        float textureWidth = description.get("texture_width").getAsFloat();
        float textureHeight = description.get("texture_height").getAsFloat();
        List<Bone> bones = new ArrayList<>();
        Map<String, Integer> indexes = new HashMap<>();
        var minimum = new Vector3f(Float.POSITIVE_INFINITY);
        var maximum = new Vector3f(Float.NEGATIVE_INFINITY);

        var restPose = new ArrayList<Matrix4f>();
        ArmAnchor rightArm = null;
        ArmAnchor leftArm = null;
        Vector3f viewOrigin = new Vector3f(3.5f, 3.5f, -1);
        for (var element : geometry.getAsJsonArray("bones")) {
            var source = element.getAsJsonObject();
            String name = source.get("name").getAsString();
            int parent = source.has("parent") ? indexes.get(source.get("parent").getAsString()) : -1;
            var faces = new ArrayList<Face>();
            if (!name.contains("hand_pos") && source.has("cubes")) {
                for (var cube : source.getAsJsonArray("cubes")) {
                    addCube(cube.getAsJsonObject(), faces, textureWidth, textureHeight);
                }
            }
            int index = bones.size();
            var pivot = vector(source.get("pivot"), 0);
            var rotation = vector(source.get("rotation"), 0);
            var transform = around(pivot, rotation, new Vector3f(), new Vector3f(1));
            if (parent >= 0) transform.mulLocal(restPose.get(parent));
            restPose.add(transform);
            for (Face face : faces) {
                for (Vector3f vertex : face.vertices()) {
                    var position = transform.transformPosition(vertex, new Vector3f());
                    minimum.min(position);
                    maximum.max(position);
                }
            }
            if (name.equals("idle_view")) viewOrigin = pivot;
            if (name.equals("righthand_pos")) rightArm = armAnchor(index, source, pivot, 1);
            if (name.equals("lefthand_pos")) leftArm = armAnchor(index, source, pivot, -1);
            indexes.put(name, index);
            bones.add(new Bone(name, parent, pivot, rotation, List.copyOf(faces)));
        }
        Vector3f size = new Vector3f(maximum).sub(minimum);
        float extent = Math.max(size.x, Math.max(size.y, size.z));
        if (!Float.isFinite(extent) || extent <= 0) {
            throw new IllegalArgumentException("Invalid knife geometry bounds");
        }
        var clips = animations.getAsJsonObject("animations");
        var idle = clips.has("static_idle") ? readClip(clips.getAsJsonObject("static_idle")) : null;
        return new KnifeGeometry(List.copyOf(bones), readClips(clips), idle, rightArm, leftArm,
                viewOrigin, minimum.lerp(maximum, 0.5f), 0.85f / extent, size.x > size.z * 1.05f);
    }

    private static ArmAnchor armAnchor(int index, JsonObject bone, Vector3f pivot, int side) {
        var cubes = bone.getAsJsonArray("cubes");
        if (cubes == null || cubes.isEmpty()) {
            return new ArmAnchor(index, new Vector3f(pivot).add(side * 5.5f, 6, 0));
        }
        var cube = cubes.get(0).getAsJsonObject();
        var center = vector(cube.get("origin"), 0).fma(0.5f, vector(cube.get("size"), 0));
        return new ArmAnchor(index, center);
    }

    private static void addCube(JsonObject cube, List<Face> faces, float textureWidth, float textureHeight) {
        Vector3f origin = vector(cube.get("origin"), 0);
        Vector3f size = vector(cube.get("size"), 0);
        float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0;
        var vertices = new Vector3f[8];
        var pivot = cube.has("pivot") ? vector(cube.get("pivot"), 0) : new Vector3f(origin).fma(0.5f, size);
        Matrix4f rotation = around(pivot, vector(cube.get("rotation"), 0), new Vector3f(), new Vector3f(1));
        for (int i = 0; i < vertices.length; i++) {
            vertices[i] = rotation.transformPosition(new Vector3f(
                    origin.x + ((i & 1) == 0 ? -inflate : size.x + inflate),
                    origin.y + ((i & 2) == 0 ? -inflate : size.y + inflate),
                    origin.z + ((i & 4) == 0 ? -inflate : size.z + inflate)));
        }
        var uv = cube.getAsJsonObject("uv");
        if (size.x != 0 && size.y != 0) {
            face(faces, uv, "north", vertices, 1, 0, 2, 3, rotation, 0, 0, -1, textureWidth, textureHeight);
            face(faces, uv, "south", vertices, 4, 5, 7, 6, rotation, 0, 0, 1, textureWidth, textureHeight);
        }
        if (size.y != 0 && size.z != 0) {
            face(faces, uv, "west", vertices, 0, 4, 6, 2, rotation, -1, 0, 0, textureWidth, textureHeight);
            face(faces, uv, "east", vertices, 5, 1, 3, 7, rotation, 1, 0, 0, textureWidth, textureHeight);
        }
        if (size.x != 0 && size.z != 0) {
            face(faces, uv, "up", vertices, 6, 7, 3, 2, rotation, 0, 1, 0, textureWidth, textureHeight);
            face(faces, uv, "down", vertices, 0, 1, 5, 4, rotation, 0, -1, 0, textureWidth, textureHeight);
        }
    }

    private static void face(List<Face> faces, JsonObject uv, String name, Vector3f[] vertices, int a, int b, int c, int d,
                             Matrix4f rotation, float nx, float ny, float nz, float textureWidth, float textureHeight) {
        if (!uv.has(name)) return;
        var mapping = uv.getAsJsonObject(name);
        var corner = mapping.getAsJsonArray("uv");
        var size = mapping.getAsJsonArray("uv_size");
        if (size == null) return;
        var normal = rotation.transformDirection(new Vector3f(nx, ny, nz));
        faces.add(new Face(new Vector3f[]{vertices[a], vertices[b], vertices[c], vertices[d]}, normal,
                corner.get(0).getAsFloat() / textureWidth, corner.get(1).getAsFloat() / textureHeight,
                size.get(0).getAsFloat() / textureWidth, size.get(1).getAsFloat() / textureHeight));
    }

    private static List<Clip> readClips(JsonObject source) {
        return source.entrySet().stream()
                .filter(entry -> entry.getKey().matches("inspect(_[0-9]+)?"))
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> readClip(entry.getValue().getAsJsonObject())).toList();
    }

    private static Clip readClip(JsonObject clip) {
        Map<String, Movement> movements = new HashMap<>();
        for (var bone : clip.getAsJsonObject("bones").entrySet()) {
            var channels = bone.getValue().getAsJsonObject();
            movements.put(bone.getKey(), new Movement(track(channels.get("position"), 0),
                    track(channels.get("rotation"), 0), track(channels.get("scale"), 1)));
        }
        float length = clip.has("animation_length") ? clip.get("animation_length").getAsFloat() : 0;
        return new Clip(length, Map.copyOf(movements));
    }

    private static Track track(JsonElement element, float neutral) {
        NavigableMap<Float, Keyframe> keys = new TreeMap<>();
        if (element != null && !element.isJsonObject()) {
            var value = vector(element, neutral);
            keys.put(0f, new Keyframe(value, value, false));
        } else if (element != null) {
            for (var entry : element.getAsJsonObject().entrySet()) {
                var value = entry.getValue();
                if (value.isJsonObject()) {
                    var frame = value.getAsJsonObject();
                    var after = vector(frame.has("post") ? frame.get("post") : frame.get("pre"), neutral);
                    var before = frame.has("pre") ? vector(frame.get("pre"), neutral) : after;
                    keys.put(Float.parseFloat(entry.getKey()), new Keyframe(before, after, frame.has("lerp_mode") && frame.get("lerp_mode").getAsString().equals("catmullrom")));
                } else {
                    var constant = vector(value, neutral);
                    keys.put(Float.parseFloat(entry.getKey()), new Keyframe(constant, constant, false));
                }
            }
        }
        return new Track(keys);
    }

    private static Vector3f vector(JsonElement element, float neutral) {
        if (element == null) return new Vector3f(neutral);
        if (element.isJsonObject()) return vector(element.getAsJsonObject().get("vector"), neutral);
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isNumber()) {
            return new Vector3f(element.getAsFloat());
        }
        if (!element.isJsonArray()) return new Vector3f(neutral);
        var array = element.getAsJsonArray();
        return new Vector3f(number(array.get(0), neutral), number(array.get(1), neutral), number(array.get(2), neutral));
    }

    private static float number(JsonElement element, float neutral) {
        return element.getAsJsonPrimitive().isNumber() ? element.getAsFloat() : neutral;
    }

    static Matrix4f around(Vector3f pivot, Vector3f degrees, Vector3f offset, Vector3f scale) {
        float rad = (float) Math.PI / 180;
        // Keep positions in the authored axes and convert GeckoLib's Bedrock Euler angles into that basis.
        return new Matrix4f().translate(offset).translate(pivot)
                .rotateZYX(-degrees.z * rad, degrees.y * rad, -degrees.x * rad)
                .scale(scale).translate(-pivot.x, -pivot.y, -pivot.z);
    }
}
