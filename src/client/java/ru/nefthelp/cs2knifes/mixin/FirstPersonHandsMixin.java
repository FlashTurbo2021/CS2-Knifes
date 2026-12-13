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
import ru.nefthelp.cs2knifes.glow.HandCaptureRenderer;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsMixin {
    @Invoker("renderPlayerHand")
    abstract void cs2Knifes$renderPlayerHand(PoseStack pose, SubmitNodeCollector collector, int light, HumanoidArm arm,
                                            PlayerRenderState player);

    @Invoker("applyItemArmTransform")
    abstract void cs2Knifes$applyEquip(PoseStack pose, HumanoidArm arm, float equip);

    @Invoker("swingArm")
    abstract void cs2Knifes$applySwing(float swing, PoseStack pose, int direction, HumanoidArm arm);

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void cs2Knifes$captureSingleHand(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands,
                                             float partialTick, float pitch, InteractionHand hand, float swing,
                                             ItemStack stack, float equip, PoseStack pose,
                                             SubmitNodeCollector collector, int light, CallbackInfo callback) {
        var capture = HandCaptureRenderer.getCaptureHand();
        if (capture != null && hand != capture) callback.cancel();
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void cs2Knifes$submitRig(PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands,
                                    float partialTick, float pitch, InteractionHand hand, float swing,
                                    ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector collector,
                                    int light, CallbackInfo callback) {
        var avatar = player.avatarRenderState;
        if (avatar == null || hands.isScoping || avatar.isAutoSpinAttack
                || (avatar.isUsingItem && avatar.useItemHand == hand)) return;

        boolean main = hand == InteractionHand.MAIN_HAND;
        if (main && stack.isEmpty() && hands.handRenderSelection.renderOffHand
                && !(avatar.isUsingItem && avatar.useItemHand == InteractionHand.OFF_HAND)
                && KnifesClient.hasHelperArm(hands.offHandItem)) {
            callback.cancel();
            return;
        }
        if (!KnifesClient.canRenderFirstPerson(stack)) return;

        var arm = main ? avatar.mainArm : avatar.mainArm.getOpposite();
        var other = main ? hands.offHandItem : hands.mainHandItem;
        pose.pushPose();
        cs2Knifes$applyEquip(pose, arm, equip);
        if (swing > 0 && !KnifesClient.hasAttackClips()) {
            cs2Knifes$applySwing(swing, pose, arm == HumanoidArm.RIGHT ? 1 : -1, arm);
        }
        KnifesClient.renderFirstPerson(stack, hand, arm, other.isEmpty(), !avatar.isInvisible, pose, collector, light,
                (handPose, physicalArm) -> cs2Knifes$renderPlayerHand(handPose, collector, light, physicalArm, player));
        pose.popPose();
        callback.cancel();
    }
}
