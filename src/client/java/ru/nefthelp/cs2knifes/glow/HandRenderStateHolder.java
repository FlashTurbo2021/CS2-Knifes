package ru.nefthelp.cs2knifes.glow;

import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;

public final class HandRenderStateHolder {
    private static volatile float partialTicks;
    private static volatile PlayerRenderState playerState;
    private static volatile FirstPersonHandsAndItemsRenderState handsState;

    private HandRenderStateHolder() {
    }

    public static void capture(float ticks, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands) {
        partialTicks = ticks;
        playerState = player;
        handsState = hands;
    }

    public static float getPartialTicks() {
        return partialTicks;
    }

    public static PlayerRenderState getPlayerState() {
        return playerState;
    }

    public static FirstPersonHandsAndItemsRenderState getHandsState() {
        return handsState;
    }
}
