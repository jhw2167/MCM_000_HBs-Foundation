package com.holybuckets.foundation.datacomponent;

import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

public class ItemDataComponent<T> {

    private final ResourceLocation id;
    private final String key;
    private final Codec<T> codec;

    private ItemDataComponent(ResourceLocation id, Codec<T> codec) {
        this.id = id;
        this.key = id.toString();
        this.codec = codec;
    }

    public static <T> ItemDataComponent<T> of(ResourceLocation id, Codec<T> codec) {
        return new ItemDataComponent<>(id, codec);
    }

    public ResourceLocation getId() {
        return id;
    }

    public boolean has(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(key);
    }

    @Nullable
    public T get(ItemStack stack) {
        if (!has(stack)) return null;
        return codec.parse(NbtOps.INSTANCE, stack.getTag().get(key)).result().orElse(null);
    }

    public void set(ItemStack stack, @Nullable T value) {
        if (stack == null || stack.isEmpty()) return;
        if (value == null) {
            remove(stack);
            return;
        }
        codec.encodeStart(NbtOps.INSTANCE, value).result()
            .ifPresent(tag -> stack.getOrCreateTag().put(key, tag));
    }

    public void remove(ItemStack stack) {
        if (has(stack)) stack.removeTagKey(key);
    }

}
