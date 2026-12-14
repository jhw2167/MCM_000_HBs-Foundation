package com.holybuckets.foundation.entity;

import com.holybuckets.foundation.core.HealingCloud;
import com.holybuckets.foundation.item.ModItems;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class HealingPowderEntity extends ThrowableItemProjectile {

    private boolean burst = false;

    public HealingPowderEntity(EntityType<? extends HealingPowderEntity> type, Level level) {
        super(type, level);
    }

    public HealingPowderEntity(EntityType<? extends HealingPowderEntity> type, Level level, LivingEntity thrower) {
        super(type, thrower, level);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.healingPowder.get();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (this.level().isClientSide || this.burst) return;
        this.burst = true;

        Vec3 at = result.getLocation();
        if (result instanceof BlockHitResult blockHit) at = HealingCloud.offsetFromFace(at, blockHit.getDirection());
        HealingCloud.spawn(this.level(), at, this.getItem());
        this.discard();
    }

}
