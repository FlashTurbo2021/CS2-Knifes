package ru.nefthelp.cs2knifes.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.nefthelp.cs2knifes.KnifeScreen;
import ru.nefthelp.cs2knifes.KnifesClient;

@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
    @Redirect(method = "appendItemLayers", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
    private Object cs2knifes$selectModel(ItemStack stack, DataComponentType<?> component) {
        Object original = stack.get(component);
        if (KnifesClient.hasKnife(stack) && original instanceof Identifier model && model.getNamespace().equals("minecraft")) {
            return KnifesClient.selected().model();
        }
        return original;
    }

    @Inject(method = "appendItemLayers", at = @At("TAIL"))
    private void cs2knifes$rotate(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context,
                                 Level level, ItemOwner owner, int seed, CallbackInfo callback) {
        if (state.isEmpty()) {
            return;
        }

        Matrix4f transform;
        if (context == ItemDisplayContext.GUI && Minecraft.getInstance().gui.screen() instanceof KnifeScreen screen
                && screen.isPreview(stack)) {
            transform = screen.previewTransform();
            state.appendModelIdentityElement(transform);
        } else if (owner == Minecraft.getInstance().player && KnifesClient.hasKnife(stack)
                && (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND)) {
            transform = KnifesClient.inspectTransform(stack, context.leftHand());
        } else {
            return;
        }
        if (transform != null) {
            ((ItemStackRenderStateAccess) state).cs2knifes$layers()[0].setLocalTransform(transform);
        }
    }
}
