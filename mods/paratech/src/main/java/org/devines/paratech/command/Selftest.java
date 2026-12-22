package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Language;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.machine.AlloyFurnaceBlockEntity;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.machine.SpawnerGeneratorBlock;
import org.devines.paratech.power.BatteryItem;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeEnd;
import org.devines.paratech.world.ModWorld;
import org.devines.paratech.world.StaircaseLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** /paratech selftest: builds the rigs high over spawn, runs them, and checks the rules. Prints PARATECH_SELFTEST PASS/FAIL. */
public final class Selftest {
	/** Synergies add their own checks here. */
	public static final List<BiConsumer<ServerWorld, BiConsumer<Boolean, String>>> EXTRA_CHECKS = new ArrayList<>();

	static int run(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		ServerWorld world = src.getServer().getOverworld();
		BlockPos base = world.getSpawnPos().withY(250).add(0, 0, 40);
		int[] slot = {0};
		List<Rig> built = new ArrayList<>();
		BiFunction<String, Integer, Rig> rig = (name, ticks) -> {
			Rig r = new Rig(world, base.east(30 * slot[0]++), Direction.SOUTH);
			built.add(r);
			Rigs.build(r, name);
			if (ticks > 0) Rig.fastForward(world, r.at(5, 0, 0), 10, ticks);
			return r;
		};
		try {
			recipes(world, check);
			machines(rig, check);
			storage(rig, check);
			registries(world, check);
			staircase(rig.apply("staircase", 0), check);
			drones(world, rig.apply("drones", 0), check);
			for (var extra : EXTRA_CHECKS) extra.accept(world, check);
		} finally {
			for (Rig r : built) {
				for (BlockPos p : BlockPos.iterate(r.at(-1, 12, -Rigs.STAIRCASE_DEPTH - 1), r.at(26, -16, 18))) if (!world.getBlockState(p).isAir()) {
					if (world.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
					world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
				}
				for (Entity e : world.getOtherEntities(null, new Box(r.at(12, 0, 0)).expand(20, 60, 20))) if (!e.isPlayer()) e.discard();
			}
		}
		String result = failures.isEmpty() ? "PARATECH_SELFTEST PASS (" + checks[0] + " checks)" : "PARATECH_SELFTEST FAIL: " + String.join("; ", failures.stream().distinct().limit(12).toList());
		Paratech.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	// ---- recipes --------------------------------------------------------------------------------------------------

	private static Item alloy(ServerWorld world, Item... in) {
		GridInput input = new GridInput(Arrays.stream(in).map(ItemStack::new).toList());
		return world.getRecipeManager().getFirstMatch(ModRecipes.ALLOYING, input, world).map(r -> r.value().result().getItem()).orElse(Items.AIR);
	}

	/** A 3x3 pattern of items; '.' is empty. */
	private static ItemStack craft(ServerWorld world, String cells, Object... key) {
		List<ItemStack> grid = new ArrayList<>();
		for (char c : cells.toCharArray()) {
			ItemStack s = ItemStack.EMPTY;
			for (int i = 0; i < key.length; i += 2) if ((char) key[i] == c) s = new ItemStack((net.minecraft.item.ItemConvertible) key[i + 1]);
			grid.add(s);
		}
		CraftingRecipeInput in = CraftingRecipeInput.create(3, 3, grid);
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private static void recipes(ServerWorld world, BiConsumer<Boolean, String> check) {
		check.accept(alloy(world, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.IRON_INGOT) == ModItems.ELECTRONUM_INGOT, "copper, iron and gold alloy into electronum in any order");
		check.accept(alloy(world, Items.IRON_INGOT, Items.COAL) == ModItems.CARBON_STEEL_INGOT, "iron and coal alloy into carbon steel");
		check.accept(alloy(world, Items.REDSTONE, Items.OBSIDIAN, Items.LAPIS_LAZULI) == ModItems.BLURITE_INGOT, "obsidian, lapis and redstone alloy into blurite");
		check.accept(alloy(world, ModItems.SCRANTONUM_INGOT, Items.NETHERITE_INGOT) == ModItems.BALANCE_INGOT, "scrantonum and netherite alloy into balance");
		check.accept(alloy(world, Items.IRON_INGOT, Items.COPPER_INGOT) == Items.AIR && alloy(world, Items.IRON_INGOT, Items.COAL, Items.DIRT) == Items.AIR, "a missing or extra ingredient alloys nothing");
		for (RecipeType<? extends net.minecraft.recipe.AbstractCookingRecipe> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
			ItemStack shell = cook(world, type, ModBlocks.DRONE_SHELL.asItem()), part = cook(world, type, ModBlocks.DRONE_COMPONENT.asItem());
			check.accept(shell.isOf(ModItems.SCRANTONUM_NUGGET) && shell.getCount() == 3, "a drone shell cooks into 3 nuggets, got " + shell);
			check.accept(part.isOf(ModItems.SCRANTONUM_INGOT) && part.getCount() == 1, "a drone component cooks into 1 ingot, got " + part);
		}
		Object[] key = {'I', Items.IRON_INGOT, 'C', Items.COPPER_INGOT, 'S', ModItems.SCRANTONUM_INGOT, 'E', ModItems.ELECTRONUM_INGOT, 'T', ModItems.CARBON_STEEL_INGOT, 'G', Items.GLASS, '/', Items.STICK};
		check.accept(craft(world, "ICICSCICI", key).isOf(ModBlocks.RECONSTITUTION_TABLE.asItem()), "the reconstitution table crafts");
		check.accept(craft(world, "GGGESEITI", key).isOf(ModItems.ANOMALOUS_DATA_TOOL), "the data tool crafts");
		check.accept(craft(world, "...TGT...", key).isOf(ModBlocks.ITEM_TUBE.asItem()), "item tubes craft");
		check.accept(craft(world, "C.C./.C.C", key).isOf(ModItems.COPPER_COIL), "a copper coil crafts");
		check.accept(craft(world, ".I.I.I.I.", key).isOf(ModItems.IRON_COG), "an iron cog crafts");
		// every item of ours can be had: from a recipe, or by mining a drone
		var made = new java.util.HashSet<Item>(List.of(ModBlocks.DRONE_SHELL.asItem(), ModBlocks.DRONE_COMPONENT.asItem()));
		int ours = 0;
		for (var r : world.getRecipeManager().values()) {
			if (!r.id().getValue().getNamespace().equals(Paratech.MOD_ID)) continue;
			ours++;
			for (var d : r.value().getDisplays()) made.add(d.result().getFirst(net.minecraft.recipe.display.SlotDisplayContexts.createParameters(world)).getItem());
			if (r.value() instanceof org.devines.paratech.recipe.AlloyRecipe a) made.add(a.result().getItem());
			if (r.value() instanceof org.devines.paratech.recipe.ReconstitutionRecipe a) made.add(a.result().getItem());
		}
		check.accept(ours == 37, "all 37 recipes load, got " + ours);
		for (Item i : Registries.ITEM) if (Registries.ITEM.getId(i).getNamespace().equals(Paratech.MOD_ID)) check.accept(made.contains(i), "no way to make " + i);
	}

	@SuppressWarnings("unchecked")
	private static ItemStack cook(ServerWorld world, RecipeType<? extends net.minecraft.recipe.AbstractCookingRecipe> type, Item item) {
		SingleStackRecipeInput in = new SingleStackRecipeInput(new ItemStack(item));
		return world.getRecipeManager().getFirstMatch((RecipeType<net.minecraft.recipe.AbstractCookingRecipe>) type, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	// ---- machines -------------------------------------------------------------------------------------------------

	private static void machines(BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		Rig r = rig.apply("alloy", 400);
		AlloyFurnaceBlockEntity furnace = r.be(4, 0, 0, AlloyFurnaceBlockEntity.class);
		ItemStack out = furnace.getStack(AlloyFurnaceBlockEntity.SLOT_OUTPUT);
		check.accept(out.isOf(ModItems.ELECTRONUM_INGOT) && out.getCount() == 2, "two alloys in 20 s, got " + out);
		check.accept(furnace.inputs().stream().allMatch(s -> s.getCount() == 6), "each alloy uses one of each");
		check.accept(furnace.getStack(AlloyFurnaceBlockEntity.SLOT_FUEL).isOf(Items.BUCKET), "lava leaves its bucket");
		check.accept(!furnace.isValid(AlloyFurnaceBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL)), "coal is no fuel");

		r = rig.apply("table", 0);
		ReconstitutionTableBlockEntity table = r.be(4, 0, 0, ReconstitutionTableBlockEntity.class);
		check.accept(table.preview().isOf(ModBlocks.PERPETUAL_MOTION_GENERATOR_1.asItem()), "the table offers a perpetual motion generator");
		ItemStack tool = table.getStack(ReconstitutionTableBlockEntity.SLOT_DATA).copy();
		table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, new ItemStack(ModItems.ANOMALOUS_DATA_TOOL));
		check.accept(table.preview().isEmpty(), "without the data there is no recipe");
		table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, tool);
		table.consume();
		check.accept(DataToolItem.has(table.getStack(ReconstitutionTableBlockEntity.SLOT_DATA), AnomalyData.PERPETUAL_MOTION_1), "the data tool isn't used up");
		check.accept(table.getStack(9).isOf(Items.BUCKET) && table.getStack(0).isEmpty(), "water buckets come back empty, the rest is used");

		r = rig.apply("data", 0);
		check.accept(AnomalyData.of(r.get(6, -5, 0)) == AnomalyData.PERPETUAL_MOTION_1 && AnomalyData.of(r.get(6, -6, 0)) == null, "flowing water holds data, still water none");
		check.accept(AnomalyData.of(r.get(6, -1, 0)) == AnomalyData.FORMATION_1 && AnomalyData.of(r.get(6, 2, 0)) == AnomalyData.SPATIAL_1
			&& AnomalyData.of(r.get(6, 5, 0)) == AnomalyData.PERPETUAL_MOTION_2, "spawner, loop and generator hold their data");
		ItemStack blank = new ItemStack(ModItems.ANOMALOUS_DATA_TOOL);
		check.accept(DataToolItem.record(blank, List.of(AnomalyData.FORMATION_1)) && !DataToolItem.record(blank, List.of(AnomalyData.FORMATION_1)), "data records once");

		r = rig.apply("power", 200);
		MachineBlockEntity bank = r.be(4, 0, 0, MachineBlockEntity.class);
		int charged = BatteryItem.getEnergy(bank.getStack(0)), drained = BatteryItem.getEnergy(bank.getStack(1));
		int made = 200 * Rf.MOTION_PER_TICK, held = r.be(4, -1, 0, MachineBlockEntity.class).getEnergy();
		check.accept(drained == 0, "the bank empties a battery, left " + drained);
		check.accept(bank.getEnergy() + charged + held == Rf.BATTERY_MAX + made, "no RF appears or goes missing: " + bank.getEnergy() + " + " + charged + " + " + held);

		r = rig.apply("spawner", 200);
		bank = r.be(6, 6, 0, MachineBlockEntity.class);
		int active = 0, inside = 0;
		for (int i = 1; i <= 5; i++) { if (r.get(6, i, 0).get(SpawnerGeneratorBlock.ACTIVE)) active++; inside += r.be(6, i, 0, MachineBlockEntity.class).getEnergy(); }
		check.accept(active == 4, "four of five spawner generator blocks are in the spawner's space, got " + active);
		int total = bank.getEnergy() + inside, want = 4 * Rf.SPAWNER_PER_TICK * 199;
		check.accept(bank.getEnergy() > 0 && Math.abs(total - want) <= 4 * Rf.SPAWNER_PER_TICK * 2, "four blocks make 400 RF a tick, got " + total + " of " + want);

		r = rig.apply("crafting", 20 * 20);
		CrafterBlockEntity crafter = r.be(4, -1, 0, CrafterBlockEntity.class);
		check.accept(crafter.result().isOf(Items.STICK), "the pattern makes sticks");
		int sticks = r.be(4, 1, 0, ChestBlockEntity.class).count(Items.STICK) + crafter.getStack(crafter.slotOutput).getCount();
		check.accept(sticks >= 32 && sticks % 4 == 0, "planks become sticks through the tubes, got " + sticks);
		check.accept(!crafter.isValid(1, new ItemStack(Items.OAK_PLANKS)) && !crafter.isValid(0, new ItemStack(Items.DIRT)), "stock slots only take their pattern's item");
		int planks = r.be(4, -3, 0, ChestBlockEntity.class).count(Items.OAK_PLANKS) + crafter.getStack(0).getCount() + crafter.getStack(3).getCount();
		check.accept(planks + sticks / 2 == 64, "two planks per four sticks: " + planks + " planks, " + sticks + " sticks");

		r = rig.apply("machine", 100);
		crafter = r.be(4, 0, 0, CrafterBlockEntity.class);
		check.accept(crafter.getStack(crafter.slotOutput).isOf(ModBlocks.SPAWNER_GENERATOR.asItem()), "the reconstitution machine makes spawner generators");
		check.accept(!crafter.getStack(crafter.slotData).isEmpty(), "and keeps its data tool");
	}

	private static void storage(BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		Rig r = rig.apply("storage", 0);
		StorageBlockEntity slot = r.be(4, -2, 0, StorageBlockEntity.class), catalog = r.be(4, 0, 0, StorageBlockEntity.class), barrel = r.be(4, 2, 0, StorageBlockEntity.class);
		check.accept(slot.quickInsert(new ItemStack(Items.COBBLESTONE, 64)) == 24, "a slot container stops at 64");
		check.accept(slot.quickInsert(new ItemStack(Items.DIRT)) == 0, "a slot container takes one kind");
		for (int i = 0; i < 80; i++) barrel.quickInsert(new ItemStack(Items.COBBLESTONE, 64));
		check.accept(barrel.entries.getFirst().amount == 4096, "a barrel container holds 64 stacks, got " + barrel.entries.getFirst().amount);
		check.accept(catalog.entries.size() == 64 && catalog.quickInsert(new ItemStack(Items.ENDER_PEARL)) == 0, "a catalog only takes what it is set to");
		check.accept(catalog.entries.get(10).put(new ItemStack(Items.ENDER_PEARL, 16), 16) == 16, "setting a catalog entry by hand");
		StorageBlockEntity.Entry pearls = catalog.entries.get(10);
		pearls.take(16);
		check.accept(pearls.amount == 0 && pearls.variant.isOf(Items.ENDER_PEARL), "an emptied catalog entry stays set");
		check.accept(!catalog.entries.get(11).assign(pearls.variant), "no kind is set twice");

		r = rig.apply("tubes", 400);
		StorageBlockEntity iron = r.be(6, 0, 0, StorageBlockEntity.class);
		ChestBlockEntity rest = r.be(4, 2, 0, ChestBlockEntity.class), from = r.be(4, -3, 0, ChestBlockEntity.class);
		check.accept(iron.entries.getFirst().variant.isOf(Items.IRON_INGOT) && iron.entries.getFirst().amount > 0, "the filtered branch gets iron, got " + iron.entries.getFirst().variant);
		check.accept(rest.count(Items.DIRT) == 32 && rest.count(Items.GOLD_INGOT) == 32 && from.isEmpty(), "the rest reaches the chest");
		check.accept(iron.entries.getFirst().amount + rest.count(Items.IRON_INGOT) == 32, "no iron goes missing");
		check.accept(r.get(4, -2, 0).get(TubeBlock.ENDS.get(r.right.getOpposite())) == TubeEnd.EXTRACT && r.get(4, -2, 0).get(TubeBlock.ENDS.get(r.right)) == TubeEnd.TUBE, "tube ends");
		check.accept(r.get(5, 0, 0).get(TubeBlock.FILTERED), "a filtered tube shows it");
	}

	// ---- the world ------------------------------------------------------------------------------------------------

	private static void staircase(Rig r, BiConsumer<Boolean, String> check) {
		// layout space of a rig facing south: x = east = -right, z = forward from the ground floor block (8, 0, -1)
		java.util.function.Function<BlockPos, BlockState> at = p -> r.world.getBlockState(r.at(8 + p.getZ(), -p.getX(), -1 - p.getY()));
		boolean repeats = true;
		for (int x = -1; x <= 5; x++) for (int z = -1; z <= 10; z++) for (int d = 14; d < 34; d++) {
			BlockState a = StaircaseLayout.at(x, z, d), b = StaircaseLayout.at(x, z, d + StaircaseLayout.PERIOD);
			// from the lifted player's eyes (d 26-29) down nothing but the loop itself may differ
			// (the fill under the last flight is out of sight behind its steps)
			boolean buried = x != 2 && z >= 2 && z <= 7 && b.isOpaqueFullCube() && StaircaseLayout.at(x, z, d + StaircaseLayout.PERIOD - 1).isOpaqueFullCube();
			if (a != b && !buried && !b.isOf(ModBlocks.SPATIAL_LOOP) && d + StaircaseLayout.PERIOD <= 42) repeats = false;
		}
		check.accept(repeats, "the staircase repeats every turn");
		int loops = 0;
		boolean walls = true, dark = true;
		for (int d = 1; d <= StaircaseLayout.BOTTOM; d++) for (int x = -1; x <= 5; x++) for (int z = -1; z <= 10; z++) {
			BlockState s = at.apply(new BlockPos(x, d, z));
			if (s.isOf(ModBlocks.SPATIAL_LOOP)) loops++;
			if ((x == -1 || x == 5 || z == -1 || z == 10) && !s.isOpaqueFullCube()) walls = false;
			if (s.getLuminance() > 0) dark = false;
		}
		check.accept(loops == 6, "six loop blocks fill the doorway, got " + loops);
		check.accept(walls, "the shaft is closed all round");
		check.accept(dark, "nothing inside gives light");
		check.accept(at.apply(new BlockPos(0, -1, -1)).isOf(Blocks.IRON_DOOR), "an iron door on the hut");
		// walk it: from the door to the bottom landing there is always a step with headroom
		check.accept(walkable(at), "the stairs can be walked to the bottom");
		BlockPos beside = r.at(8 + 10, -2, -1 - 40);
		r.world.setBlockState(beside, Blocks.AIR.getDefaultState());
		int left = 0;
		for (int d = 39; d <= 41; d++) for (int z = 8; z <= 9; z++) if (at.apply(new BlockPos(2, d, z)).isOf(ModBlocks.SPATIAL_LOOP)) left++;
		check.accept(left == 0, "breaking a wall beside the loop clears it, " + left + " left");
		var structure = r.world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(RegistryKey.of(RegistryKeys.STRUCTURE, Paratech.id("paraspatial_staircase")));
		check.accept(structure != null && Arrays.stream(SpawnGroup.values()).allMatch(g -> structure.getStructureSpawns().containsKey(g) && structure.getStructureSpawns().get(g).spawns().isEmpty()), "nothing spawns in a staircase");
	}

	/** Flood from the top landing, one block sideways and at most one up or down at a time. */
	private static boolean walkable(java.util.function.Function<BlockPos, BlockState> at) {
		var queue = new java.util.ArrayDeque<BlockPos>(List.of(new BlockPos(0, 0, 0)));
		var seen = new java.util.HashSet<>(queue);
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			if (p.getY() == StaircaseLayout.BOTTOM) return true;
			for (Direction dir : Direction.Type.HORIZONTAL) for (int dy = -1; dy <= 1; dy++) {
				BlockPos n = p.offset(dir).up(dy); // y counts down here
				if (n.getX() < 0 || n.getX() > 4 || n.getZ() < 0 || n.getZ() > 9 || seen.contains(n)) continue;
				BlockState floor = at.apply(n);
				if (floor.isAir() || floor.isOf(ModBlocks.SPATIAL_LOOP) || !open(at.apply(n.down())) || !open(at.apply(n.down(2)))) continue;
				seen.add(n);
				queue.add(n);
			}
		}
		return false;
	}

	private static boolean open(BlockState s) { return s.isAir() || s.isOf(ModBlocks.SPATIAL_LOOP) || s.isOf(Blocks.STONE_BUTTON); }

	private static void drones(ServerWorld world, Rig r, BiConsumer<Boolean, String> check) {
		int shells = 0, parts = 0, small = 0;
		for (int f = 1; f <= 24; f++) for (int u = 0; u <= 14; u++) for (int right = -10; right <= 14; right++) {
			BlockState s = r.get(f, right, u);
			if (right > 8 && f < 10 && ParatechCommand.isDrone(s)) small++;
			else if (s.isOf(ModBlocks.DRONE_SHELL)) shells++;
			else if (s.isOf(ModBlocks.DRONE_COMPONENT)) parts++;
		}
		check.accept(shells > 80 && parts > 10, "a large drone has a shell and components, got " + shells + " and " + parts);
		check.accept(small > 20 && small < shells / 2, "a small drone is much smaller, got " + small);
		// scrap: only among stone in the bottom layers, never in place of bedrock
		BlockPos low = world.getSpawnPos().withY(world.getBottomY());
		int bedrock = 0, after = 0, scrap = 0;
		int[] counts = count(world, low);
		bedrock = counts[0];
		int before = counts[1];
		for (int i = 0; i < 20; i++) ModWorld.DRONE_SCRAP.generateIfValid(DefaultFeatureConfig.INSTANCE, world, world.getChunkManager().getChunkGenerator(), world.getRandom(), low.add(world.getRandom().nextInt(12), 0, world.getRandom().nextInt(12)));
		counts = count(world, low);
		after = counts[0];
		scrap = counts[1] - before;
		check.accept(bedrock == after, "scrap never replaces bedrock");
		check.accept(scrap > 5, "scrap generates among the bedrock, got " + scrap);
		for (BlockPos p : BlockPos.iterate(low.add(-2, 0, -2), low.add(14, 6, 14))) if (ParatechCommand.isDrone(world.getBlockState(p))) world.setBlockState(p, Blocks.DEEPSLATE.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	/** Bedrock and drone blocks around the bottom of spawn. */
	private static int[] count(ServerWorld world, BlockPos low) {
		int[] n = new int[2];
		for (BlockPos p : BlockPos.iterate(low.add(-2, 0, -2), low.add(14, 6, 14))) {
			BlockState s = world.getBlockState(p);
			if (s.isOf(Blocks.BEDROCK)) n[0]++;
			if (ParatechCommand.isDrone(s)) n[1]++;
		}
		return n;
	}

	private static void registries(ServerWorld world, BiConsumer<Boolean, String> check) {
		var reg = world.getRegistryManager();
		for (String s : List.of("dead_large_drone", "paraspatial_staircase")) check.accept(reg.getOrThrow(RegistryKeys.STRUCTURE).containsId(Paratech.id(s)), "structure " + s + " loads");
		for (String f : List.of("dead_small_drone", "drone_scrap")) check.accept(reg.getOrThrow(RegistryKeys.PLACED_FEATURE).containsId(Paratech.id(f)), "feature " + f + " loads");
		for (Block b : List.of(ModBlocks.DRONE_SHELL, ModBlocks.DRONE_COMPONENT)) check.accept(b.getDefaultState().isIn(BlockTags.NEEDS_DIAMOND_TOOL), b + " needs a diamond pickaxe");
		check.accept(ModBlocks.DRONE_SHELL.getHardness() > 3 * ModBlocks.DRONE_COMPONENT.getHardness(), "shells mine slower than components");
		for (Block b : Registries.BLOCK) {
			if (!Registries.BLOCK.getId(b).getNamespace().equals(Paratech.MOD_ID) || b == ModBlocks.SPATIAL_LOOP) continue;
			check.accept(Language.getInstance().hasTranslation(b.getTranslationKey()), "no name for " + b);
			check.accept(b.getDefaultState().isIn(BlockTags.PICKAXE_MINEABLE), b + " mines with a pickaxe");
			check.accept(b.getLootTableKey().isPresent() && world.getServer().getReloadableRegistries().getLootTable(b.getLootTableKey().get()) != net.minecraft.loot.LootTable.EMPTY, b + " drops nothing");
		}
		for (Item i : Registries.ITEM) if (Registries.ITEM.getId(i).getNamespace().equals(Paratech.MOD_ID)) check.accept(Language.getInstance().hasTranslation(i.getTranslationKey()), "no name for " + i);
		// a machine keeps its charge as an item
		ItemStack bank = new ItemStack(ModBlocks.ELECTRONUM_BATTERY_BANK);
		bank.set(ModComponents.ENERGY, 1234);
		check.accept(bank.getOrDefault(ModComponents.ENERGY, 0) == 1234, "a bank item holds its charge");
	}

	private Selftest() {}
}
