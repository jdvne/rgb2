package org.devines.paratech.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryOps;
import net.minecraft.server.world.ServerWorld;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.PerpetualMotionBlock;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ReconstitutionRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The part of {@link Selftest} for crafting ingredients, and recipes that need several kinds of data. */
final class MaterialChecks {
	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		data(world, check);
		crafts(world, check);
		quantum(rig.apply("quantum_recipes", 0), check);
		frames(rig.apply("gearbox_frames", 0), check);
		wired(rig.apply("quantum_recipes", 0), check);
	}

	/** How recipes read the data they need: none, one, or a list, of which a tool must have everything. */
	private static void data(ServerWorld world, BiConsumer<Boolean, String> check) {
		check.accept(recipe(world, null).data().isEmpty() && recipe(world, "\"memetics_1\"").data().equals(List.of(AnomalyData.MEMETICS_1)), "a recipe needs no data, or one kind");
		ReconstitutionRecipe both = recipe(world, "[\"memetics_1\", \"thaumaturgy_1\"]");
		check.accept(both.data().equals(List.of(AnomalyData.MEMETICS_1, AnomalyData.THAUMATURGY_1)), "or a list of them");
		check.accept(!makes(both, world) && !makes(both, world, AnomalyData.MEMETICS_2) && !makes(both, world, AnomalyData.THAUMATURGY_1), "one of two kinds isn't enough");
		check.accept(makes(both, world, AnomalyData.MEMETICS_1, AnomalyData.THAUMATURGY_1) && makes(both, world, AnomalyData.values()), "a tool with both is, and higher tiers do");
		check.accept(makes(recipe(world, null), world), "a recipe without data needs no tool");
	}

	private static ReconstitutionRecipe recipe(ServerWorld world, String data) {
		JsonObject json = JsonParser.parseString("{\"pattern\": [\"   \", \" k \", \"   \"], \"key\": {\"k\": \"minecraft:dirt\"}, \"result\": {\"id\": \"minecraft:stone\"}}").getAsJsonObject();
		if (data != null) json.add("data", JsonParser.parseString(data));
		return ReconstitutionRecipe.CODEC.codec().parse(RegistryOps.of(JsonOps.INSTANCE, world.getRegistryManager()), json).getOrThrow();
	}

	private static boolean makes(ReconstitutionRecipe recipe, ServerWorld world, AnomalyData... data) {
		List<ItemStack> grid = new ArrayList<>(java.util.Collections.nCopies(13, ItemStack.EMPTY));
		grid.set(4, new ItemStack(Items.DIRT));
		return recipe.matches(new GridInput(grid, DataToolItem.data(ModItems.tool(data))), world);
	}

	private static void crafts(ServerWorld world, BiConsumer<Boolean, String> check) {
		Object[] key = {'I', Items.IRON_INGOT, 'v', ModItems.ELECTRONUM_COIL, 'C', ModItems.CARBON_STEEL_COG, 'M', ModItems.BASIC_MACHINE_CORE,
			'i', sheet("iron"), 's', sheet("carbon_steel"), 'e', sheet("electronum"), 'g', sheet("gold"), 'c', sheet("copper"),
			'x', Rigs.named("encoded_iron_ingot", 1).getItem(), 'y', Rigs.named("encoded_carbon_steel_ingot", 1).getItem(), 'b', ModItems.IRON_GEARBOX, 'B', ModItems.STEEL_GEARBOX};
		Object[] crafts = {"IvICMCIvI", ModItems.COMPLEX_MACHINE_CORE, "iiisssiii", ModItems.DURABLE_PLATING, "eeegggccc", ModItems.ELECTRONIC_PLATING,
			"xbxbibxbx", ModBlocks.IRON_GEARBOX_FRAME.asItem(), "yByBsByBy", ModBlocks.STEEL_GEARBOX_FRAME.asItem()};
		for (int i = 0; i < crafts.length; i += 2) {
			ItemStack out = Selftest.craft(world, (String) crafts[i], key);
			check.accept(out.isOf((Item) crafts[i + 1]) && out.getCount() == 1, crafts[i] + " crafts one " + crafts[i + 1] + ", got " + out);
		}
	}

	/** Ordinary blocks to stand or build with: dug with any pickaxe, and not by hand. */
	private static void frames(Rig r, BiConsumer<Boolean, String> check) {
		for (int side : new int[]{-2, 2}) {
			BlockState frame = r.get(4, side, 0);
			check.accept(frame.isOf(side < 0 ? ModBlocks.IRON_GEARBOX_FRAME : ModBlocks.STEEL_GEARBOX_FRAME) && frame.isOpaqueFullCube() && frame.isToolRequired() && new ItemStack(Items.WOODEN_PICKAXE).isSuitableFor(frame), frame + " is a full block that takes a pickaxe");
			var drops = Block.getDroppedStacks(frame, r.world, r.at(4, side, 0), null, null, new ItemStack(Items.WOODEN_PICKAXE));
			check.accept(drops.size() == 1 && drops.getFirst().isOf(frame.getBlock().asItem()) && drops.getFirst().getCount() == 1, frame + " drops itself, got " + drops);
		}
	}

	private static Item sheet(String metal) { return Rigs.named("hyper_compressed_" + metal + "_sheet", 1).getItem(); }

	/** Each table makes its item with the data it has, and nothing without. */
	private static void quantum(Rig r, BiConsumer<Boolean, String> check) {
		Item[] made = {ModItems.QUANTUM_COIL, ModBlocks.PERPETUAL_MOTION_GENERATOR_5.asItem(), ModBlocks.PERPETUAL_MOTION_GENERATOR_6.asItem(), ModBlocks.PERPETUAL_MOTION_GENERATOR_7.asItem(), ModBlocks.PERPETUAL_MOTION_GENERATOR_8.asItem(), ModBlocks.PROCESSING_EXPERIMENT_2.asItem()};
		for (int i = 0; i < made.length; i++) {
			ReconstitutionTableBlockEntity table = r.be(4, Rigs.table(i), 0, ReconstitutionTableBlockEntity.class);
			check.accept(table.preview().isOf(made[i]) && table.preview().getCount() == 1, made[i] + " is made with " + Rigs.QUANTUM_DATA[i] + ", got " + table.preview());
			table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, new ItemStack(ModItems.ANOMALOUS_DATA_TOOL));
			check.accept(table.preview().isEmpty(), "and not without it");
		}
	}

	/** The biggest generators at one end of a run of Electronum Wire, a battery bank at the other: all of it arrives. */
	private static void wired(Rig r, BiConsumer<Boolean, String> check) {
		for (int i = 4; i < Rigs.GENERATORS.size(); i++) {
			r.clear(1, 6, -5, 5, 4);
			r.set(4, -4, 0, Rigs.GENERATORS.get(i));
			for (int side = -3; side <= 3; side++) r.set(4, side, 0, ModBlocks.ELECTRONUM_WIRE);
			r.set(4, 4, 0, ModBlocks.ELECTRONUM_BATTERY_BANK);
			int rate = ((PerpetualMotionBlock) Rigs.GENERATORS.get(i)).perTick, ticks = Math.min(100, Rf.BANK_MAX / rate);   // no longer than the bank has room
			Rig.fastForward(r.world, r.at(4, 0, 0), 8, ticks);
			int bank = r.be(4, 4, 0, MachineBlockEntity.class).getEnergy(), left = r.be(4, -4, 0, MachineBlockEntity.class).getEnergy();
			check.accept(bank + left == ticks * rate && bank >= (ticks - Rf.PULSE) * rate, "wire and a bank take all of generator " + (i + 1) + "'s " + rate + " RF a tick, got " + bank + " and " + left + " left");
		}
	}

	private MaterialChecks() {}
}
