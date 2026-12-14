package com.holybuckets.foundation.entity;

import com.holybuckets.foundation.Constants;
import net.blay09.mods.balm.api.DeferredObject;
import net.blay09.mods.balm.api.entity.BalmEntities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class ModEntities {

    public static DeferredObject<EntityType<HealingPowderEntity>> healingPowder;

    public static void initialize(BalmEntities entities) {
        healingPowder = entities.registerEntity(id("healing_powder"), getBuilder(HealingPowderEntity::new));
    }

    static ResourceLocation id(String name) {
        return new ResourceLocation(Constants.MOD_ID, name);
    }

    static <T extends Entity> EntityType.Builder<T> getBuilder(EntityType.EntityFactory<T> factory) {
        return EntityType.Builder.of(factory, MobCategory.MISC)
            .sized(0.25f, 0.25f)
            .clientTrackingRange(4)
            .updateInterval(10);
    }

}
