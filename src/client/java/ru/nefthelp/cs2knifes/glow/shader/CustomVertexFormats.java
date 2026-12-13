package ru.nefthelp.cs2knifes.glow.shader;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;

public final class CustomVertexFormats {
    private static final GpuFormat POSITION = GpuFormat.RGB32_FLOAT;
    private static final GpuFormat UV0 = GpuFormat.RG32_FLOAT;
    private static final GpuFormat LINE_WIDTH = GpuFormat.R32_FLOAT;

    public static final VertexFormat POSITION_TEX_LINE_WIDTH = VertexFormat.builder(0)
            .addAttribute("Position", POSITION)
            .addAttribute("UV0", UV0)
            .addAttribute("LineWidth", LINE_WIDTH)
            .build();

    private CustomVertexFormats() {
    }
}
