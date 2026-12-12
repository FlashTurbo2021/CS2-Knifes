package ru.nefthelp.cs2knifes.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.nefthelp.cs2knifes.KnifesClient;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsMixin {
    @Invoker("renderPlayerHand")
    abstract void cs2Knifes$renderPlayerHand(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm,
                                            PlayerRenderState player);

    @Inject(method = "submitArmWithItem", at = @At(value = "INVOKE", ordinal = 1, target =
            "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"),
            cancellable = true)
    private void cs2Knifes$submitRig(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands,
                                    float partialTick, float pitch, InteractionHand hand, float swing,
                                    ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector collector,
                                    int light, CallbackInfo callback) {
        var avatar = player.avatarRenderState;
        if (hand == InteractionHand.MAIN_HAND && avatar != null
                && KnifesClient.renderFirstPerson(stack, avatar.mainArm, hands.offHandItem.isEmpty(),
                        !avatar.isInvisible, pose, collector, light,
                        (handPose, arm) -> cs2Knifes$renderPlayerHand(handPose, collector, light, arm, player))) {
            pose.popPose();
            callback.cancel();
        }
    }
}
