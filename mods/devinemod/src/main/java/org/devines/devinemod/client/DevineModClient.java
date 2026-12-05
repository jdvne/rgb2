package org.devines.devinemod.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.devinemod.DevineMod;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.ModComponents;
import org.devines.devinemod.ModScreens;
import org.devines.devinemod.item.LithiumBatteryItem;
import org.devines.devinemod.power.CopperDustBlock;
import org.devines.packcore.PackCore;

public class DevineModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!PackCore.isEnabled(DevineMod.MOD_ID)) return;
		HandledScreens.register(ModScreens.SIMPLE_GENERATOR, SimpleGeneratorScreen::new);
		HandledScreens.register(ModScreens.MACHINING_TABLE, MachiningTableScreen::new);
		HandledScreens.register(ModScreens.BURR_MILL, BurrMillScreen::new);
		HandledScreens.register(ModScreens.BATTERY_BUFFER, BatteryBufferScreen::new);

		// the vanilla redstone dust models, tinted copper by glow level
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.COPPER_DUST, RenderLayer.getCutout());
		// the copper port overlays are drawn on the machine's own faces, with transparent pixels around the socket
		BlockRenderLayerMap.INSTANCE.putBlocks(RenderLayer.getCutout(), ModBlocks.SIMPLE_GENERATOR, ModBlocks.BURR_MILL,
			ModBlocks.MACHINING_TABLE, ModBlocks.BATTERY_BUFFER);
		ColorProviderRegistry.BLOCK.register((state, world, pos, tint) -> CopperDustBlock.color(state.get(CopperDustBlock.POWER)), ModBlocks.COPPER_DUST);

		// a machine broken while charged keeps its SPU; say so on the item
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			Integer energy = stack.get(ModComponents.ENERGY);
			if (energy != null && !(stack.getItem() instanceof LithiumBatteryItem))
				lines.add(1, Text.translatable("tooltip.devinemod.stored", energy).formatted(Formatting.AQUA));
		});
	}
}
