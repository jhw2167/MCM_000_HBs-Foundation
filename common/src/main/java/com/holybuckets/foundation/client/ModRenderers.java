package com.holybuckets.foundation.client;

import com.holybuckets.foundation.Constants;
import com.holybuckets.foundation.block.ModBlocks;
import com.holybuckets.foundation.block.entity.ModBlockEntities;
import com.holybuckets.foundation.client.render.SimpleBlockEntityRenderer;
import com.holybuckets.foundation.entity.ModEntities;
import net.blay09.mods.balm.api.client.rendering.BalmRenderers;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.ResourceLocation;

public class ModRenderers {

    //public static ModelLayerLocation someModel;

    public static void clientInitialize(BalmRenderers renderers) {
        //waystoneModel = renderers.registerModel(new ResourceLocation(Waystones.MOD_ID, "waystone"), () -> WaystoneModel.createLayer(CubeDeformation.NONE));

        renderers.registerBlockEntityRenderer(ModBlockEntities.simpleBlockEntity::get, SimpleBlockEntityRenderer::new);

        //renderers.registerBlockColorHandler((state, view, pos, tintIndex) -> Objects.requireNonNull(((SharestoneBlock) state.getBlock()).getColor()).getTextColor(), () -> ModBlocks.scopedSharestones);
        //renderers.registerItemColorHandler((stack, tintIndex) -> Objects.requireNonNull(((SharestoneBlock) Block.byItem((stack.getItem()))).getColor()).getTextColor(), () -> ModBlocks.scopedSharestones);

        renderers.setBlockRenderType(() -> ModBlocks.stoneBrickBlockEntity.get(), RenderType.cutout());
        renderers.registerEntityRenderer(id("healing_powder"), ModEntities.healingPowder::get, (context) -> new ThrownItemRenderer<>(context));
    }

    private static ResourceLocation id(String name) {
        return new ResourceLocation(Constants.MOD_ID, name);
    }

}
