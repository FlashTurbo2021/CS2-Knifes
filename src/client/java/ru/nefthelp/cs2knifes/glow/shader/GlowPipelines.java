package ru.nefthelp.cs2knifes.glow.shader;

import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import ru.nefthelp.cs2knifes.mixin.RenderPipelinesInvoker;

public final class GlowPipelines {
    private static final String NAMESPACE = "cs2_knifes";

    public static final RenderPipeline GLOW_MASK = register(
            RenderPipeline.builder()
                    .withLocation(id("pipeline/glow_mask"))
                    .withVertexShader(id("core/fullscreen/pass"))
                    .withFragmentShader(id("core/glow/mask"))
                    .withBindGroupLayout(BindGroupLayout.builder()
                            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
                            .build())
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .withCull(false)
                    .withVertexBinding(0, CustomVertexFormats.POSITION_TEX_LINE_WIDTH)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GLOW_BLUR = register(
            RenderPipeline.builder()
                    .withLocation(id("pipeline/glow_blur"))
                    .withVertexShader(id("core/fullscreen/pass"))
                    .withFragmentShader(id("core/glow/blur"))
                    .withBindGroupLayout(BindGroupLayout.builder()
                            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
                            .build())
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .withCull(false)
                    .withVertexBinding(0, CustomVertexFormats.POSITION_TEX_LINE_WIDTH)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GLOW_COMPOSITE = register(
            RenderPipeline.builder()
                    .withLocation(id("pipeline/glow_composite"))
                    .withVertexShader(id("core/glow/composite"))
                    .withFragmentShader(id("core/glow/composite"))
                    .withBindGroupLayout(BindGroupLayout.builder()
                            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
                            .withUniform("Sampler1", UniformType.COMBINED_IMAGE_SAMPLER)
                            .build())
                    .withColorTargetState(new ColorTargetState(new BlendFunction(
                            BlendFactor.SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ZERO)))
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline GLOW_RIM_COMPOSITE = register(
            RenderPipeline.builder()
                    .withLocation(id("pipeline/glow_rim_composite"))
                    .withVertexShader(id("core/glow/composite"))
                    .withFragmentShader(id("core/glow/rim_composite"))
                    .withBindGroupLayout(BindGroupLayout.builder()
                            .withUniform("Cs2Flame", UniformType.UNIFORM_BUFFER)
                            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
                            .withUniform("Sampler1", UniformType.COMBINED_IMAGE_SAMPLER)
                            .build())
                    .withColorTargetState(new ColorTargetState(new BlendFunction(
                            BlendFactor.SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ZERO)))
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline FLAME_MASK = register(
            RenderPipeline.builder()
                    .withLocation(id("pipeline/flame_mask"))
                    .withVertexShader(id("core/fullscreen/pass"))
                    .withFragmentShader(id("core/flame/mask"))
                    .withBindGroupLayout(BindGroupLayout.builder()
                            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
                            .build())
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .withCull(false)
                    .withVertexBinding(0, CustomVertexFormats.POSITION_TEX_LINE_WIDTH)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline FLAME_ADVECT = register(
            RenderPipeline.builder()
                    .withLocation(id("pipeline/flame_advect"))
                    .withVertexShader(id("core/fullscreen/pass"))
                    .withFragmentShader(id("core/flame/advect"))
                    .withBindGroupLayout(BindGroupLayout.builder()
                            .withUniform("Cs2Flame", UniformType.UNIFORM_BUFFER)
                            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
                            .withUniform("Sampler1", UniformType.COMBINED_IMAGE_SAMPLER)
                            .build())
                    .withColorTargetState(ColorTargetState.DEFAULT)
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .withCull(false)
                    .withVertexBinding(0, CustomVertexFormats.POSITION_TEX_LINE_WIDTH)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );
    public static final RenderPipeline FLAME_COMPOSITE = register(
            RenderPipeline.builder()
                    .withLocation(id("pipeline/flame_composite"))
                    .withVertexShader(id("core/glow/composite"))
                    .withFragmentShader(id("core/flame/composite"))
                    .withBindGroupLayout(BindGroupLayout.builder()
                            .withUniform("Cs2Flame", UniformType.UNIFORM_BUFFER)
                            .withUniform("Sampler0", UniformType.COMBINED_IMAGE_SAMPLER)
                            .build())
                    .withColorTargetState(new ColorTargetState(new BlendFunction(
                            BlendFactor.SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE, BlendFactor.ZERO)))
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .withCull(false)
                    .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX_COLOR)
                    .withPrimitiveTopology(PrimitiveTopology.QUADS)
                    .build()
    );

    private GlowPipelines() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NAMESPACE, path);
    }

    private static RenderPipeline register(RenderPipeline pipeline) {
        return RenderPipelinesInvoker.cs2Knifes$register(pipeline);
    }
}
