package org.devines.cheloniculture.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.color.world.BiomeColors;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.minecraft.client.MinecraftClient;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.climate.ClimateFamily;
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
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.INCUBATOR, RenderLayer.getTranslucent()); // glass dome (tinted on the climate tier)
		// nest eggs keep their parents a secret: "Parents: ???", and a hint to hatch them
		net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			if (org.devines.cheloniculture.world.NestEggs.parentsOf(stack) == null) return;
			if (org.devines.packcore.PackCore.hasSignalListeners()) org.devines.packcore.PackCore.signal("cheloniculture:nest_egg_tooltip");
			int at = Math.min(1, lines.size());
			lines.add(at, net.minecraft.text.Text.translatable("tooltip.cheloniculture.nest_egg",
				net.minecraft.text.Text.translatable("tooltip.cheloniculture.nest_egg.unknown").formatted(net.minecraft.util.Formatting.GOLD))
				.formatted(net.minecraft.util.Formatting.GRAY));
			lines.add(at + 1, net.minecraft.text.Text.translatable("tooltip.cheloniculture.nest_egg.hint")
				.formatted(net.minecraft.util.Formatting.DARK_GRAY, net.minecraft.util.Formatting.ITALIC));
		});
		HandledScreens.register(ModScreens.INCUBATOR, IncubatorScreen::new);
		HandledScreens.register(ModScreens.SADDLE, SaddleScreen::new);
		HandledScreens.register(ModScreens.MINER, MinerScreen::new);
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.SMALL_TUBE, RenderLayer.getTranslucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.LARGE_TUBE, RenderLayer.getTranslucent());
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getTranslucent(), ModAutomation.TANK_GLASS, ModAutomation.TANK);
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getTranslucent(), ModAutomation.NURSERY_DRY, ModAutomation.NURSERY_FRAME, ModAutomation.NURSERY_CONTROLLER);
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.NURSERY_WET, RenderLayer.getTranslucent());
		BlockRenderLayerMap.INSTANCE.putBlock(ModAutomation.TIDE_PORTAL, RenderLayer.getTranslucent()); // a sheet of water
		// tint 0 is nursery water, tint 1 the climate tier's lamp and glass
		ColorProviderRegistry.BLOCK.register((state, world, pos, tint) -> {
			if (tint == 1) return Climate.color(state.get(Climate.LIGHT));
			if (state.get(Climate.CLIMATE) && state.get(Climate.SUBSTRATE) != ClimateFamily.NONE) return state.get(Climate.SUBSTRATE).water;
			return world == null || pos == null ? 0x3F76E4 : BiomeColors.getWaterColor(world, pos);
		}, ModAutomation.NURSERY_WET);
		ColorProviderRegistry.BLOCK.register((state, world, pos, tint) -> tint == 1 ? Climate.color(state.get(Climate.LIGHT)) : -1,
			ModBlocks.INCUBATOR, ModAutomation.NURSERY_DRY, ModAutomation.NURSERY_FRAME, ModAutomation.NURSERY_CONTROLLER);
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
