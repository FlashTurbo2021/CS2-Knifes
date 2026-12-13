package ru.nefthelp.cs2knifes.glow.shader;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlStateManager;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

import java.util.Optional;

public final class GlowPass {
    private static final ByteBufferBuilder QUAD_ALLOCATOR = new ByteBufferBuilder(256) {
        @Override
        public void close() {
            this.discard();
        }
    };

    private GlowPass() {
    }

    public static RenderStateGuard guardState() {
        return new RenderStateGuard();
    }

    private static float getTopV() {
        return GlStateSnapshot.isOpenGl() ? 1.0F : 0.0F;
    }

    private static float getNonGlFlag() {
        return GlStateSnapshot.isOpenGl() ? 0.0F : 1.0F;
    }

    public static void blitUnflipped(RenderPipeline pipeline, RenderTarget target, GpuTextureView source,
                                     GpuSampler sampler, float lineWidth) {
        blitQuad(pipeline, target, source, sampler, lineWidth, 1.0F);
    }

    public static void blit(RenderPipeline pipeline, RenderTarget target, GpuTextureView source,
                            GpuSampler sampler, float lineWidth) {
        blitQuad(pipeline, target, source, sampler, lineWidth, getTopV());
    }

    private static void blitQuad(RenderPipeline pipeline, RenderTarget target, GpuTextureView source,
                                 GpuSampler sampler, float lineWidth, float topV) {
        if (pipeline == null || target == null || source == null || sampler == null) return;
        try (ByteBufferBuilder allocator = QUAD_ALLOCATOR) {
            float bottomV = 1.0F - topV;
            BufferBuilder builder = new BufferBuilder(allocator, PrimitiveTopology.QUADS,
                    CustomVertexFormats.POSITION_TEX_LINE_WIDTH);
            builder.addVertex(-1.0F, 1.0F, 0.0F).setUv(0.0F, topV).setLineWidth(lineWidth);
            builder.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F, bottomV).setLineWidth(lineWidth);
            builder.addVertex(1.0F, -1.0F, 0.0F).setUv(1.0F, bottomV).setLineWidth(lineWidth);
            builder.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F, topV).setLineWidth(lineWidth);
            MeshData mesh = builder.build();
            if (mesh == null) return;
            drawFullscreenPipeline(pipeline, target, source, sampler, mesh, null);
        }
    }

    public static void drawGlowComposite(RenderPipeline pipeline, GpuTextureView target,
                                         GpuTextureView blurred, GpuTextureView sharp, GpuSampler sampler, int color) {
        drawColoredComposite(pipeline, target, blurred, sharp, sampler, color, null, "cs2_knifes glow composite");
    }

    private static void drawColoredComposite(RenderPipeline pipeline, GpuTextureView target,
                                             GpuTextureView blurred, GpuTextureView sharp, GpuSampler sampler,
                                             int color, GpuBufferSlice uniforms, String name) {
        if (pipeline == null || target == null || blurred == null || sharp == null || sampler == null) return;
        try (ByteBufferBuilder allocator = QUAD_ALLOCATOR) {
            BufferBuilder builder = new BufferBuilder(allocator, PrimitiveTopology.QUADS,
                    DefaultVertexFormat.POSITION_TEX_COLOR);
            builder.addVertex(-1.0F, 1.0F, 0.0F).setUv(0.0F, 1.0F).setColor(color);
            builder.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F, 0.0F).setColor(color);
            builder.addVertex(1.0F, -1.0F, 0.0F).setUv(1.0F, 0.0F).setColor(color);
            builder.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F, 1.0F).setColor(color);
            MeshData mesh = builder.build();
            if (mesh == null) return;

            GpuBuffer vertexBuffer = FrameBufferPool.createBuffer(() -> name + " vbo", mesh.vertexBuffer());
            AutoStorageIndexBuffer indexBuffer = RenderSystem.getSequentialBuffer(mesh.drawState().primitiveTopology());
            GpuBuffer indices = indexBuffer.getBuffer(mesh.drawState().indexCount());
            GlStateSnapshot snapshot = GlStateSnapshot.capture();
            try {
                try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                        .createRenderPass(() -> name, target, Optional.empty())) {
                    pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
                    pass.setUniform("Sampler0", blurred, sampler);
                    pass.setUniform("Sampler1", sharp, sampler);
                    if (uniforms != null) pass.setUniform("Cs2Flame", uniforms);
                    pass.setVertexBuffer(0, vertexBuffer.slice());
                    pass.setIndexBuffer(indices, indexBuffer.type());
                    pass.drawIndexed(mesh.drawState().indexCount(), 1, 0, 0, 0);
                }
                mesh.close();
            } finally {
                snapshot.restore();
            }
        }
    }

    public static void drawRimComposite(RenderPipeline pipeline, GpuTextureView target, GpuTextureView blurred,
                                        GpuTextureView sharp, GpuSampler sampler, int color, float time,
                                        float speed, float offsetX, float offsetY) {
        if (pipeline == null || target == null || blurred == null || sharp == null || sampler == null) return;
        try (ByteBufferBuilder allocator = QUAD_ALLOCATOR) {
            BufferBuilder builder = new BufferBuilder(allocator, PrimitiveTopology.QUADS,
                    DefaultVertexFormat.POSITION_TEX_COLOR);
            builder.addVertex(-1.0F, 1.0F, 0.0F).setUv(0.0F - offsetX, 1.0F - offsetY).setColor(color);
            builder.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F - offsetX, 0.0F - offsetY).setColor(color);
            builder.addVertex(1.0F, -1.0F, 0.0F).setUv(1.0F - offsetX, 0.0F - offsetY).setColor(color);
            builder.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F - offsetX, 1.0F - offsetY).setColor(color);
            MeshData mesh = builder.build();
            if (mesh == null) return;

            GpuBufferSlice uniforms = FlameUniformStorage.write(new FlameUniforms(
                    time, speed, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, getNonGlFlag()));
            GpuBuffer vertexBuffer = FrameBufferPool.createBuffer(() -> "cs2_knifes rim composite vbo", mesh.vertexBuffer());
            AutoStorageIndexBuffer indexBuffer = RenderSystem.getSequentialBuffer(mesh.drawState().primitiveTopology());
            GpuBuffer indices = indexBuffer.getBuffer(mesh.drawState().indexCount());
            GlStateSnapshot snapshot = GlStateSnapshot.capture();
            try {
                try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                        .createRenderPass(() -> "cs2_knifes rim composite", target, Optional.empty())) {
                    pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
                    pass.setUniform("Sampler0", blurred, sampler);
                    pass.setUniform("Sampler1", sharp, sampler);
                    pass.setUniform("Cs2Flame", uniforms);
                    pass.setVertexBuffer(0, vertexBuffer.slice());
                    pass.setIndexBuffer(indices, indexBuffer.type());
                    pass.drawIndexed(mesh.drawState().indexCount(), 1, 0, 0, 0);
                }
                mesh.close();
            } finally {
                snapshot.restore();
            }
        }
    }

    public static void drawFlameAdvect(RenderPipeline pipeline, RenderTarget target, GpuTextureView previous,
                                       GpuTextureView seed, GpuSampler sampler, float decay, float shiftX,
                                       float shiftY) {
        if (pipeline == null || target == null || previous == null || seed == null || sampler == null) return;
        try (ByteBufferBuilder allocator = QUAD_ALLOCATOR) {
            float topV = getTopV();
            float bottomV = 1.0F - topV;
            BufferBuilder builder = new BufferBuilder(allocator, PrimitiveTopology.QUADS,
                    CustomVertexFormats.POSITION_TEX_LINE_WIDTH);
            builder.addVertex(-1.0F, 1.0F, 0.0F).setUv(0.0F, topV).setLineWidth(0.0F);
            builder.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F, bottomV).setLineWidth(0.0F);
            builder.addVertex(1.0F, -1.0F, 0.0F).setUv(1.0F, bottomV).setLineWidth(0.0F);
            builder.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F, topV).setLineWidth(0.0F);
            MeshData mesh = builder.build();
            if (mesh == null) return;

            GpuBufferSlice uniforms = FlameUniformStorage.write(new FlameUniforms(
                    0.0F, 0.0F, 0.0F, decay, 0.0F, shiftX, shiftY, 0.0F, 0.0F));
            GpuBuffer vertexBuffer = FrameBufferPool.createBuffer(() -> "cs2_knifes flame advect vbo", mesh.vertexBuffer());
            AutoStorageIndexBuffer indexBuffer = RenderSystem.getSequentialBuffer(mesh.drawState().primitiveTopology());
            GpuBuffer indices = indexBuffer.getBuffer(mesh.drawState().indexCount());
            try (RenderStateGuard guard = guardState();
                 RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                         .createRenderPass(() -> "cs2_knifes flame advect",
                                 target.getColorTextureView(), Optional.empty())) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
                pass.setUniform("Sampler0", previous, sampler);
                pass.setUniform("Sampler1", seed, sampler);
                pass.setUniform("Cs2Flame", uniforms);
                pass.setVertexBuffer(0, vertexBuffer.slice());
                pass.setIndexBuffer(indices, indexBuffer.type());
                pass.drawIndexed(mesh.drawState().indexCount(), 1, 0, 0, 0);
                mesh.close();
            }
        }
    }

    public static void drawFlameComposite(RenderPipeline pipeline, GpuTextureView target, GpuTextureView field,
                                          GpuSampler sampler, int color, float time, float speed, float rise,
                                          float sway, float texColor) {
        if (pipeline == null || target == null || field == null || sampler == null) return;
        try (ByteBufferBuilder allocator = QUAD_ALLOCATOR) {
            BufferBuilder builder = new BufferBuilder(allocator, PrimitiveTopology.QUADS,
                    DefaultVertexFormat.POSITION_TEX_COLOR);
            builder.addVertex(-1.0F, 1.0F, 0.0F).setUv(0.0F, 1.0F).setColor(color);
            builder.addVertex(-1.0F, -1.0F, 0.0F).setUv(0.0F, 0.0F).setColor(color);
            builder.addVertex(1.0F, -1.0F, 0.0F).setUv(1.0F, 0.0F).setColor(color);
            builder.addVertex(1.0F, 1.0F, 0.0F).setUv(1.0F, 1.0F).setColor(color);
            MeshData mesh = builder.build();
            if (mesh == null) return;

            GpuBufferSlice uniforms = FlameUniformStorage.write(new FlameUniforms(
                    time, speed, rise, 0.0F, sway, 0.0F, 0.0F, texColor, 0.0F));
            GpuBuffer vertexBuffer = FrameBufferPool.createBuffer(() -> "cs2_knifes flame composite vbo", mesh.vertexBuffer());
            AutoStorageIndexBuffer indexBuffer = RenderSystem.getSequentialBuffer(mesh.drawState().primitiveTopology());
            GpuBuffer indices = indexBuffer.getBuffer(mesh.drawState().indexCount());
            GlStateSnapshot snapshot = GlStateSnapshot.capture();
            try {
                try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                        .createRenderPass(() -> "cs2_knifes flame composite", target, Optional.empty())) {
                    pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
                    pass.setUniform("Sampler0", field, sampler);
                    pass.setUniform("Cs2Flame", uniforms);
                    pass.setVertexBuffer(0, vertexBuffer.slice());
                    pass.setIndexBuffer(indices, indexBuffer.type());
                    pass.drawIndexed(mesh.drawState().indexCount(), 1, 0, 0, 0);
                }
                mesh.close();
            } finally {
                snapshot.restore();
            }
        }
    }

    private static void drawFullscreenPipeline(RenderPipeline pipeline, RenderTarget target, GpuTextureView source,
                                               GpuSampler sampler, MeshData mesh, GpuBufferSlice uniforms) {
        GpuBuffer vertexBuffer = FrameBufferPool.createBuffer(() -> "cs2_knifes fullscreen vbo", mesh.vertexBuffer());
        AutoStorageIndexBuffer indexBuffer = RenderSystem.getSequentialBuffer(mesh.drawState().primitiveTopology());
        GpuBuffer indices = indexBuffer.getBuffer(mesh.drawState().indexCount());
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "cs2_knifes fullscreen",
                target.getColorTextureView(),
                Optional.of(new Vector4f(0.0F, 0.0F, 0.0F, 0.0F)))) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
            pass.setUniform("Sampler0", source, sampler);
            if (uniforms != null) pass.setUniform("Cs2Flame", uniforms);
            pass.setVertexBuffer(0, vertexBuffer.slice());
            pass.setIndexBuffer(indices, indexBuffer.type());
            pass.drawIndexed(mesh.drawState().indexCount(), 1, 0, 0, 0);
        }
        mesh.close();
    }

    public static final class RenderStateGuard implements AutoCloseable {
        private final GlStateSnapshot state = GlStateSnapshot.capture();
        private final boolean openGl = GlStateSnapshot.isOpenGl();
        private final int[] scissorBox = new int[4];
        private final boolean scissorEnabled;

        RenderStateGuard() {
            if (!this.openGl) {
                this.scissorEnabled = false;
            } else {
                GL11.glGetIntegerv(3088, this.scissorBox);
                this.scissorEnabled = GL11.glIsEnabled(3089);
            }
        }

        @Override
        public void close() {
            this.state.restore();
            if (this.openGl) {
                GlStateManager._scissorBox(this.scissorBox[0], this.scissorBox[1], this.scissorBox[2], this.scissorBox[3]);
                if (this.scissorEnabled) {
                    GlStateManager._enableScissorTest();
                } else {
                    GlStateManager._disableScissorTest();
                }
            }
        }
    }
}
