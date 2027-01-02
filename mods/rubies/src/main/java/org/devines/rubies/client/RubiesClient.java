package org.devines.rubies.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.rubies.Rubies;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.ModComponents;
import org.devines.rubies.ModScreens;
import org.devines.rubies.item.LithiumBatteryItem;
import org.devines.rubies.power.CopperDustBlock;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;

public class RubiesClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!PackCore.isEnabled(Rubies.MOD_ID)) return;
		HandledScreens.register(ModScreens.SIMPLE_GENERATOR, SimpleGeneratorScreen::new);
		HandledScreens.register(ModScreens.MACHINING_TABLE, MachiningTableScreen::new);
		HandledScreens.register(ModScreens.AUTO_MACHINING_TABLE, AutoMachiningTableScreen::new);
		HandledScreens.register(ModScreens.BURR_MILL, BurrMillScreen::new);
		HandledScreens.register(ModScreens.BATTERY_BUFFER, BatteryBufferScreen::new);

		// the vanilla redstone dust models, tinted copper by glow level
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.COPPER_DUST, RenderLayer.getCutout());
		// the copper port overlays are drawn on the machine's own faces, with transparent pixels around the socket
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutout(), ModBlocks.SIMPLE_GENERATOR, ModBlocks.BURR_MILL,
			ModBlocks.MACHINING_TABLE, ModBlocks.AUTO_MACHINING_TABLE, ModBlocks.BATTERY_BUFFER);
		ColorProviderRegistry.BLOCK.register((state, world, pos, tint) -> CopperDustBlock.color(state.get(CopperDustBlock.POWER)), ModBlocks.COPPER_DUST);

		// a machine broken while charged keeps its SPU; say so on the item
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			Integer energy = stack.get(ModComponents.ENERGY);
			if (energy != null && !(stack.getItem() instanceof LithiumBatteryItem))
				lines.add(1, Text.translatable("tooltip.rubies.stored", Power.text(energy)).formatted(Formatting.AQUA));
		});
	}
}
