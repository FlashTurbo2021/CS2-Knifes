package ru.nefthelp.cs2knifes.glow.shader;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.DynamicGpuDataStorageMapped;

public final class FlameUniformStorage {
    private static DynamicGpuDataStorageMapped<FlameUniforms> storage;

    private FlameUniformStorage() {
    }

    public static void init() {
        if (storage == null) {
            storage = new DynamicGpuDataStorageMapped<>("Cs2Flame", 48, 128, 64);
        }
    }

    public static GpuBufferSlice write(FlameUniforms uniforms) {
        if (storage == null) {
            init();
        }
        return storage.writeData(uniforms);
    }

    public static void clear() {
        if (storage != null) {
            storage.endFrame();
        }
    }

    public static void close() {
        if (storage != null) {
            storage.close();
            storage = null;
        }
    }
}
