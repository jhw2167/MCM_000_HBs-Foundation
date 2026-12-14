package com.holybuckets.foundation.item;


import com.holybuckets.foundation.Constants;
import com.holybuckets.foundation.block.ModBlocks;
import net.blay09.mods.balm.api.DeferredObject;
import net.blay09.mods.balm.api.item.BalmItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

public class ModItems {
    public static DeferredObject<CreativeModeTab> creativeModeTab;
    public static ResourceLocation FOUNDATIONS_TAB = id(Constants.MOD_ID);

    public static Item emptyBlockItem;
    public static DeferredObject<Item> enchantedEssence;
    public static DeferredObject<Item> waypointStick;
    public static DeferredObject<Item> healingPowder;
    public static DeferredObject<Item> healingPotion;

    public static void commonInitialize(BalmItems items)
    {

        enchantedEssence = items.registerItem(rl -> new SimpleRewardItem(Constants.MOD_ID, "enchanted_essence"), id("enchanted_essence"),
         new ResourceLocation("hbs_traveler_rewards:hbs_traveler_rewards"));
    }

    public static void initialize(BalmItems items)
    {
        waypointStick = items.registerItem(rl -> new WaypointStick(), id("waypoint_stick"), null);
        healingPowder = items.registerItem(rl -> new HealingPowderItem(items.itemProperties().stacksTo(64)), id("healing_powder"), null);
        healingPotion = items.registerItem(rl -> new HealingPotionItem(items.itemProperties().stacksTo(64)), id("healing_potion"), null);

        creativeModeTab = items.registerCreativeModeTab(
            () -> new ItemStack( ModBlocks.stoneBrickBlockEntity.get().asItem() ), FOUNDATIONS_TAB);
        FoundationCreativeTab.register(Constants.MOD_ID, FoundationCreativeTab.FOUNDATION_ORDER, () -> new ItemLike[]{
            ModItems.enchantedEssence.get(),
            ModItems.waypointStick.get(),
            ModItems.healingPowder.get(),
            ModItems.healingPotion.get()
        });
        items.addToCreativeModeTab(FOUNDATIONS_TAB, FoundationCreativeTab::collectItems);


    }

    private static ResourceLocation id(String name) {
        return new ResourceLocation(Constants.MOD_ID, name);
    }

}
