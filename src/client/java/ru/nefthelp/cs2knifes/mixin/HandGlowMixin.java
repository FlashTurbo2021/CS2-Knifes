package ru.nefthelp.cs2knifes.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.nefthelp.cs2knifes.glow.HandCaptureRenderer;
import ru.nefthelp.cs2knifes.glow.HandGlow;
import ru.nefthelp.cs2knifes.glow.HandRenderStateHolder;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandGlowMixin {
    @Inject(method = "submitHandsWithItems(FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V", at = @At("HEAD"))
    private void cs2Knifes$handGlow(float partialTicks, PoseStack pose, SubmitNodeCollector collector,
                                    PlayerRenderState playerState,
                                    FirstPersonHandsAndItemsRenderState hands, CallbackInfo callback) {
        HandRenderStateHolder.capture(partialTicks, playerState, hands);
        if (HandCaptureRenderer.isCapturing()) return;
        var player = Minecraft.getInstance().player;
        if (player == null || playerState.avatarRenderState == null) return;
        var renderer = (FirstPersonHandsAndItemsRenderer) (Object) this;
        int light = playerState.avatarRenderState.lightCoords;
        HandGlow.get().render(partialTicks, pose, renderer, player, light);
    }
}
