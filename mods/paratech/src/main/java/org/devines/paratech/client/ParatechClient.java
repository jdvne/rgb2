package org.devines.paratech.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.block.Block;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.color.world.BiomeColors;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.EmptyEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactories;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModScreens;
import org.devines.paratech.Paratech;
import org.devines.paratech.power.BatteryItem;

public class ParatechClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DataToolProperty.register(); // the item model that names it is read even while the mod is switched off
		if (!PackCore.isEnabled(Paratech.MOD_ID)) return;
		HandledScreens.register(ModScreens.ALLOY_FURNACE, Screens.Alloy::new);
		HandledScreens.register(ModScreens.ALLOY_MACHINE, Screens.Alloy::new);
		HandledScreens.register(ModScreens.BREAKING_MACHINE, Screens.Breaking::new);
		HandledScreens.register(ModScreens.DAMAGE_MACHINE, Screens.Damage::new);
		HandledScreens.register(ModScreens.HYPER_COMPRESSION_MACHINE, Screens.Converter::new);
		HandledScreens.register(ModScreens.MATERIAL_ENCODING_MACHINE, Screens.Converter::new);
		HandledScreens.register(ModScreens.PROCESSING_EXPERIMENT, Screens.Processing::new);
		HandledScreens.register(ModScreens.RECONSTITUTION_TABLE, Screens.ReconstitutionTable::new);
		HandledScreens.register(ModScreens.CRAFTING_MACHINE, Screens.Crafter::new);
		HandledScreens.register(ModScreens.RECONSTITUTION_MACHINE, Screens.Crafter::new);
		HandledScreens.register(ModScreens.BATTERY_BANK, Screens.Energy::new);
		HandledScreens.register(ModScreens.GENERATOR, Screens.Energy::new);
		HandledScreens.register(ModScreens.CONTAINER, Screens.Storage::new);
		HandledScreens.register(ModScreens.CATALOG, Screens.Storage::new);
		HandledScreens.register(ModScreens.HANDIWORK_MACHINE, Screens.Handiwork::new);
		HandledScreens.register(ModScreens.FURNACE_MACHINE, Screens.Work::new);
		HandledScreens.register(ModScreens.PLACING_MACHINE, Screens.Placing::new);
		HandledScreens.register(ModScreens.DRUG_MACHINE, Screens.Drug::new);
		HandledScreens.register(ModScreens.ITEM_BRIDGE, Screens.Bridge::new);
		HandledScreens.register(ModScreens.POWER_BRIDGE, Screens.Bridge::new);
		HandledScreens.register(ModScreens.FILTER, Screens.Filter::new);
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.ITEM_TUBE, RenderLayer.getTranslucent());
		ModBlocks.OPENWORK.forEach(b -> BlockRenderLayerMap.INSTANCE.putBlock(b, RenderLayer.getCutout()));
		// only the water of the first one is tinted; index 0 is what the bits of a broken block ask for
		ColorProviderRegistry.BLOCK.register((state, world, pos, tint) -> tint != 1 ? -1 : world != null && pos != null ? BiomeColors.getWaterColor(world, pos) : 0x3F76E4, ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
		JointModel.register();
		BlockEntityRendererFactories.register(ModBlocks.STORAGE_BE, ContainerRenderer::new);
		DataHighlights.register();
		HazardView.register();
		SplitView.register();
		ModBlocks.GLYPHS.forEach(b -> BlockRenderLayerMap.INSTANCE.putBlock(b, RenderLayer.getCutout()));
		EntityRendererRegistry.register(ModBlocks.GATEWAY_RESIDUE, EmptyEntityRenderer::new);
		EntityRendererRegistry.register(ModBlocks.ORANGE_MOTE, OrangeMoteRenderer::new);
		for (Block b : new Block[]{ModBlocks.GLITCHED_RESIDUE, ModBlocks.THAUMIC_RESIDUE}) BlockRenderLayerMap.INSTANCE.putBlock(b, RenderLayer.getTranslucent());
		FastfootRenderer.register();
		TypeBlueBeingRenderer.register();
		TubeTrips.register();
		BridgeTrailView.register();
		BlueprintView.register();
		HullRenderer.register();
		BlockRenderLayerMap.INSTANCE.putBlock(ModBlocks.IRON_HEART_CORE, RenderLayer.getCutout());
		HeartRenderer.register();
		HeartPull.register();
		ObeliskMemory.register();
		StairCopies.register();
		OwnLift.register();
		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			Integer energy = stack.get(ModComponents.ENERGY);
			if (energy != null && !(stack.getItem() instanceof BatteryItem)) lines.add(1, Text.translatable("tooltip.paratech.stored", Power.text(energy)).formatted(Formatting.AQUA));
		});
	}
}
