package ru.nefthelp.cs2knifes.glow;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.util.Mth;
import org.joml.Vector4f;
import ru.nefthelp.cs2knifes.glow.shader.GlowPass;
import ru.nefthelp.cs2knifes.glow.shader.GlowPipelines;
import ru.nefthelp.cs2knifes.glow.shader.PingPongBlurTarget;

public enum GlowRenderer {
    INSTANCE;

    private static final long START_TIME = System.nanoTime();
    private TextureTarget captureTarget;
    private GpuTextureView maskView;
    private final PingPongBlurTarget blur = new PingPongBlurTarget("cs2_knifes_glow_blur");
    private TextureTarget flameTargetA;
    private TextureTarget flameTargetB;
    private long lastFlameTime;
    private float lastYaw;
    private float lastPitch;
    private float yawVelocity;
    private float pitchVelocity;
    private boolean hasLastRotation;
    private float motionAmount;
    private float motionVelocity;
    private long lastGhostTime;
    private static final int SWING_HISTORY_SIZE = 160;
    private final float[] swingHistory = new float[SWING_HISTORY_SIZE];
    private final long[] swingTimes = new long[SWING_HISTORY_SIZE];
    private int swingIndex = -1;
    private TextureTarget ghostTarget;

    public void renderHandGlow(PoseStack pose, float partialTicks, FirstPersonHandsAndItemsRenderer renderer,
                               LocalPlayer player, int light, int color, float radius) {
        if (player == null || color >>> 24 == 0) return;
        prepareCapture();
        HandCaptureRenderer.renderHands(captureTarget, pose, partialTicks, renderer, player, light);
        maskView = captureTarget.getColorTextureView();
        renderGlow(color, radius);
    }

    public void renderHandFlame(PoseStack pose, float partialTicks, FirstPersonHandsAndItemsRenderer renderer,
                                LocalPlayer player, int light, int color, float radius, float intensity,
                                float flameHeight, float flameTrail, boolean textureColor) {
        if (player == null || color >>> 24 == 0) return;
        prepareCapture();
        prepareFlameTargets();
        HandCaptureRenderer.renderHands(captureTarget, pose, partialTicks, renderer, player, light);
        maskView = captureTarget.getColorTextureView();
        blurMask(GlowPipelines.FLAME_MASK, radius);

        long now = System.nanoTime();
        float frame = lastFlameTime == 0L ? 0.0F : (float) (now - lastFlameTime) / 1.0E9F;
        boolean reset = frame > 0.2F;
        if (reset) {
            clearFlameTargets();
            frame = 0.0F;
        }

        float step = Math.min(frame, 0.1F);
        lastFlameTime = now;
        float damping = Mth.lerp(flameTrail, 12.0F, 2.0F);
        float decay = (float) Math.exp(-damping * step);
        float rotationGain = Mth.lerp(flameTrail, 8.0E-4F, 0.003F);
        float rotationLimit = Mth.lerp(flameTrail, 0.006F, 0.015F);
        Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
        float yaw = camera.yRot();
        float pitch = camera.xRot();
        if (reset) {
            yawVelocity = 0.0F;
            pitchVelocity = 0.0F;
        }

        float shiftX = 0.0F;
        float shiftY = 0.0F;
        if (hasLastRotation && !reset && step > 1.0E-4F) {
            float yawRate = Mth.wrapDegrees(yaw - lastYaw) / step;
            float pitchRate = Mth.wrapDegrees(pitch - lastPitch) / step;
            float blend = 1.0F - (float) Math.exp(-step / 0.06F);
            yawVelocity = Mth.lerp(blend, yawVelocity, yawRate);
            pitchVelocity = Mth.lerp(blend, pitchVelocity, pitchRate);
            shiftX = Mth.clamp(yawVelocity * rotationGain * step, -rotationLimit, rotationLimit);
            shiftY = Mth.clamp(-pitchVelocity * rotationGain * step, -rotationLimit, rotationLimit);
        }

        lastYaw = yaw;
        lastPitch = pitch;
        hasLastRotation = true;
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GlowPass.drawFlameAdvect(GlowPipelines.FLAME_ADVECT, flameTargetB, flameTargetA.getColorTextureView(),
                blur.getColorView(), sampler, decay, shiftX, shiftY);
        TextureTarget previous = flameTargetB;
        flameTargetB = flameTargetA;
        flameTargetA = previous;
        float time = (float) (now - START_TIME) / 1.0E9F;
        compositeFlame(previous, color, time, intensity, flameHeight, flameTrail, textureColor);
    }

    public void renderHandRim(PoseStack pose, float partialTicks, FirstPersonHandsAndItemsRenderer renderer,
                              LocalPlayer player, int light, int color, float radius) {
        if (player == null || color >>> 24 == 0) return;
        prepareCapture();
        HandCaptureRenderer.renderHands(captureTarget, pose, partialTicks, renderer, player, light);
        maskView = captureTarget.getColorTextureView();
        blurMask(GlowPipelines.GLOW_MASK, radius);
        float time = (float) (System.nanoTime() - START_TIME) / 1.0E9F;
        compositeRim(blur.getFramebuffer(), color, time, 0.0F, 0.0F);
    }

    public void renderHandGhost(PoseStack pose, float partialTicks, FirstPersonHandsAndItemsRenderer renderer,
                                LocalPlayer player, int light, int color, float radius, boolean spring,
                                boolean hitDelay, float hitDelayTime) {
        if (player == null || color >>> 24 == 0) return;
        long now = System.nanoTime();
        float time = (float) (now - START_TIME) / 1.0E9F;
        prepareCapture();
        HandCaptureRenderer.renderHandsMainOnly(captureTarget, pose, partialTicks, renderer, player, light,
                true, -1.0F);
        maskView = captureTarget.getColorTextureView();
        blurMask(GlowPipelines.GLOW_MASK, radius);
        compositeRim(blur.getFramebuffer(), color, time, 0.0F, 0.0F);

        float motion = 0.0F;
        if (spring) {
            float frame = lastGhostTime == 0L ? 0.0F : (float) (now - lastGhostTime) / 1.0E9F;
            float step = Math.min(frame, 0.1F);
            lastGhostTime = now;
            float speed = (float) player.getDeltaMovement().horizontalDistance();
            float target = Math.min(speed / 0.13F, 1.0F);
            motionVelocity = motionVelocity + (target - motionAmount) * 24.0F * step;
            motionVelocity = motionVelocity - motionVelocity * 7.0F * step;
            motionAmount = motionAmount + motionVelocity * step;
            motion = Mth.clamp(motionAmount, 0.0F, 1.5F);
        }

        float swing = 0.0F;
        if (hitDelay) {
            recordSwing(now, player.getSwingAnimation(partialTicks));
            swing = getSwingAt(now - (long) (hitDelayTime * 1.0E9F));
        }

        float springAmount = Math.min(motion, 1.0F);
        float swingPulse = Mth.sin(Mth.clamp(swing, 0.0F, 1.0F) * (float) Math.PI);
        float strength = Math.max(springAmount, swingPulse);
        if (strength < 0.02F) return;

        prepareGhostTarget();
        HandCaptureRenderer.renderHandsMainOnly(ghostTarget, pose, partialTicks, renderer, player, light,
                true, hitDelay ? swing : -1.0F);
        maskView = ghostTarget.getColorTextureView();
        blurMask(GlowPipelines.GLOW_MASK, radius);
        int ghostColor = swingPulse > 0.0F
                ? GlowColor.interpolate(color, GlowColor.WHITE, swingPulse * swingPulse * 0.65F) : color;
        compositeRimOffset(blur.getFramebuffer(), GlowColor.multiplyAlpha(ghostColor, strength), time,
                -motion * 0.012F, motion * 0.032F);
    }

    private void prepareCapture() {
        Window window = Minecraft.getInstance().getWindow();
        int width = Math.max(1, window.getWidth());
        int height = Math.max(1, window.getHeight());
        captureTarget = ensureTarget(captureTarget, "cs2_knifes_glow_capture", width, height, true);
        blur.resize(width / 2, height / 2);
    }

    private void recordSwing(long now, float progress) {
        swingIndex = (swingIndex + 1) % SWING_HISTORY_SIZE;
        swingHistory[swingIndex] = progress;
        swingTimes[swingIndex] = now;
    }

    private float getSwingAt(long when) {
        if (swingIndex < 0) return 0.0F;
        float value = swingHistory[swingIndex];
        for (int i = 0; i < SWING_HISTORY_SIZE; i++) {
            int index = ((swingIndex - i) % SWING_HISTORY_SIZE + SWING_HISTORY_SIZE) % SWING_HISTORY_SIZE;
            if (swingTimes[index] == 0L) return value;
            value = swingHistory[index];
            if (swingTimes[index] <= when) return value;
        }
        return value;
    }

    private void prepareGhostTarget() {
        Window window = Minecraft.getInstance().getWindow();
        int width = Math.max(1, window.getWidth());
        int height = Math.max(1, window.getHeight());
        ghostTarget = ensureTarget(ghostTarget, "cs2_knifes_glow_ghost", width, height, true);
    }

    private void renderGlow(int color, float radius) {
        blurMask(GlowPipelines.GLOW_MASK, radius);
        compositeGlow(blur.getFramebuffer(), color);
    }

    private void blurMask(com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline, float radius) {
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        float half = radius / 2.0F;
        try (GlowPass.RenderStateGuard guard = GlowPass.guardState()) {
            GlowPass.blitUnflipped(pipeline, blur.getFramebuffer(), maskView, sampler, half);
            blur.blur(blur.getColorView(), half, half, sampler);
        }
    }

    private void prepareFlameTargets() {
        Window window = Minecraft.getInstance().getWindow();
        int width = Math.max(1, window.getWidth() / 2);
        int height = Math.max(1, window.getHeight() / 2);
        flameTargetA = ensureClearedTarget(flameTargetA, "cs2_knifes_flame_a", width, height);
        flameTargetB = ensureClearedTarget(flameTargetB, "cs2_knifes_flame_b", width, height);
    }

    private static TextureTarget ensureClearedTarget(TextureTarget target, String name, int width, int height) {
        boolean cleared = false;
        if (target == null) {
            target = new TextureTarget(name, width, height, GpuFormat.RGBA8_UNORM, null);
            cleared = true;
        } else if (target.width != width || target.height != height) {
            target.resize(width, height);
            cleared = true;
        }
        if (cleared) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(
                    target.getColorTexture(), new Vector4f(0, 0, 0, 0));
        }
        return target;
    }

    private void clearFlameTargets() {
        if (flameTargetA != null) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(
                    flameTargetA.getColorTexture(), new Vector4f(0, 0, 0, 0));
        }
        if (flameTargetB != null) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(
                    flameTargetB.getColorTexture(), new Vector4f(0, 0, 0, 0));
        }
    }

    private void compositeFlame(TextureTarget field, int color, float time, float speed, float rise,
                                float sway, boolean textureColor) {
        RenderTarget framebuffer = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (framebuffer == null) return;
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GlowPass.drawFlameComposite(GlowPipelines.FLAME_COMPOSITE, framebuffer.getColorTextureView(),
                field.getColorTextureView(), sampler, color, time, speed, rise, sway, textureColor ? 1.0F : 0.0F);
    }

    private void compositeGlow(TextureTarget field, int color) {
        RenderTarget framebuffer = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (framebuffer == null) return;
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GlowPass.drawGlowComposite(GlowPipelines.GLOW_COMPOSITE, framebuffer.getColorTextureView(),
                field.getColorTextureView(), maskView, sampler, color);
    }

    private void compositeRim(TextureTarget field, int color, float time, float trailX, float trailY) {
        RenderTarget framebuffer = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (framebuffer == null) return;
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GlowPass.drawRimComposite(GlowPipelines.GLOW_RIM_COMPOSITE, framebuffer.getColorTextureView(),
                field.getColorTextureView(), maskView, sampler, color, time, 1.0F, trailX, trailY);
    }

    private void compositeRimOffset(TextureTarget field, int color, float time, float offsetX, float offsetY) {
        RenderTarget framebuffer = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        if (framebuffer == null) return;
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        GlowPass.drawRimComposite(GlowPipelines.GLOW_RIM_COMPOSITE, framebuffer.getColorTextureView(),
                field.getColorTextureView(), maskView, sampler, color, time, 1.0F, offsetX, offsetY);
    }

    public void reset() {
        deleteTarget(captureTarget);
        captureTarget = null;
        deleteTarget(ghostTarget);
        ghostTarget = null;
        blur.close();
        deleteTarget(flameTargetA);
        deleteTarget(flameTargetB);
        flameTargetA = null;
        flameTargetB = null;
        lastFlameTime = 0L;
        hasLastRotation = false;
        yawVelocity = 0.0F;
        pitchVelocity = 0.0F;
    }

    private static TextureTarget ensureTarget(TextureTarget target, String name, int width, int height, boolean depth) {
        if (target == null) {
            return new TextureTarget(name, width, height, GpuFormat.RGBA8_UNORM, depth ? GpuFormat.D32_FLOAT : null);
        }
        if (target.width != width || target.height != height) {
            target.resize(width, height);
        }
        return target;
    }

    private static void deleteTarget(TextureTarget target) {
        if (target != null) {
            target.destroyBuffers();
        }
    }
}
