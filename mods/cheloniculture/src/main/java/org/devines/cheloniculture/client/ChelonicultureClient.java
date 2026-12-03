package org.devines.cheloniculture.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.color.world.BiomeColors;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.Bridge;

public class ChelonicultureClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.INCUBATOR, RenderLayer.getCutout()); // glass dome
		HandledScreens.register(ModScreens.INCUBATOR, IncubatorScreen::new);
		HandledScreens.register(ModScreens.SADDLE, SaddleScreen::new);
		HandledScreens.register(ModScreens.MINER, MinerScreen::new);
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.SMALL_TUBE, RenderLayer.getTranslucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.LARGE_TUBE, RenderLayer.getTranslucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.TANK_GLASS, RenderLayer.getTranslucent());
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutout(), ModAutomation.NURSERY_DRY, ModAutomation.NURSERY_FRAME);
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.NURSERY_WET, RenderLayer.getTranslucent());
		ColorProviderRegistry.BLOCK.register((state, world, pos, tint) -> world == null || pos == null ? 0x3F76E4 : BiomeColors.getWaterColor(world, pos),
			ModAutomation.NURSERY_WET);
		HandledScreens.register(ModScreens.TANK, TankScreen::new);
		HandledScreens.register(ModScreens.NURSERY, NurseryScreen::new);
		HandledScreens.register(ModScreens.TIDE_GATE, TideGateScreen::new);
		BlockEntityRendererFactories.register(ModAutomation.NURSERY_BE, context -> new NurseryRenderer());
		BlockEntityRendererFactories.register(ModAutomation.TUBE_BE, context -> new TubeRenderer());
		BlockEntityRendererFactories.register(ModAutomation.TANK_BE, context -> new TankRenderer());
		PlaytestProbes.register();
		Bridge.openScanner = turtle -> MinecraftClient.getInstance().setScreen(new GenomeScreen(turtle));
	}
}
