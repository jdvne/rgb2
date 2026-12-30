package org.devines.briars.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.world.biome.FoliageColors;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;
import org.devines.packcore.PackCore;

public class BriarsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!PackCore.isEnabled(Briars.MOD_ID)) return;
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutout(), ModBlocks.BUSHES.values().toArray(net.minecraft.block.Block[]::new));
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutout(), ModBlocks.KUDZU, ModBlocks.KUDZU_MAT, ModBlocks.DENSE_KUDZU_MAT, ModBlocks.KUDZU_SHROUD, ModBlocks.THISTLE, ModBlocks.BRIAR_PATCH, ModBlocks.DETHORNED_CACTUS);
		// kudzu takes the biome's foliage color, like vines
		ColorProviderRegistry.BLOCK.register((state, world, pos, tint) ->
			world != null && pos != null ? BiomeColors.getFoliageColor(world, pos) : FoliageColors.DEFAULT, ModBlocks.KUDZU, ModBlocks.KUDZU_MAT, ModBlocks.DENSE_KUDZU_MAT, ModBlocks.KUDZU_SHROUD);
		CrownRenderer.register();
		ConsumeOverlay.register();
	}
}
