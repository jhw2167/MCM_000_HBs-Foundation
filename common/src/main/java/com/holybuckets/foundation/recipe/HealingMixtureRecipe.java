package com.holybuckets.foundation.recipe;

import com.holybuckets.foundation.core.HealingAlchemy;
import com.holybuckets.foundation.item.HealingPotionItem;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class HealingMixtureRecipe extends CustomRecipe {

    public HealingMixtureRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return !mix(container).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        return mix(container);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.healingMixture.get();
    }

    private static ItemStack mix(CraftingContainer container)
    {
        boolean powders = false;
        boolean potions = false;
        int parts = 0;
        int totalPotency = 0;
        for (int i = 0; i < container.getContainerSize(); i++)
        {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) continue;
            if (HealingAlchemy.isHealingPowder(stack)) powders = true;
            else if (HealingAlchemy.isHealingPotion(stack)) potions = true;
            else return ItemStack.EMPTY;
            parts++;
            totalPotency += HealingAlchemy.getPotency(stack);
        }
        if (parts < 2 || powders == potions) return ItemStack.EMPTY;

        int potency = HealingAlchemy.clampPotency(HealingAlchemy.mixPotency(totalPotency, parts));
        if (potency < 1) return ItemStack.EMPTY;
        return powders ? HealingAlchemy.powderWithPotency(potency) : HealingPotionItem.withPotency(potency);
    }
}
