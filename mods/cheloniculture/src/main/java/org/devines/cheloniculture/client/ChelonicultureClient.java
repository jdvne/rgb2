package org.devines.cheloniculture.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.Bridge;

public class ChelonicultureClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.INCUBATOR, RenderLayer.getCutout()); // glass dome
		PlaytestProbes.register();
		Bridge.openScanner = turtle -> MinecraftClient.getInstance().setScreen(new GenomeScreen(turtle));
	}
}
