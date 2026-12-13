package ru.nefthelp.cs2knifes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.nefthelp.cs2knifes.KnifesClient;

@Mixin(Minecraft.class)
abstract class AttackInputMixin {
    @WrapOperation(method = {"startAttack", "continueAttack"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z"))
    private boolean cs2Knifes$attackSwing(LocalPlayer player, InteractionHand hand, SwingAnimation animation,
                                          boolean broadcast, Operation<Boolean> original) {
        boolean swung = original.call(player, hand, animation, broadcast);
        if (swung) KnifesClient.onAttack(player.getItemInHand(hand), hand);
        return swung;
    }
}
