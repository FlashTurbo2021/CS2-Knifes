package ru.nefthelp.cs2knifes;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class KnifesClient implements ClientModInitializer {
    public static final String ID = "cs2_knifes";
    private static final Logger LOGGER = LoggerFactory.getLogger(ID);
    private static final long INSPECT_NANOS = 1_450_000_000L;
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("cs2-knifes.txt");
    private static Knife selected = Knife.FOLDING;
    private static long inspectUntil;
    private static ItemStack inspecting = ItemStack.EMPTY;

    @Override
    public void onInitializeClient() {
        try {
            if (Files.exists(CONFIG)) {
                selected = Knife.valueOf(Files.readString(CONFIG).strip());
            }
        } catch (IOException | IllegalArgumentException e) {
            LOGGER.warn("Could not read the selected knife", e);
        }

        var category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "controls"));
        var menu = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cs2_knifes.menu", InputConstants.KEY_K, category));
        var inspect = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.cs2_knifes.inspect", InputConstants.KEY_H, category));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.consumeClick()) {
                if (client.gui.screen() == null) {
                    client.gui.setScreen(new KnifeScreen());
                }
            }

            var player = client.player;
            if (player == null || client.gui.screen() != null || player.isSwinging() || player.isUsingItem()
                    || player.getMainHandItem() != inspecting) {
                inspectUntil = 0;
            }

            while (inspect.consumeClick()) {
                if (client.gui.screen() == null && player != null && !player.isSwinging() && !player.isUsingItem()
                        && hasKnife(player.getMainHandItem())) {
                    inspecting = player.getMainHandItem();
                    inspectUntil = System.nanoTime() + INSPECT_NANOS;
                }
            }
        });
    }

    public static Knife selected() {
        return selected;
    }

    public static boolean select(Knife knife) {
        try {
            Files.createDirectories(CONFIG.getParent());
            Files.writeString(CONFIG, knife.name() + "\n");
            selected = knife;
            inspectUntil = 0;
            return true;
        } catch (IOException e) {
            LOGGER.error("Could not save the selected knife", e);
            return false;
        }
    }

    public static boolean hasKnife(ItemStack stack) {
        return selected != Knife.VANILLA && stack.is(ItemTags.SWORDS);
    }

    public static Matrix4f inspectTransform(ItemStack stack, boolean leftHand) {
        var client = Minecraft.getInstance();
        if (stack != inspecting || client.player == null || stack != client.player.getMainHandItem()
                || client.player.isSwinging() || client.player.isUsingItem() || client.gui.screen() != null) {
            return null;
        }
        long remaining = inspectUntil - System.nanoTime();
        if (inspectUntil == 0 || remaining <= 0) {
            return null;
        }
        float time = 1 - (float) remaining / INSPECT_NANOS;
        float turn = time * time * (3 - 2 * time);
        float lift = (float) Math.sin(Math.PI * time);
        float side = leftHand ? -1 : 1;
        return new Matrix4f()
                .translate(-side * 0.18f * lift, 0.14f * lift, 0)
                .rotateZ(side * lift * 0.55f)
                .rotateY(side * turn * (float) (2 * Math.PI));
    }
}
