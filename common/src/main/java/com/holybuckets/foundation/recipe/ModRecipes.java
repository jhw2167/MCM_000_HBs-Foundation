package com.holybuckets.foundation.recipe;

import com.holybuckets.foundation.Constants;
import net.blay09.mods.balm.api.DeferredObject;
import net.blay09.mods.balm.api.recipe.BalmRecipes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;

public class ModRecipes {

    public static DeferredObject<RecipeSerializer<HealingMixtureRecipe>> healingMixture;
    public static DeferredObject<RecipeSerializer<HealingPowderRecipe>> healingPowder;

    public static void initialize(BalmRecipes recipes) {
        healingMixture = recipes.registerRecipeSerializer(
            () -> new SimpleCraftingRecipeSerializer<>(HealingMixtureRecipe::new), id("healing_mixture"));
        healingPowder = recipes.registerRecipeSerializer(
            () -> new SimpleCraftingRecipeSerializer<>(HealingPowderRecipe::new), id("healing_powder"));
    }

    private static ResourceLocation id(String name) {
        return new ResourceLocation(Constants.MOD_ID, name);
    }
}
