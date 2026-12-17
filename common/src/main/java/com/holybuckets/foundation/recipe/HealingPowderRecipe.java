package com.holybuckets.foundation.recipe;

import com.holybuckets.foundation.core.HealingAlchemy;
import com.holybuckets.foundation.item.ModItems;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class HealingPowderRecipe extends CustomRecipe {

    private static final int MAX_FOODS = 8;

    public HealingPowderRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        return !craft(container).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        return craft(container);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.healingPowder.get();
    }

    private static ItemStack craft(CraftingContainer container)
    {
        int essences = 0;
        int foods = 0;
        int nutrition = 0;
        long seed = 0;
        for (int i = 0; i < container.getContainerSize(); i++)
        {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) continue;
            seed = seed * 31 + Item.getId(stack.getItem());

            if (stack.is(ModItems.enchantedEssence.get())) {
                essences++;
                continue;
            }
            if (!HealingAlchemy.isHealingFood(stack)) return ItemStack.EMPTY;

            FoodProperties food = stack.getItem().getFoodProperties();
            foods++;
            nutrition += food.getNutrition();
        }
        if (essences != 1 || foods < 1 || foods > MAX_FOODS) return ItemStack.EMPTY;

        return HealingAlchemy.powderWithPotency(HealingAlchemy.foodPotency(nutrition, seed));
    }
}
