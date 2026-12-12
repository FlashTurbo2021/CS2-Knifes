package ru.nefthelp.cs2knifes.mixin;

import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.nefthelp.cs2knifes.KnifesClient;

@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
    @Inject(method = "appendItemLayers", at = @At("HEAD"), cancellable = true)
    private void cs2knifes$renderImportedKnife(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context,
                                             Level level, ItemOwner owner, int seed, CallbackInfo callback) {
        if (KnifesClient.renderKnife(state, stack, context, owner)) callback.cancel();
    }
}
