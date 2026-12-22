package com.holybuckets.foundation.item;

import com.holybuckets.foundation.HBUtil;
import net.blay09.mods.balm.api.DeferredObject;
import net.blay09.mods.balm.api.item.BalmItems;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;

import java.util.List;

public class CreativeTabRegistry {

    public static DeferredObject<CreativeModeTab> registerTab(BalmItems items, String modId, DeferredObject<Item> icon, List<DeferredObject<Item>> tabItems) {
        ResourceLocation tabId = HBUtil.LOC(modId, modId);
        DeferredObject<CreativeModeTab> tab = items.registerCreativeModeTab(() -> new ItemStack(icon.get()), tabId);
        items.addToCreativeModeTab(tabId, () -> tabItems.stream().map(DeferredObject::get).toArray(ItemLike[]::new));
        return tab;
    }

}
