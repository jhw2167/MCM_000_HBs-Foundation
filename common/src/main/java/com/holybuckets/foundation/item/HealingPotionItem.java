package com.holybuckets.foundation.item;

import com.holybuckets.foundation.core.HealingAlchemy;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.event.custom.ServerTickEvent;
import com.holybuckets.foundation.event.custom.TickType;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import javax.annotation.Nullable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class HealingPotionItem extends Item {

    private static final int DRINK_DURATION = 16;
    private static final int HEAL_PER_PULSE = 2;
    private static final int MAX_MODEL_LEVEL = 10;
    private static final Map<ServerPlayer, AtomicInteger> HEALING = new ConcurrentHashMap<>();

    public HealingPotionItem(Properties properties) {
        super(properties);
    }

    //CustomModelData effects color of health potion through 1 of several textures
    public static ItemStack withPotency(int potency) {
        ItemStack stack = new ItemStack(ModItems.healingPotion.get());
        applyPotency(stack, potency);
        return stack;
    }

    public static void applyPotency(ItemStack stack, int potency) {
        HealingAlchemy.setPotency(stack, potency);
        int modelLevel = Math.max(1, Math.min(MAX_MODEL_LEVEL, (potency + 1) / 2));
        stack.getOrCreateTag().putInt("CustomModelData", modelLevel);
    }

    public static void init(EventRegistrar registrar) {
        registrar.registerOnServerTick(TickType.ON_20_TICKS, HealingPotionItem::on20Ticks);
        registrar.registerOnServerStopped(event -> HEALING.clear());
    }

    private static void on20Ticks(ServerTickEvent event) {

        Iterator<Map.Entry<ServerPlayer, AtomicInteger>> it = HEALING.entrySet().iterator();
        while (it.hasNext())
        {
            Map.Entry<ServerPlayer, AtomicInteger> entry = it.next();
            ServerPlayer player = entry.getKey();
            if (player.isRemoved() || !player.isAlive()) {
                it.remove();
                continue;
            }

            AtomicInteger potency = entry.getValue();
            int pulse = Math.min(HEAL_PER_PULSE, potency.get());
            if (potency.addAndGet(-pulse) <= 0) it.remove();

            float missing = player.getMaxHealth() - player.getHealth();
            if (missing > 0) player.heal(Math.min(pulse, missing));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity)
    {
        Player player = (entity instanceof Player p) ? p : null;
        if (player instanceof ServerPlayer serverPlayer) {
            CriteriaTriggers.CONSUME_ITEM.trigger(serverPlayer, stack);
            int potency = HealingAlchemy.getPotency(stack);
            int healingLeft = HEALING.getOrDefault(serverPlayer, new AtomicInteger()).addAndGet(potency);
            HEALING.put(serverPlayer, new AtomicInteger(healingLeft));
        }

        if (player != null) {
            player.awardStat(Stats.ITEM_USED.get(this));
            player.getCooldowns().addCooldown(this, HealingAlchemy.COOLDOWN_TICKS);
            if (!player.getAbilities().instabuild) stack.shrink(1);
        }

        entity.gameEvent(GameEvent.DRINK);
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) { return DRINK_DURATION; }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.DRINK; }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        HealingAlchemy.appendPotencyTooltip(stack, tooltip);
        tooltip.add(Component.translatable("item.hbs_foundation.healing_potion.desc").withStyle(ChatFormatting.GRAY));
    }
}
