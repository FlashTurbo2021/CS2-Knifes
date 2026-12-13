package ru.nefthelp.cs2knifes;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

public final class KnifeRenderer implements SpecialModelRenderer<KnifeRenderer.Frame> {
    public static final KnifeRenderer INSTANCE = new KnifeRenderer();
    private static final Vector3fc[] EXTENTS = {
            new Vector3f(-0.49f, -0.49f, -0.49f), new Vector3f(0.49f, 0.49f, 0.49f)
    };

    record Frame(KnifeArchive.Knife knife, KnifeGeometry.Clip clip, float elapsed) {}

    public static Vector3fc[] extents() {
        return EXTENTS;
    }

    @Override
    public void submit(Frame frame, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        submit(frame, pose, collector, light, overlay, false);
    }

    void submitPreview(Frame frame, PoseStack pose, SubmitNodeCollector collector, int light, int overlay) {
        submit(frame, pose, collector, light, overlay, frame.clip() != null);
    }

    private void submit(Frame frame, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean centerAnimated) {
        var geometry = frame.knife().geometry();
        var matrices = boneMatrices(geometry, null, frame.clip(), frame.elapsed());

        pose.pushPose();
        pose.scale(geometry.fit(), geometry.fit(), geometry.fit());
        Vector3f center = centerAnimated ? animatedCenter(geometry, matrices) : geometry.center();
        pose.translate(-center.x, -center.y, -center.z);
        submitGeometry(frame.knife(), matrices, pose, collector, light, overlay, false);
        pose.popPose();
    }

    static Matrix4f[] boneMatrices(KnifeGeometry geometry, KnifeGeometry.Clip idle, KnifeGeometry.Clip clip, float elapsed) {
        var bones = geometry.bones();
        var matrices = new Matrix4f[bones.size()];
        float fade = 0;
        if (clip != null) {
            float fadeIn = clip.hold() == null ? 0.055f : 0.14f;
            fade = Math.clamp(Math.min(elapsed / fadeIn, (clip.duration() - elapsed) / 0.14f), 0, 1);
        }
        float blend = fade * fade * (3 - 2 * fade);
        for (int i = 0; i < bones.size(); i++) {
            var bone = bones.get(i);
            var baseline = idle == null ? null : idle.movement().get(bone.name());
            var active = clip == null ? null : clip.movement().get(bone.name());
            var rotation = baseline == null ? new Vector3f() : baseline.rotation().at(0, 0);
            var offset = baseline == null ? new Vector3f() : baseline.position().at(0, 0);
            var size = baseline == null ? new Vector3f(1) : baseline.scale().at(0, 1);
            if (active != null) {
                if (!active.position().keys().isEmpty()) {
                    var position = active.position().at(elapsed, 0);
                    if (clip.hold() == null && bone.name().equals("knife_and_right")) {
                        // Fit the downward follow-through to Minecraft's first-person framing.
                        float drop = offset.y - position.y;
                        position.y += Math.max(0, drop - 4) * 0.65f;
                    }
                    offset.lerp(position, blend);
                }
                if (!active.scale().keys().isEmpty()) size.lerp(active.scale().at(elapsed, 1), blend);
                if (!active.rotation().keys().isEmpty()) {
                    var angles = active.rotation().at(elapsed, 0);
                    if (blend < 1) {
                        angles.sub(rotation);
                        angles.set(wrapAngle(angles.x), wrapAngle(angles.y), wrapAngle(angles.z)).add(rotation);
                    }
                    rotation.lerp(angles, blend);
                }
            }

            var transform = KnifeGeometry.around(bone.pivot(), rotation.add(bone.rotation()), offset, size);
            matrices[i] = bone.parent() == -1 ? transform : transform.mulLocal(matrices[bone.parent()]);
        }
        return matrices;
    }

    static void submitGeometry(KnifeArchive.Knife knife, Matrix4f[] matrices, PoseStack pose,
                               SubmitNodeCollector collector, int light, int overlay, boolean mirrored) {
        var bones = knife.geometry().bones();
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(knife.texture()), (drawPose, vertices) -> {
            var position = new Vector3f();
            var normal = new Vector3f();
            for (int i = 0; i < bones.size(); i++) {
                for (var face : bones.get(i).faces()) {
                    matrices[i].transformDirection(face.normal(), normal).normalize();
                    for (int vertex = 0; vertex < 4; vertex++) {
                        int corner = mirrored ? 3 - vertex : vertex;
                        matrices[i].transformPosition(face.vertices()[corner], position);
                        float u = face.u() + ((corner == 1 || corner == 2) ? face.width() : 0);
                        float v = face.v() + (corner < 2 ? face.height() : 0);
                        vertices.addVertex(drawPose, position).setColor(-1).setUv(u, v)
                                .setOverlay(overlay).setLight(light).setNormal(drawPose, normal);
                    }
                }
            }
        });
    }

    private static Vector3f animatedCenter(KnifeGeometry geometry, Matrix4f[] matrices) {
        var min = new Vector3f(Float.POSITIVE_INFINITY);
        var max = new Vector3f(Float.NEGATIVE_INFINITY);
        var position = new Vector3f();
        for (int i = 0; i < matrices.length; i++) {
            for (var face : geometry.bones().get(i).faces()) {
                for (var vertex : face.vertices()) {
                    matrices[i].transformPosition(vertex, position);
                    min.min(position);
                    max.max(position);
                }
            }
        }
        return min.lerp(max, 0.5f);
    }

    private static float wrapAngle(float degrees) {
        return degrees - 360 * Math.round(degrees / 360);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> consumer) {
        for (Vector3fc vertex : EXTENTS) consumer.accept(vertex);
    }

    @Override
    public Frame extractArgument(ItemStack stack) {
        return null;
    }
}
