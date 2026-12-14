package com.holybuckets.foundation.mixin;

import com.holybuckets.foundation.event.EventRegistrar;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionBrewing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PotionBrewing.class)
public abstract class PotionBrewingMixin {

    @Inject(method = "isIngredient", at = @At("HEAD"), cancellable = true)
    private static void isIngredient(ItemStack ingredient, CallbackInfoReturnable<Boolean> cir) {
        EventRegistrar registrar = EventRegistrar.getInstance();
        if (registrar != null && registrar.isBrewingIngredient(ingredient)) cir.setReturnValue(true);
    }

    @Inject(method = "hasMix", at = @At("HEAD"), cancellable = true)
    private static void hasMix(ItemStack bottle, ItemStack ingredient, CallbackInfoReturnable<Boolean> cir) {
        EventRegistrar registrar = EventRegistrar.getInstance();
        if (registrar != null && registrar.fireBrewingUpdate(bottle, ingredient) != null) cir.setReturnValue(true);
    }

    @Inject(method = "mix", at = @At("HEAD"), cancellable = true)
    private static void mix(ItemStack ingredient, ItemStack bottle, CallbackInfoReturnable<ItemStack> cir) {
        EventRegistrar registrar = EventRegistrar.getInstance();
        ItemStack result = (registrar == null) ? null : registrar.fireBrewingUpdate(bottle, ingredient);
        if (result != null) cir.setReturnValue(result);
    }
}
