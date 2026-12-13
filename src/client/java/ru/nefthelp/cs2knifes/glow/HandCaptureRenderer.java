package ru.nefthelp.cs2knifes.glow;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import org.joml.Vector4f;
import ru.nefthelp.cs2knifes.glow.shader.GlStateSnapshot;

import java.util.Optional;
import java.util.OptionalDouble;

public final class HandCaptureRenderer {
    private static volatile boolean capturing;
    private static volatile InteractionHand captureHand;
    private static volatile float captureProgress = -1.0F;

    private HandCaptureRenderer() {
    }

    public static boolean isCapturing() {
        return capturing;
    }

    public static InteractionHand getCaptureHand() {
        return captureHand;
    }

    public static float getCaptureProgress() {
        return captureProgress;
    }

    public static void renderHands(TextureTarget target, PoseStack pose, float partialTicks,
                                   FirstPersonHandsAndItemsRenderer renderer, LocalPlayer player, int light) {
        renderHandsWith(target, pose, partialTicks, renderer, player, light, null, -1.0F);
    }

    public static void renderHandsMainOnly(TextureTarget target, PoseStack pose, float partialTicks,
                                           FirstPersonHandsAndItemsRenderer renderer, LocalPlayer player,
                                           int light, boolean mainOnly, float progress) {
        renderHandsWith(target, pose, partialTicks, renderer, player, light,
                mainOnly ? InteractionHand.MAIN_HAND : null, progress);
    }

    public static void renderHandsWith(TextureTarget target, PoseStack pose, float partialTicks,
                                       FirstPersonHandsAndItemsRenderer renderer, LocalPlayer player, int light,
                                       InteractionHand hand, float progress) {
        PlayerRenderState playerState = HandRenderStateHolder.getPlayerState();
        FirstPersonHandsAndItemsRenderState handsState = HandRenderStateHolder.getHandsState();
        if (renderer == null || player == null || playerState == null || handsState == null) return;

        Minecraft client = Minecraft.getInstance();
        FeatureRenderDispatcher dispatcher = client.gameRenderer.featureRenderDispatcher();
        GlStateSnapshot snapshot = GlStateSnapshot.capture();
        // Reversed-Z: the near plane is 1.0, so the depth buffer has to be cleared to the far plane.
        RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(
                target.getColorTexture(), new Vector4f(0.0F, 0.0F, 0.0F, 0.0F), target.getDepthTexture(), 0.0);
        capturing = true;
        captureHand = hand;
        captureProgress = progress;
        try {
            SubmitNodeStorage storage = new SubmitNodeStorage();
            // Vanilla rotates the pose stack in place; capture from a copy so the real hand keeps its transform.
            PoseStack captureStack = new PoseStack();
            captureStack.last().set(pose.last());
            renderer.submitHandsWithItems(partialTicks, captureStack, storage, playerState, handsState);

            try (FeatureRenderDispatcher.PreparedFrame frame = dispatcher.prepareFrame(storage)) {
                if (!frame.isEmpty()) {
                    try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                            () -> "cs2_knifes hand capture",
                            target.getColorTextureView(),
                            Optional.empty(),
                            target.getDepthTextureView(),
                            OptionalDouble.empty())) {
                        RenderSystem.bindDefaultUniforms(pass);
                        FeatureRenderDispatcher.renderAllFeatures(pass, frame);
                    }
                }
            }
        } finally {
            capturing = false;
            captureHand = null;
            captureProgress = -1.0F;
            snapshot.restore();
        }
    }
}
