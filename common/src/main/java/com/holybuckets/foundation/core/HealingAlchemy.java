package com.holybuckets.foundation.core;

import com.holybuckets.foundation.config.ModConfig;
import com.holybuckets.foundation.enchantment.ModEnchantments;
import com.holybuckets.foundation.item.HealingPotionItem;
import com.holybuckets.foundation.item.ModItems;
import com.holybuckets.foundation.HBUtil;
import com.holybuckets.foundation.event.EventRegistrar;
import com.holybuckets.foundation.event.custom.BrewingUpdateEvent;
import com.holybuckets.foundation.event.custom.PlayerInteractEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import com.mojang.datafixers.util.Pair;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SuspiciousStewItem;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

import java.util.List;
import java.util.Random;


public class HealingAlchemy {

    private static final String CLASS_ID = "005";

    public static final int COOLDOWN_TICKS = 40;
    public static final int MIXTURE_PENALTY = 2;
    private static final int BOTTLE_SLOTS = 3;
    private static final Random RANDOM = new Random();

    public static void init(EventRegistrar registrar) {
        registrar.registerOnBrewingUpdate(new BrewingUpdateEvent.PredicateDriven(HealingAlchemy::isHealingPowder,
            HealingAlchemy::isHealingBase), HealingAlchemy::onBrewHealingBase);
        registrar.registerOnBrewingUpdate(new BrewingUpdateEvent.PredicateDriven(HealingAlchemy::isHealingPowder,
            HealingAlchemy::isHealingPotion), HealingAlchemy::onBrewHealingPotion);
        registrar.registerOnPlayerInteract(PlayerInteractEvent.RightClickInteraction.class, HealingAlchemy::onPlayerUse);
    }


    //** POTENCY

    public static int getPotency(ItemStack stack) {
        return HBUtil.ItemUtil.getEnchantLevel(stack, ModEnchantments.POTENCY.get());
    }

    public static void setPotency(ItemStack stack, int potency) {
        HBUtil.ItemUtil.setEnchant(stack, ModEnchantments.POTENCY.get(), potency);
        if (potency > 0) stack.hideTooltipPart(ItemStack.TooltipPart.ENCHANTMENTS);
    }

    public static int clampPotency(int potency) {
        return Math.min(potency, ModConfig.getInstance().getMaxHealingPotency());
    }

    public static int mixPotency(int totalPotency, int parts) {
        return totalPotency - MIXTURE_PENALTY * Math.max(0, parts - 1);
    }

    public static ItemStack powderWithPotency(int potency) {
        ItemStack stack = new ItemStack(ModItems.healingPowder.get());
        setPotency(stack, potency);
        return stack;
    }

    public static void appendPotencyTooltip(ItemStack stack, List<Component> tooltip) {
        int potency = getPotency(stack);
        if (potency < 1) return;
        tooltip.add(Component.translatable("enchantment.hbs_foundation.potency")
            .append(" ")
            .append(Component.translatable("enchantment.level." + potency))
            .withStyle(ChatFormatting.BLUE));
    }

    public static boolean isHealingPowder(ItemStack stack) {
        return stack.is(ModItems.healingPowder.get());
    }

    public static boolean isHealingPotion(ItemStack stack) {
        return stack.is(ModItems.healingPotion.get());
    }


    //** HAND MIXING

    /**
     * Combines Healing Potions in offhand and main hand by weighted average
     * @param event
     */
    private static void onPlayerUse(PlayerInteractEvent.RightClickInteraction event)
    {
        if (event.getLevel().isClientSide()) return;
        Player player = event.getPlayer();
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (!isHealingPotion(main) || !isHealingPotion(off)) return;

        int mainPotency = getPotency(main);
        int offPotency = getPotency(off);
        if (mainPotency == offPotency) return;

        int totalCount = main.getCount() + off.getCount();
        int potency = (int) ((mainPotency * main.getCount() + offPotency * off.getCount() + 0.05) / totalCount);
        potency = Math.max(1, potency);
        HealingPotionItem.applyPotency(main, potency);
        HealingPotionItem.applyPotency(off, potency);
        event.setCanceled(true);
    }


    //** CRAFTING

    public static boolean isHealingFood(ItemStack stack)
    {
        if (stack == null || stack.isEmpty()) return false;
        Item item = stack.getItem();
        if (!item.isEdible() || item instanceof SuspiciousStewItem) return false;

        FoodProperties food = item.getFoodProperties();
        if (food == null || food.getNutrition() <= 0) return false;

        for (Pair<MobEffectInstance, Float> effect : food.getEffects()) {
            MobEffect type = effect.getFirst().getEffect();
            if (type.getCategory() == MobEffectCategory.HARMFUL && type != MobEffects.HUNGER) return false;
        }
        return true;
    }

    public static int foodPotency(int totalNutrition, long seed) {
        float health = (float) totalNutrition / ModConfig.getInstance().getHungerPointsPerHealthPoint();
        return clampPotency(roundRandomly(health, new Random(seed)));
    }


    //** BREWING

    private static boolean isHealingBase(ItemStack stack) {
        return isWaterBottle(stack) || isAwkwardPotion(stack);
    }

    private static boolean isWaterBottle(ItemStack stack) {
        return stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER;
    }

    private static boolean isAwkwardPotion(ItemStack stack) {
        return stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.AWKWARD;
    }

    private static void onBrewHealingBase(BrewingUpdateEvent event) {
        int potency = powderShare(event);
        if (isAwkwardPotion(event.getBottle())) potency++;
        if (potency < 1) return;
        event.setResultItem(HealingPotionItem.withPotency(clampPotency(potency)));
    }

    private static void onBrewHealingPotion(BrewingUpdateEvent event) {
        int current = getPotency(event.getBottle());
        int potency = clampPotency(mixPotency(current + powderShare(event), 2));
        if (potency <= current) return;
        event.setResultItem(HealingPotionItem.withPotency(potency));
    }

    private static int powderShare(BrewingUpdateEvent event) {
        int potency = getPotency(event.getIngredient());
        int bottles = countBrewingBottles(event.getBrewingSlots());
        if (bottles <= 1) return potency;
        return roundRandomly((float) potency / bottles);
    }

    private static int countBrewingBottles(NonNullList<ItemStack> slots) {
        if (slots == null) return 1;
        int count = 0;
        for (int i = 0; i < BOTTLE_SLOTS && i < slots.size(); i++) {
            ItemStack bottle = slots.get(i);
            if (isHealingBase(bottle) || isHealingPotion(bottle)) count++;
        }
        return count;
    }

    private static int roundRandomly(float value) {
        return roundRandomly(value, RANDOM);
    }

    private static int roundRandomly(float value, Random random) {
        int floor = (int) Math.floor(value);
        return (random.nextFloat() < value - floor) ? floor + 1 : floor;
    }
}
