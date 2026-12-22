package com.holybuckets.foundation.effect;

import com.holybuckets.foundation.HBUtil;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.balm.api.DeferredObject;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;

import java.util.function.Supplier;

public class EffectRegistry {

    public static DeferredObject<MobEffect> registerEffect(String modId, String name, Supplier<MobEffect> effect) {
        return Balm.getRegistries().register(BuiltInRegistries.MOB_EFFECT, id -> effect.get(), HBUtil.LOC(modId, name));
    }

    public static DeferredObject<Potion> registerPotion(String modId, String name, Supplier<Potion> potion) {
        return Balm.getRegistries().register(BuiltInRegistries.POTION, id -> potion.get(), HBUtil.LOC(modId, name));
    }

    public static DeferredObject<Potion> registerPotion(String modId, String name, DeferredObject<MobEffect> effect, int durationTicks, int amplifier) {
        return registerPotion(modId, name,
            () -> new Potion(name, new MobEffectInstance(effect.get(), durationTicks, amplifier)));
    }

}
