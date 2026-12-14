package com.holybuckets.foundation.item;

import com.holybuckets.foundation.core.HealingAlchemy;
import com.holybuckets.foundation.core.HealingCloud;
import com.holybuckets.foundation.entity.HealingPowderEntity;
import com.holybuckets.foundation.entity.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class HealingPowderItem extends Item {

    private static final float THROW_VELOCITY = 0.5f;
    private static final float THROW_INACCURACY = 1.0f;

    public HealingPowderItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();

        if (!level.isClientSide) {
            HealingCloud.spawn(level, HealingCloud.offsetFromFace(context.getClickLocation(), context.getClickedFace()), stack);
            if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
        }

        if (player != null) {
            player.getCooldowns().addCooldown(this, HealingAlchemy.COOLDOWN_TICKS);
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL,
            0.5f, 0.4f / (level.getRandom().nextFloat() * 0.4f + 0.8f));

        if (!level.isClientSide) {
            HealingPowderEntity powder = new HealingPowderEntity(ModEntities.healingPowder.get(), level, player);
            powder.setItem(stack.copyWithCount(1));
            powder.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0f, THROW_VELOCITY, THROW_INACCURACY);
            level.addFreshEntity(powder);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }

        player.getCooldowns().addCooldown(this, HealingAlchemy.COOLDOWN_TICKS);
        player.awardStat(Stats.ITEM_USED.get(this));

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        HealingAlchemy.appendPotencyTooltip(stack, tooltip);
        tooltip.add(Component.translatable("item.hbs_foundation.healing_powder.desc").withStyle(ChatFormatting.GRAY));
    }
}
