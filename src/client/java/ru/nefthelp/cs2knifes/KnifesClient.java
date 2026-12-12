package ru.nefthelp.cs2knifes;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.PictureInPictureRendererRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class KnifesClient implements ClientModInitializer {
    public static final String ID = "cs2_knifes";
    private static final Logger LOGGER = LoggerFactory.getLogger(ID);
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("cs2-knifes.txt");
    private static final Path ARCHIVE = CONFIG.resolveSibling("cs2_knives_and_pitbikes.zip");
    private static final Set<String> LOADED_TEXTURES = new HashSet<>();
    private static List<KnifeArchive.Knife> knives = List.of(KnifeArchive.Knife.VANILLA);
    private static KnifeArchive.Knife selected = KnifeArchive.Knife.VANILLA;
    private static ItemStack inspecting = ItemStack.EMPTY;
    private static KnifeGeometry.Clip inspectClip;
    private static long inspectStarted;
    private static int nextAnimation;
    private static int archiveGeneration;

    @Override
    public void onInitializeClient() {
        PictureInPictureRendererRegistry.register(context -> new KnifePreviewRenderer());
        try {
            if (Files.isRegularFile(ARCHIVE)) {
                knives = KnifeArchive.load(ARCHIVE);
                var preferred = Files.isRegularFile(CONFIG) ? Files.readString(CONFIG).strip() : "";
                selected = knives.stream().filter(knife -> knife.id().equals(preferred)).findFirst()
                        .orElseGet(() -> knives.stream().filter(knife -> knife.id().equals("cs2_wt_butterfly"))
                                .findFirst().orElse(knives.get(1)));
                if (preferred.equalsIgnoreCase("vanilla")) selected = KnifeArchive.Knife.VANILLA;
            }
        } catch (IOException error) {
            LOGGER.warn("Could not read the knife archive or selection", error);
        }

        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "controls"));
        var menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cs2_knifes.menu", InputConstants.KEY_K, category));
        var inspect = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cs2_knifes.inspect", InputConstants.KEY_H, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) {
                if (client.gui.screen() == null) client.gui.setScreen(new KnifeScreen());
            }

            var player = client.player;
            if (player == null || client.gui.screen() != null || player.isSwinging() || player.isUsingItem()
                    || player.getMainHandItem() != inspecting) {
                inspectClip = null;
            }

            while (inspect.consumeClick()) {
                if (client.gui.screen() == null && player != null && !player.isSwinging() && !player.isUsingItem()
                        && selected.geometry() != null && player.getMainHandItem().is(ItemTags.SWORDS)) {
                    var animations = selected.geometry().inspections();
                    if (!animations.isEmpty()) {
                        inspecting = player.getMainHandItem();
                        inspectClip = animations.get(Math.floorMod(nextAnimation++, animations.size()));
                        inspectStarted = System.nanoTime();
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
        inspectClip = null;
    }

    static boolean select(KnifeArchive.Knife knife) {
        try {
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, knife.id() + "\n");
            selected = knife;
            inspectClip = null;
            return true;
        } catch (IOException error) {
            LOGGER.error("Could not save the selected knife", error);
            return false;
        }
    }

    public static boolean renderKnife(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context, ItemOwner owner) {
        var game = Minecraft.getInstance();
        var knife = selected;
        if (knife.geometry() == null || stack == KnifeScreen.VANILLA_PREVIEW || !stack.is(ItemTags.SWORDS) || !isVanillaSwordModel(stack)) return false;
        if (!loadTexture(knife)) return false;

        var transform = contextTransform(context, knife.geometry());
        KnifeGeometry.Clip clip = null;
        float elapsed = 0;
        boolean inHand = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        if (inHand && owner == game.player && stack == inspecting && inspectClip != null) {
            elapsed = secondsSince(inspectStarted);
            if (elapsed < inspectClip.duration()) clip = inspectClip;
        }

        var layer = state.newLayer();
        layer.setExtents(KnifeRenderer::extents);
        layer.setUsesBlockLight(true);
        layer.setLocalTransform(transform);
        layer.setupSpecialModel(KnifeRenderer.INSTANCE, new KnifeRenderer.Frame(knife, clip, elapsed));
        state.appendModelIdentityElement(knife.id());
        state.appendModelIdentityElement(archiveGeneration);
        return true;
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
