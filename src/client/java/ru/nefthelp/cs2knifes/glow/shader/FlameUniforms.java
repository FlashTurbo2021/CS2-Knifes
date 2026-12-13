package ru.nefthelp.cs2knifes.glow.shader;

import java.nio.ByteBuffer;
import net.minecraft.client.renderer.DynamicGpuDataStorage.DynamicGpuData;

public record FlameUniforms(
        float time,
        float speed,
        float rise,
        float decay,
        float sway,
        float camShiftX,
        float camShiftY,
        float texColor,
        float sharpFlip,
        float scanPhase,
        float scanSpan
) implements DynamicGpuData {
    public FlameUniforms(float time, float speed, float rise, float decay, float sway,
                         float camShiftX, float camShiftY, float texColor, float sharpFlip) {
        this(time, speed, rise, decay, sway, camShiftX, camShiftY, texColor, sharpFlip, 0.0F, 0.0F);
    }

    @Override
    public void write(ByteBuffer byteBuffer) {
        byteBuffer.putFloat(this.time);
        byteBuffer.putFloat(this.speed);
        byteBuffer.putFloat(this.rise);
        byteBuffer.putFloat(this.decay);
        byteBuffer.putFloat(this.sway);
        byteBuffer.putFloat(this.camShiftX);
        byteBuffer.putFloat(this.camShiftY);
        byteBuffer.putFloat(this.texColor);
        byteBuffer.putFloat(this.sharpFlip);
        byteBuffer.putFloat(this.scanPhase);
        byteBuffer.putFloat(this.scanSpan);
        byteBuffer.putFloat(0.0F);
    }
}
