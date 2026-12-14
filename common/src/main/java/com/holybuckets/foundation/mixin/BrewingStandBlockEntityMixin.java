package com.holybuckets.foundation.mixin;

import com.holybuckets.foundation.event.EventRegistrar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin {

    @Inject(method = "doBrew", at = @At("HEAD"))
    private static void hbs_foundation$beginBrew(Level level, BlockPos pos, NonNullList<ItemStack> items, CallbackInfo ci) {
        EventRegistrar registrar = EventRegistrar.getInstance();
        if (registrar != null) registrar.beginBrewing(items);
    }

    @Inject(method = "doBrew", at = @At("RETURN"))
    private static void hbs_foundation$endBrew(Level level, BlockPos pos, NonNullList<ItemStack> items, CallbackInfo ci) {
        EventRegistrar registrar = EventRegistrar.getInstance();
        if (registrar != null) registrar.endBrewing();
    }
}
