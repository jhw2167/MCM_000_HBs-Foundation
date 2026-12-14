package com.holybuckets.foundation.event.custom;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

public class BrewingUpdateEvent {

    private final Item keyIngredient;
    private final Item keyBottle;

    private final ItemStack bottle;
    private final ItemStack ingredient;
    private final NonNullList<ItemStack> brewingSlots;
    private ItemStack resultItem = null;

    private BrewingUpdateEvent(@Nullable Item keyIngredient, @Nullable Item keyBottle, ItemStack bottle, ItemStack ingredient,
                               @Nullable NonNullList<ItemStack> brewingSlots) {
        this.keyIngredient = keyIngredient;
        this.keyBottle = keyBottle;
        this.bottle = bottle;
        this.ingredient = ingredient;
        this.brewingSlots = brewingSlots;
    }

    public BrewingUpdateEvent() {
        this(null, null, ItemStack.EMPTY, ItemStack.EMPTY, null);
    }

    public BrewingUpdateEvent(@Nullable Item ingredient, @Nullable Item bottle) {
        this(ingredient, bottle, ItemStack.EMPTY, ItemStack.EMPTY, null);
    }

    public static BrewingUpdateEvent live(ItemStack bottle, ItemStack ingredient, @Nullable NonNullList<ItemStack> brewingSlots) {
        return new BrewingUpdateEvent(null, null, bottle, ingredient, brewingSlots);
    }


    public ItemStack getBottle() { return bottle; }

    public ItemStack getIngredient() { return ingredient; }

    public boolean isBrewing() { return brewingSlots != null; }

    public @Nullable NonNullList<ItemStack> getBrewingSlots() { return brewingSlots; }

    public @Nullable ItemStack getResultItem() { return resultItem; }

    public boolean hasResult() { return resultItem != null && !resultItem.isEmpty(); }

    public void setResultItem(@Nullable ItemStack resultItem) { this.resultItem = resultItem; }


    public boolean matchesIngredient(ItemStack ingredient) {
        if (keyIngredient == null) return true;
        return ingredient != null && ingredient.is(keyIngredient);
    }

    public boolean matchesBottle(ItemStack bottle) {
        if (keyBottle == null) return true;
        return bottle != null && bottle.is(keyBottle);
    }

    public boolean acceptsIngredientForPlacement(ItemStack ingredient) {
        return keyIngredient != null && matchesIngredient(ingredient);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof BrewingUpdateEvent that)) return false;
        return matchesIngredient(that.getIngredient()) && matchesBottle(that.getBottle());
    }

    @Override
    public int hashCode() {
        return Objects.hash(keyIngredient, keyBottle);
    }


    public static class PredicateDriven extends BrewingUpdateEvent {

        private final Predicate<ItemStack> ingredientFilter;
        private final Predicate<ItemStack> bottleFilter;

        public PredicateDriven(@Nullable Predicate<ItemStack> ingredientFilter, @Nullable Predicate<ItemStack> bottleFilter) {
            super(null, null);
            this.ingredientFilter = ingredientFilter;
            this.bottleFilter = bottleFilter;
        }

        @Override
        public boolean matchesIngredient(ItemStack ingredient) {
            if (ingredient == null || ingredient.isEmpty()) return false;
            return ingredientFilter == null || ingredientFilter.test(ingredient);
        }

        @Override
        public boolean matchesBottle(ItemStack bottle) {
            if (bottle == null || bottle.isEmpty()) return false;
            return bottleFilter == null || bottleFilter.test(bottle);
        }

        @Override
        public boolean acceptsIngredientForPlacement(ItemStack ingredient) {
            return ingredientFilter != null && matchesIngredient(ingredient);
        }


        @Override
        public int hashCode() {
            return Objects.hash(ingredientFilter, bottleFilter);
        }
    }

    public static class PotionDriven extends BrewingUpdateEvent {

        private final Set<Potion> bottlePotions;

        public PotionDriven(@Nullable Item ingredient, Set<Potion> bottlePotions) {
            super(ingredient, null);
            this.bottlePotions = bottlePotions == null ? Set.of() : bottlePotions;
        }

        @Override
        public boolean matchesBottle(ItemStack bottle) {
            if (bottle == null || bottle.isEmpty()) return false;
            return bottlePotions.contains(PotionUtils.getPotion(bottle));
        }

        @Override
        public int hashCode() {
            return Objects.hash(super.hashCode(), bottlePotions);
        }
    }

}
