package org.devines.eateverything.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.render.RenderLayer;
import org.devines.eateverything.EatEverything;
import org.devines.eateverything.ModBlocks;
import org.devines.packcore.PackCore;

public class EatEverythingClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!PackCore.isEnabled(EatEverything.MOD_ID)) return;
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutout(), ModBlocks.MUSTARD_CROP, ModBlocks.CABBAGE_CROP,
			ModBlocks.WILD_MUSTARD, ModBlocks.WILD_CABBAGE, ModBlocks.PEPPERCORN_VINE);
	}
}
