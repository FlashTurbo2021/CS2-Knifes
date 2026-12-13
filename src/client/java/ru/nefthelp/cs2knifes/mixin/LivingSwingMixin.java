package ru.nefthelp.cs2knifes.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.nefthelp.cs2knifes.KnifesClient;

@Mixin(LivingEntity.class)
abstract class LivingSwingMixin {
    @Inject(method = "swing", at = @At("RETURN"))
    private void cs2Knifes$startKnifeAttack(InteractionHand hand, SwingAnimation animation, boolean broadcast,
                                           CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) KnifesClient.onSwing((LivingEntity) (Object) this, hand);
    }
}
