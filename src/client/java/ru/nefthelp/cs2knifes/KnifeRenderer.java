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
        var bones = geometry.bones();
        var matrices = new Matrix4f[bones.size()];
        for (int i = 0; i < bones.size(); i++) {
            var bone = bones.get(i);
            var rotation = new Vector3f(bone.rotation());
            var offset = new Vector3f();
            var size = new Vector3f(1);
            if (frame.clip() != null) {
                var motion = frame.clip().movement().get(bone.name());
                if (motion != null) {
                    float blend = Math.clamp(Math.min(frame.elapsed(), frame.clip().duration() - frame.elapsed()) / 0.14f, 0, 1);
                    var angles = motion.rotation().at(frame.elapsed(), 0);
                    if (blend < 1) {
                        angles.set(wrapAngle(angles.x), wrapAngle(angles.y), wrapAngle(angles.z)).mul(blend);
                    }
                    rotation.add(angles);
                    offset.set(motion.position().at(frame.elapsed(), 0)).mul(blend);
                    size.lerp(motion.scale().at(frame.elapsed(), 1), blend);
                }
            }

            var transform = KnifeGeometry.around(bone.pivot(), rotation, offset, size);
            matrices[i] = bone.parent() == -1 ? transform : new Matrix4f(matrices[bone.parent()]).mul(transform);
        }

        pose.pushPose();
        pose.scale(geometry.fit(), geometry.fit(), geometry.fit());
        Vector3f center = centerAnimated ? animatedCenter(geometry, matrices) : geometry.center();
        pose.translate(-center.x, -center.y, -center.z);
        collector.submitCustomGeometry(pose, RenderTypes.entityCutout(frame.knife().texture()), (drawPose, vertices) -> {
            var position = new Vector3f();
            var normal = new Vector3f();
            for (int i = 0; i < bones.size(); i++) {
                for (var face : bones.get(i).faces()) {
                    matrices[i].transformDirection(face.normal(), normal).normalize();
                    for (int corner = 0; corner < 4; corner++) {
                        matrices[i].transformPosition(face.vertices()[corner], position);
                        float u = face.u() + ((corner == 1 || corner == 2) ? face.width() : 0);
                        float v = face.v() + (corner < 2 ? face.height() : 0);
                        vertices.addVertex(drawPose, position).setColor(-1).setUv(u, v)
                                .setOverlay(overlay).setLight(light).setNormal(drawPose, normal);
                    }
                }
            }
        });
        pose.popPose();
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
