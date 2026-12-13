package ru.nefthelp.cs2knifes.glow.shader;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;

public final class PingPongBlurTarget {
    private final String name;
    private TextureTarget primary;
    private TextureTarget secondary;

    public PingPongBlurTarget(String name) {
        this.name = name;
    }

    public void resize(int width, int height) {
        int safeWidth = Math.max(1, width);
        int safeHeight = Math.max(1, height);
        this.primary = ensureSize(this.primary, this.name + "_a", safeWidth, safeHeight);
        this.secondary = ensureSize(this.secondary, this.name + "_b", safeWidth, safeHeight);
    }

    public TextureTarget getFramebuffer() {
        return this.primary;
    }

    public GpuTextureView getColorView() {
        return this.primary.getColorTextureView();
    }

    public void blur(GpuTextureView source, float horizontal, float vertical, GpuSampler sampler) {
        GlowPass.blit(GlowPipelines.GLOW_BLUR, this.secondary, source, sampler, horizontal);
        GlowPass.blit(GlowPipelines.GLOW_BLUR, this.primary, this.secondary.getColorTextureView(), sampler, -vertical);
    }

    public void close() {
        if (this.primary != null) {
            this.primary.destroyBuffers();
        }
        if (this.secondary != null) {
            this.secondary.destroyBuffers();
        }
        this.primary = null;
        this.secondary = null;
    }

    private static TextureTarget ensureSize(TextureTarget target, String name, int width, int height) {
        if (target == null) {
            return new TextureTarget(name, width, height, GpuFormat.RGBA8_UNORM, null);
        }
        if (target.width != width || target.height != height) {
            target.resize(width, height);
        }
        return target;
    }
}
