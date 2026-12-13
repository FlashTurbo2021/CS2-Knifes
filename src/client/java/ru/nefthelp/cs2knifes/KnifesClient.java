package ru.nefthelp.cs2knifes;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.mojang.math.Axis;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

public final class KnifesClient implements ClientModInitializer {
    public static final String ID = "cs2_knifes";
    private static final Logger LOGGER = LoggerFactory.getLogger(ID);
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("cs2-knifes.txt");
    private static final Path ARCHIVE = CONFIG.resolveSibling("cs2_knives_and_pitbikes.zip");
    private static final Set<String> LOADED_TEXTURES = new HashSet<>();
    private static List<KnifeArchive.Knife> knives = List.of(KnifeArchive.Knife.VANILLA);
    private static KnifeArchive.Knife selected = KnifeArchive.Knife.VANILLA;
    private static ItemStack inspecting = ItemStack.EMPTY;
    private static InteractionHand inspectHand;
    private static KnifeInspection inspection;
    private static boolean wasInspectDown;
    private static ItemStack attacking = ItemStack.EMPTY;
    private static InteractionHand attackHand;
    private static KnifeGeometry.Clip attackClip;
    private static long attackStarted;
    private static int nextAttack;
    private static int nextAnimation;
    private static int archiveGeneration;

    @Override
    public void onInitializeClient() {
        PictureInPictureRendererRegistry.register(context -> new KnifePreviewRenderer());
        try {
            knives = KnifeArchive.loadBundled();
        } catch (IOException error) {
            LOGGER.warn("Could not read the bundled knife assets", error);
        }
        if (Files.isRegularFile(ARCHIVE)) {
            try {
                knives = KnifeArchive.load(ARCHIVE);
            } catch (IOException error) {
                LOGGER.warn("Could not read the external knife archive", error);
            }
        }
        String preferred = "";
        try {
            if (Files.isRegularFile(CONFIG)) preferred = Files.readString(CONFIG).strip();
        } catch (IOException error) {
            LOGGER.warn("Could not read the knife selection", error);
        }
        String saved = preferred;
        selected = knives.stream().filter(knife -> knife.id().equals(saved)).findFirst()
                .orElseGet(() -> knives.stream().filter(knife -> knife.id().equals("cs2_wt_butterfly"))
                        .findFirst().orElse(knives.size() > 1 ? knives.get(1) : KnifeArchive.Knife.VANILLA));

        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "controls"));
        var menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cs2_knifes.menu", InputConstants.KEY_K, category));
        var inspect = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cs2_knifes.inspect", InputConstants.KEY_H, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) {
                if (client.gui.screen() == null) client.gui.setScreen(new KnifeScreen());
            }

            boolean clicked = false;
            while (inspect.consumeClick()) clicked = true;
            boolean down = inspect.isDown();
            boolean pressed = !wasInspectDown && (down || clicked);
            wasInspectDown = down;

            var player = client.player;
            if (player == null || client.gui.screen() != null || player.isUsingItem()) {
                clearAnimations();
                return;
            }

            long now = System.nanoTime();
            if (attackClip != null && (player.getItemInHand(attackHand) != attacking
                    || secondsSince(attackStarted) >= attackClip.duration())) attackClip = null;
            if (inspection != null) {
                if (player.getItemInHand(inspectHand) != inspecting || player.isSwinging()
                        || inspection.sample(now) >= inspection.clip.duration()) {
                    inspection = null;
                } else {
                    if (pressed) inspection.resume(now);
                    if (!down) inspection.release(now);
                    return;
                }
            }

            if (pressed && attackClip == null && !player.isSwinging()) {
                var hand = canRenderFirstPerson(player.getMainHandItem()) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                var stack = player.getItemInHand(hand);
                if (canRenderFirstPerson(stack)) {
                    var animations = selected.geometry().inspections();
                    if (!animations.isEmpty()) {
                        inspecting = stack;
                        inspectHand = hand;
                        inspection = new KnifeInspection(animations.get(Math.floorMod(nextAnimation++, animations.size())), now, down);
                    }
                }
            }
        });
    }

    static List<KnifeArchive.Knife> knives() {
        return knives;
    }

    static KnifeArchive.Knife selected() {
        return selected;
    }

    static void importArchive(Path input) throws IOException {
        var imported = KnifeArchive.load(input);
        Files.createDirectories(ARCHIVE.getParent());
        var staged = Files.createTempFile(ARCHIVE.getParent(), "cs2-knifes-", ".zip");
        try {
            Files.copy(input, staged, StandardCopyOption.REPLACE_EXISTING);
            Files.move(staged, ARCHIVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(staged);
        }
        var textures = Minecraft.getInstance().getTextureManager();
        for (var knife : knives) {
            if (LOADED_TEXTURES.remove(knife.id())) textures.release(knife.texture());
        }
        var current = selected.id();
        knives = imported;
        archiveGeneration++;
        selected = imported.stream().filter(knife -> knife.id().equals(current)).findFirst()
                .orElse(KnifeArchive.Knife.VANILLA);
        clearAnimations();
    }

    static boolean select(KnifeArchive.Knife knife) {
        try {
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, knife.id() + "\n");
            selected = knife;
            clearAnimations();
            return true;
        } catch (IOException error) {
            LOGGER.error("Could not save the selected knife", error);
            return false;
        }
    }

    public static boolean renderKnife(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, ItemOwner owner) {
        var knife = selected;
        if (!canRender(stack) || !loadTexture(knife)) return false;
        var transform = contextTransform(context, knife.geometry());
        var layer = state.newLayer();
        layer.setExtents(KnifeRenderer::extents);
        layer.setUsesBlockLight(true);
        layer.setLocalTransform(transform);
        layer.setupSpecialModel(KnifeRenderer.INSTANCE, new KnifeRenderer.Frame(knife, null, 0));
        state.appendModelIdentityElement(knife.id());
        state.appendModelIdentityElement(archiveGeneration);
        return true;
    }

    private static void clearAnimations() {
        inspection = null;
        attackClip = null;
    }

    public static void onSwing(LivingEntity entity, InteractionHand hand) {
        if (entity != Minecraft.getInstance().player) return;
        inspection = null;
        var stack = entity.getItemInHand(hand);
        if (!canRenderFirstPerson(stack)) return;
        var attacks = selected.geometry().attacks();
        if (attacks.isEmpty()) return;
        attacking = stack;
        attackHand = hand;
        attackClip = attacks.get(Math.floorMod(nextAttack++, attacks.size()));
        attackStarted = System.nanoTime();
    }

    public static boolean canRenderFirstPerson(ItemStack stack) {
        return canRender(stack) && selected.geometry().idle() != null && loadTexture(selected);
    }

    public static boolean hasAttackClips() {
        return !selected.geometry().attacks().isEmpty();
    }

    public static boolean hasHelperArm(ItemStack stack) {
        return canRenderFirstPerson(stack) && selected.geometry().leftArm() != null;
    }

    public static void renderFirstPerson(ItemStack stack, InteractionHand hand, HumanoidArm primary,
                                         boolean freeOtherHand, boolean showArms, PoseStack pose,
                                         SubmitNodeCollector collector, int light,
                                         BiConsumer<PoseStack, HumanoidArm> submitHand) {
        var knife = selected;
        var geometry = knife.geometry();
        KnifeGeometry.Clip clip = null;
        float elapsed = 0;
        if (attackClip != null && stack == attacking && hand == attackHand) {
            clip = attackClip;
            elapsed = secondsSince(attackStarted);
        } else if (inspection != null && stack == inspecting && hand == inspectHand) {
            clip = inspection.clip;
            elapsed = inspection.sample(System.nanoTime());
        }
        if (clip != null && elapsed >= clip.duration()) clip = null;
        var matrices = KnifeRenderer.boneMatrices(geometry, geometry.idle(), clip, elapsed);
        boolean rightHanded = primary == HumanoidArm.RIGHT;
        float side = rightHanded ? 1 : -1;
        pose.pushPose();
        // Keep Minecraft's equip motion and place the authored rig relative to the camera.
        pose.translate(side * -0.40f, 0.24f, 0.27f);
        pose.scale(-side * 0.045f, 0.045f, 0.045f);
        var view = geometry.viewOrigin();
        pose.translate(3.5f - view.x, 3.5f - view.y, -1 - view.z);
        KnifeRenderer.submitGeometry(knife, matrices, pose, collector, light, OverlayTexture.NO_OVERLAY, rightHanded);
        if (showArms) {
            var grip = geometry.rightArm();
            if (grip != null) {
                var center = grip.center();
                if (geometry.ringGrip() != null) center = ringGripCenter(geometry, matrices, grip);
                submitRigHand(pose, matrices[grip.bone()], grip, center, primary, submitHand);
            }
            var helper = geometry.leftArm();
            if (freeOtherHand && helper != null) {
                submitRigHand(pose, matrices[helper.bone()], helper, helper.center(), primary.getOpposite(), submitHand);
            }
        }
        pose.popPose();
    }

    private static Vector3f ringGripCenter(KnifeGeometry geometry, Matrix4f[] matrices, KnifeGeometry.ArmAnchor hand) {
        var guide = geometry.ringGrip();
        var toHand = new Matrix4f(matrices[hand.bone()]).invert();
        var ring = matrices[guide.ring()].transformPosition(geometry.bones().get(guide.ring()).pivot(), new Vector3f());
        var blade = matrices[guide.blade()].transformPosition(geometry.bones().get(guide.blade()).pivot(), new Vector3f());
        toHand.transformPosition(ring);
        toHand.transformPosition(blade);
        // Keep the edge of the block-shaped palm at the ring, on the side away from the blade.
        float clearance = Math.clamp((blade.x - ring.x) * 2, -hand.size().x * 0.55f, hand.size().x * 0.55f);
        var center = new Vector3f(hand.center());
        center.x = ring.x - clearance;
        return center;
    }

    private static void submitRigHand(PoseStack pose, Matrix4f transform, KnifeGeometry.ArmAnchor anchor,
                                      Vector3f center, HumanoidArm arm, BiConsumer<PoseStack, HumanoidArm> submitHand) {
        pose.pushPose();
        pose.mulPose(transform);
        // Extend the forearm toward the camera while keeping the grip at the authored end of the cube.
        float forearmLength = 1.45f;
        var size = anchor.size();
        pose.translate(center.x, center.y - (forearmLength - 1) * size.y / 2, center.z);
        pose.rotateDegrees(Axis.YP, 180);
        pose.scale(4 * size.x, 4 / 3f * size.y * forearmLength, 4 * size.z);
        pose.translate(arm == HumanoidArm.RIGHT ? 6 / 16f : -6 / 16f, -6 / 16f, 0);
        submitHand.accept(pose, arm);
        pose.popPose();
    }

    private static boolean canRender(ItemStack stack) {
        return selected.geometry() != null && stack != KnifeScreen.VANILLA_PREVIEW
                && stack.is(ItemTags.SWORDS) && isVanillaSwordModel(stack);
    }

    private static boolean isVanillaSwordModel(ItemStack stack) {
        var model = stack.get(net.minecraft.core.component.DataComponents.ITEM_MODEL);
        return model != null && model.getNamespace().equals("minecraft");
    }

    static boolean loadTexture(KnifeArchive.Knife knife) {
        if (LOADED_TEXTURES.contains(knife.id())) return true;
        try {
            var image = NativeImage.read(knife.png());
            var texture = new DynamicTexture(knife::id, image);
            Minecraft.getInstance().getTextureManager().register(knife.texture(), texture);
            LOADED_TEXTURES.add(knife.id());
            return true;
        } catch (IOException error) {
            LOGGER.warn("Could not load knife texture {}", knife.id(), error);
            return false;
        }
    }

    static float secondsSince(long start) {
        return (System.nanoTime() - start) / 1_000_000_000f;
    }

    private static Matrix4f contextTransform(ItemDisplayContext context, KnifeGeometry geometry) {
        var result = new Matrix4f();
        float side = context.leftHand() ? -1 : 1;
        switch (context) {
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> result
                    .translate(side * 0.08f, 0.18f, 0.08f).rotateY(-side * 0.68f).rotateZ(side * 0.33f).scale(1.05f);
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> result
                    .translate(0, 0.22f, 0.03f).rotateY(-side * 1.57f).rotateZ(side * 0.95f).scale(0.75f);
            case GUI -> result.rotateZ(-0.72f).rotateY(geometry.lengthAlongX() ? 0.32f : 1.21f);
            case GROUND -> result.translate(0, 0.13f, 0).scale(0.55f);
            default -> { }
        }
        if (geometry.lengthAlongX()) return result.rotateZ(1.57f);
        return result.rotateX(1.57f);
    }
}
