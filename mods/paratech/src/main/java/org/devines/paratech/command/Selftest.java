package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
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
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import org.devines.packcore.Sections;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.data.DataToolLook;
import org.devines.paratech.machine.AlloyFurnaceBlock;
import org.devines.paratech.machine.AlloyFurnaceBlockEntity;
import org.devines.paratech.machine.AlloyMachineBlockEntity;
import org.devines.paratech.machine.BreakingMachineBlockEntity;
import org.devines.paratech.machine.ConverterBlockEntity;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.GatewayBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlock;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.machine.SpawnerGeneratorBlock;
import org.devines.paratech.power.BatteryItem;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeEnd;
import org.devines.paratech.world.Drones;
import org.devines.paratech.world.GatewayResidue;
import org.devines.paratech.world.ModWorld;
import org.devines.paratech.world.ObeliskBlock;
import org.devines.paratech.world.ObeliskLayout;
import org.devines.paratech.world.StaircaseLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** /paratech selftest: what needs no terrain of its own (that is {@link WorldgenChecks}). Builds the rigs high over spawn, runs them, and checks the rules. Prints PARATECH_SELFTEST PASS/FAIL. */
public final class Selftest {
	/** Synergies add their own checks here. */
	public static final List<BiConsumer<ServerWorld, BiConsumer<Boolean, String>>> EXTRA_CHECKS = new ArrayList<>();

	static int run(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		Sections section = new Sections(Paratech.LOGGER, "paratech", check);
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
			section.run("recipes", () -> { recipes(world, check); PowerDisplayChecks.run(world, check); });
			// these two first: entities are only found close to spawn, where chunks stay loaded
			section.run("capture", () -> capture(rig.apply("monsters", 0), check));
			section.run("gateway", () -> gateway(rig.apply("gateway", 0), check));
			section.run("type blue", () -> TypeBlueSelftest.run(world, check)); // over spawn too
			section.run("iron heart", () -> IronHeartChecks.run(world, check)); // and this
			section.run("spills", () -> MachineSelftest.run(world, base.west(30), check));
			section.run("machines", () -> machines(rig, check));
			section.run("motion", () -> motion(rig, check));
			section.run("alloy machine", () -> alloyMachine(rig.apply("alloy_machine", 400), check));
			section.run("breaking", () -> breaking(rig.apply("breaking", 40), check));
			section.run("breaking filter", () -> FilterChecks.run(rig.apply("breaking_filter", 40), check));
			section.run("processing", () -> processing(rig, check));
			section.run("processing 2", () -> Processing2Checks.run(world, rig, check));
			section.run("compression", () -> compression(rig.apply("compression", 5 * Rf.COMPRESS_TICKS + 80), check));
			section.run("encoding", () -> encoding(rig.apply("encoding", 5 * Rf.ENCODE_TICKS + 80), check));
			section.run("storage", () -> storage(rig, check));
			section.run("library", () -> LibraryChecks.run(world, rig, check));
			section.run("registries", () -> registries(world, check));
			section.run("staircase", () -> staircase(rig.apply("staircase", 0), check));
			section.run("drones", () -> drones(world, rig.apply("drones", 0), check));
			section.run("obelisk", () -> obelisk(rig.apply("obelisk", 0), check));
			section.run("memetics", () -> MemeticSelftest.run(world, rig, check));
			section.run("fastfoot", () -> FastfootChecks.run(rig.apply("fastfoot", 0), rig.apply("fastfoot_swim", 0), rig.apply("fastfoot_pool", 0), check));
			section.run("data", () -> DataChecks.run(world, check));
			section.run("amnestics", () -> AmnesticSelftest.run(world, rig, check));
			section.run("class E", () -> ClassESelftest.run(world, rig, check));
			section.run("glyph experiment", () -> GlyphExperimentSelftest.run(world, rig, check));
			section.run("blast", () -> BlastSelftest.run(world, rig, check));
			section.run("materials", () -> MaterialChecks.run(world, rig, check));
			section.run("containment", () -> ContainmentChecks.run(rig.apply("containment", 0), check));
			section.run("paintings", () -> PaintingChecks.run(rig.apply("blocker", 0), check));   // for its place: the wall replaces that rig
			section.run("armor", () -> ArmorChecks.run(world, check));
			section.run("tools", () -> ToolChecks.run(rig.apply("tools", 0), check));
			section.run("clicking", () -> ClickChecks.run(rig.apply("handiwork_blocks", 0), check));
			section.run("bank 2", () -> BankChecks.run(rig.apply("bank_2", 0), check));
			section.run("bridges", () -> BridgeSelftest.run(world, rig, check));
			section.run("advancements", () -> AdvancementChecks.run(rig.apply("gateway", 0), check));
			section.run("models", () -> { ModelChecks.run(rig.apply("models", 0), check); ModelChecks.joints(rig.apply("models_connected", 0), check); });
			section.run("synergies", () -> { for (var extra : EXTRA_CHECKS) extra.accept(world, check); });
		} finally {
			for (Rig r : built) {
				for (BlockPos p : BlockPos.iterate(r.at(-1, 14, -Rigs.STAIRCASE_DEPTH - 1), r.at(28, -14, ObeliskLayout.TOP))) if (!world.getBlockState(p).isAir()) {
					if (world.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
					world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
				}
				for (Entity e : world.getOtherEntities(null, new Box(r.at(12, 0, 0)).expand(20, 60, 20))) if (!e.isPlayer()) e.discard();
			}
		}
		return report(src, "PARATECH_SELFTEST", failures, checks[0]);
	}

	/** The line {@code tools/smoke.py} waits for. */
	static int report(ServerCommandSource src, String marker, List<String> failures, int checks) {
		String result = failures.isEmpty() ? marker + " PASS (" + checks + " checks)" : marker + " FAIL: " + String.join("; ", failures.stream().distinct().limit(12).toList());
		Paratech.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	// ---- recipes --------------------------------------------------------------------------------------------------

	private static Item alloy(ServerWorld world, Item... in) {
		GridInput input = new GridInput(Arrays.stream(in).map(ItemStack::new).toList());
		return world.getRecipeManager().getFirstMatch(ModRecipes.ALLOYING, input, world).map(r -> r.value().result().getItem()).orElse(Items.AIR);
	}

	private static List<Block> tagged(net.minecraft.registry.tag.TagKey<Block> tag) { return Registries.BLOCK.stream().filter(b -> b.getDefaultState().isIn(tag)).toList(); }

	/** A 3x3 pattern of items; '.' is empty. */
	static ItemStack craft(ServerWorld world, String cells, Object... key) {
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
			for (Block b : tagged(Drones.SHELLS)) { ItemStack out = cook(world, type, b.asItem()); check.accept(out.isOf(ModItems.SCRANTONUM_NUGGET) && out.getCount() == 3, b + " cooks into 3 nuggets, got " + out); }
			for (Block b : tagged(Drones.COMPONENTS)) { ItemStack out = cook(world, type, b.asItem()); check.accept(out.isOf(ModItems.SCRANTONUM_INGOT) && out.getCount() == 1, b + " cooks into 1 ingot, got " + out); }
		}
		Object[] key = {'I', Items.IRON_INGOT, 'C', Items.COPPER_INGOT, 'S', ModItems.SCRANTONUM_INGOT, 'E', ModItems.ELECTRONUM_INGOT, 'T', ModItems.CARBON_STEEL_INGOT, 'G', Items.GLASS, '/', Items.STICK};
		check.accept(craft(world, "ICICSCICI", key).isOf(ModBlocks.RECONSTITUTION_TABLE.asItem()), "the reconstitution table crafts");
		check.accept(craft(world, "GGGESEITI", key).isOf(ModItems.ANOMALOUS_DATA_TOOL), "the data tool crafts");
		check.accept(craft(world, "...TGT...", key).isOf(ModBlocks.ITEM_TUBE.asItem()), "item tubes craft");
		check.accept(craft(world, "C.C./.C.C", key).isOf(ModItems.COPPER_COIL), "a copper coil crafts");
		check.accept(craft(world, ".I.I.I.I.", key).isOf(ModItems.IRON_COG), "an iron cog crafts");
		key = new Object[]{'t', ModBlocks.ITEM_TUBE, 'o', ModBlocks.OPAQUE_ITEM_TUBE, 'E', ModItems.ELECTRONUM_INGOT, 'T', ModItems.CARBON_STEEL_INGOT};
		check.accept(craft(world, "t........", key).isOf(ModBlocks.OPAQUE_ITEM_TUBE.asItem()) && craft(world, "o........", key).isOf(ModBlocks.ITEM_TUBE.asItem()), "a tube crafts into an opaque one and back");
		ItemStack wire = craft(world, "...ETE...", key);
		check.accept(wire.isOf(ModBlocks.ELECTRONUM_WIRE.asItem()) && wire.getCount() == 8, "electronum wire crafts 8 at a time, got " + wire);
		key = new Object[]{'r', Items.REDSTONE, 'l', Items.LAPIS_LAZULI, 'd', Items.DIAMOND, 'g', Items.GOLD_INGOT, 'u', ModItems.BLURITE_INGOT, 'b', ModItems.BALANCE_INGOT,
			'T', ModItems.CARBON_STEEL_INGOT, 'S', ModItems.SCRANTONUM_COG, 'N', ModItems.NETHERITE_COG, 'A', ModBlocks.ALLOY_FURNACE, 'v', ModItems.ELECTRONUM_COIL,
			'M', ModItems.BASIC_MACHINE_CORE, 'I', ModItems.IRON_GEARBOX, 'o', ModItems.GOLD_COIL, 'C', ModItems.CARBON_STEEL_COG, 'D', ModItems.DIAMOND_JEWEL};
		Object[] crafts = {".r.rrr.r.", ModItems.REDSTONE_JEWEL, ".l.lll.l.", ModItems.LAPIS_JEWEL, ".d.ddd.d.", ModItems.DIAMOND_JEWEL, ".g.ggg.g.", ModItems.GOLD_JEWEL, ".u.uuu.u.", ModItems.BLURITE_JEWEL,
			".b.bbb.b.", ModItems.BALANCE_JEWEL, "TSTS.STST", ModItems.SCRANTONUM_GEARBOX, "TNTN.NTNT", ModItems.NETHERITE_GEARBOX, "TATvMvTIT", ModBlocks.ALLOY_MACHINE.asItem(), "oNoCMCIDI", ModBlocks.BREAKING_MACHINE.asItem()};
		for (int i = 0; i < crafts.length; i += 2) {
			ItemStack out = craft(world, (String) crafts[i], key);
			check.accept(out.isOf((Item) crafts[i + 1]) && out.getCount() == 1, crafts[i] + " crafts one " + crafts[i + 1] + ", got " + out);
		}
		ItemStack coil = new ItemStack(ModItems.ELECTRONUM_COIL), log = new ItemStack(Items.CHERRY_LOG), bar = new ItemStack(ModItems.BLURITE_INGOT), none = ItemStack.EMPTY;
		for (AnomalyData d : new AnomalyData[]{AnomalyData.SPATIAL_1, AnomalyData.NULL_1}) {
			var made = world.getRecipeManager().getFirstMatch(ModRecipes.RECONSTITUTION, new GridInput(List.of(none, log, coil, log, new ItemStack(Items.CHERRY_SAPLING), log, coil, log, none, bar, none, none, bar), List.of(d)), world);
			check.accept(made.isPresent() == (d == AnomalyData.SPATIAL_1), "a gateway experiment takes T1 Spatial data and nothing else");
		}
		// every item of ours can be had: from a recipe, or by mining a drone
		var made = new java.util.HashSet<Item>(java.util.stream.Stream.concat(tagged(Drones.SHELLS).stream(), tagged(Drones.COMPONENTS).stream()).map(Block::asItem).toList());
		made.add(ModItems.AMNESIA_WORM); // from dirt
		for (Block b : new Block[]{ModBlocks.ENCODED_SCRAP, ModBlocks.MEKHANITE_BLOCK}) made.add(b.asItem()); // from a Processing Experiment 2
		made.add(ModItems.BLUE_ENERGY_MOTE); // from a Type Blue Being
		int ours = 0;
		for (var r : world.getRecipeManager().values()) {
			if (!r.id().getValue().getNamespace().equals(Paratech.MOD_ID)) continue;
			ours++;
			for (var d : r.value().getDisplays()) made.add(d.result().getFirst(net.minecraft.recipe.display.SlotDisplayContexts.createParameters(world)).getItem());
			if (r.value() instanceof org.devines.paratech.recipe.AlloyRecipe a) made.add(a.result().getItem());
			if (r.value() instanceof org.devines.paratech.recipe.ReconstitutionRecipe a) made.add(a.result().getItem());
			if (r.value() instanceof org.devines.paratech.recipe.ConversionRecipe a) made.add(a.result().getItem());
			if (r.value() instanceof org.devines.paratech.recipe.DrugRecipe a) made.add(a.result().getItem());
		}
		made.add(ModItems.GUIDE_TO_HIDE_TANNING); // from a Quiet Library: LibraryChecks
		int files = recipeFiles();
		check.accept(files > 100 && ours == files, "all " + files + " recipes load, got " + ours);
		check.accept(!made.contains(ModBlocks.CREATIVE_GENERATOR.asItem()) && ModBlocks.CREATIVE_GENERATOR.getHardness() < 0 && ModBlocks.CREATIVE_GENERATOR.getLootTableKey().isEmpty(), "a creative generator can't be made, broken or dropped");
		for (Item i : new Item[]{ModItems.CREATIVE_AMNESTICS, ModItems.COGNITOHAZARD_BLOCKER}) check.accept(!made.contains(i), i + " can't be made");
		for (Item i : Registries.ITEM) if (i != ModBlocks.CREATIVE_GENERATOR.asItem() && !(i instanceof org.devines.paratech.memetic.CreativeDrugItem) && !(i instanceof net.minecraft.item.SpawnEggItem) && !(Block.getBlockFromItem(i) instanceof org.devines.paratech.memetic.GlyphBlock) && Registries.ITEM.getId(i).getNamespace().equals(Paratech.MOD_ID)) check.accept(made.contains(i), "no way to make " + i);
	}

	/** How many recipes the mod ships. */
	private static int recipeFiles() {
		var dir = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer(Paratech.MOD_ID).flatMap(m -> m.findPath("data/" + Paratech.MOD_ID + "/recipe")).orElseThrow();
		try (var files = java.nio.file.Files.list(dir)) { return (int) files.filter(p -> p.toString().endsWith(".json")).count(); }
		catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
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
		furnace.setStack(AlloyFurnaceBlockEntity.SLOT_OUTPUT, ItemStack.EMPTY);
		for (int i = 0; i < 3; i++) furnace.setStack(i, new ItemStack(new Item[]{Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT}[i], 32));
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 5_000);
		check.accept(furnace.getStack(AlloyFurnaceBlockEntity.SLOT_OUTPUT).getCount() == 14, "a lava bucket makes 16 alloys, got " + (2 + furnace.getStack(AlloyFurnaceBlockEntity.SLOT_OUTPUT).getCount()));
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
		ItemStack tiers = ModItems.tool(AnomalyData.MONSTER_1, AnomalyData.PERPETUAL_MOTION_2);
		check.accept(DataToolItem.record(tiers, List.of(AnomalyData.MONSTER_3)) && DataToolItem.data(tiers).equals(List.of(AnomalyData.PERPETUAL_MOTION_2, AnomalyData.MONSTER_3)), "a higher tier takes the lower one's place");
		check.accept(DataToolItem.has(tiers, AnomalyData.MONSTER_2) && !DataToolItem.record(tiers, List.of(AnomalyData.MONSTER_1, AnomalyData.PERPETUAL_MOTION_1)), "and stands in for it");
		dataToolLook(check);
		table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, tiers);
		for (int i = 0; i < ReconstitutionTableBlockEntity.CELLS; i++) table.setStack(i, Rigs.ingredient("kEkE EkEkW  W".charAt(i), 1));
		check.accept(table.preview().isOf(ModBlocks.PERPETUAL_MOTION_GENERATOR_1.asItem()), "T2 data works in a T1 recipe");
		check.accept(AnomalyData.of(Blocks.END_GATEWAY.getDefaultState()) == AnomalyData.SPATIAL_1 && AnomalyData.of(Blocks.ENCHANTING_TABLE.getDefaultState()) == AnomalyData.THAUMATURGY_1
			&& AnomalyData.of(Blocks.BREWING_STAND.getDefaultState()) == AnomalyData.THAUMATURGY_1, "gateways, enchanting tables and brewing stands hold data");
		Object[] mobs = {EntityType.ZOMBIE, AnomalyData.MONSTER_1, EntityType.CREEPER, AnomalyData.MONSTER_1, EntityType.SLIME, AnomalyData.MONSTER_1, EntityType.BLAZE, AnomalyData.MONSTER_2, EntityType.ENDERMAN, AnomalyData.MONSTER_2,
			EntityType.GHAST, AnomalyData.MONSTER_2, EntityType.PIGLIN_BRUTE, AnomalyData.MONSTER_2, EntityType.GUARDIAN, AnomalyData.MONSTER_2, EntityType.SHULKER, AnomalyData.MONSTER_2, EntityType.EVOKER, AnomalyData.MONSTER_2,
			EntityType.ENDER_DRAGON, AnomalyData.MONSTER_3, EntityType.WITHER, AnomalyData.MONSTER_3, EntityType.WARDEN, AnomalyData.MONSTER_3, EntityType.ELDER_GUARDIAN, AnomalyData.MONSTER_3, EntityType.COW, null};
		for (int i = 0; i < mobs.length; i += 2) {
			Entity mob = ((EntityType<?>) mobs[i]).create(r.world, net.minecraft.entity.SpawnReason.COMMAND);
			check.accept(AnomalyData.of(mob) == mobs[i + 1], mob.getType() + " holds " + mobs[i + 1] + ", got " + AnomalyData.of(mob));
		}

		r = rig.apply("power", 200);
		MachineBlockEntity bank = r.be(4, 0, 0, MachineBlockEntity.class);
		int charged = BatteryItem.getEnergy(bank.getStack(0)), drained = BatteryItem.getEnergy(bank.getStack(1));
		int made = 200 * Rf.MOTION_PER_TICK, held = r.be(4, -1, 0, MachineBlockEntity.class).getEnergy();
		check.accept(drained == 0, "the bank empties a battery, left " + drained);
		check.accept(bank.getEnergy() + charged + held == Rf.BATTERY_MAX + made, "no RF appears or goes missing: " + bank.getEnergy() + " + " + charged + " + " + held);

		r = rig.apply("wire", 0);
		bank = r.be(4, -5, 0, MachineBlockEntity.class);
		MachineBlockEntity end = r.be(4, 4, 0, MachineBlockEntity.class), middle = r.be(4, 0, 0, MachineBlockEntity.class);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 20);
		check.accept(end.getEnergy() == Rf.CRAFTER_MAX && middle.getEnergy() == Rf.CRAFTER_MAX && bank.getEnergy() == Rf.BANK_MAX - 2 * Rf.CRAFTER_MAX, "electronum wire fills machines at once and loses nothing, got " + end.getEnergy() + ", " + middle.getEnergy() + ", " + bank.getEnergy());
		check.accept(r.get(4, 0, 1).get(net.minecraft.block.ConnectingBlock.FACING_PROPERTIES.get(Direction.UP)) && r.get(4, 0, 1).get(net.minecraft.block.ConnectingBlock.FACING_PROPERTIES.get(Direction.DOWN)), "wire joins wire and machines");

		r = rig.apply("spawner", 200);
		bank = r.be(6, 6, 0, MachineBlockEntity.class);
		int active = 0, inside = 0;
		for (int i = 1; i <= 5; i++) { if (r.get(6, i, 0).get(SpawnerGeneratorBlock.ACTIVE)) active++; inside += r.be(6, i, 0, MachineBlockEntity.class).getEnergy(); }
		check.accept(active == 4, "four of five spawner generator blocks are in the spawner's space, got " + active);
		check.accept(r.get(6, 2, 0).get(net.minecraft.block.ConnectingBlock.FACING_PROPERTIES.get(r.right)) && !r.get(6, 2, 0).get(net.minecraft.block.ConnectingBlock.FACING_PROPERTIES.get(Direction.UP)), "spawner generator blocks join up");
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

	private static final AnomalyData[] MOTION_DATA = {AnomalyData.PERPETUAL_MOTION_1, AnomalyData.PERPETUAL_MOTION_2, AnomalyData.PERPETUAL_MOTION_3, AnomalyData.PERPETUAL_MOTION_4, AnomalyData.PERPETUAL_MOTION_5,
		AnomalyData.PERPETUAL_MOTION_6, AnomalyData.PERPETUAL_MOTION_7, AnomalyData.PERPETUAL_MOTION_8, AnomalyData.PERPETUAL_MOTION_9};

	/** Perpetual Motion Generators 2 to 4 and the creative generator. */
	private static void motion(BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		Rig r = rig.apply("generators", 200);
		int[] rates = {10, 25, 50, 100, 250, 500, 1000, 2500};
		for (int i = 0; i < Rigs.GENERATORS.size(); i++) {
			MachineBlockEntity generator = r.be(3, Rigs.lane(i), 0, MachineBlockEntity.class), bank = r.be(4, Rigs.lane(i), 0, MachineBlockEntity.class);
			check.accept(bank.getEnergy() > 0 && bank.getEnergy() + generator.getEnergy() == 200 * rates[i], "generator " + (i + 1) + " makes " + rates[i] + " RF a tick, got " + (bank.getEnergy() + generator.getEnergy()) + " in 200");
			check.accept(AnomalyData.of(generator.getCachedState()) == MOTION_DATA[i + 1], "generator " + (i + 1) + " holds " + MOTION_DATA[i + 1]);
		}

		r = rig.apply("upgrade", 0);
		ReconstitutionTableBlockEntity table = r.be(4, 0, 0, ReconstitutionTableBlockEntity.class);
		for (int i = 0; i < 3; i++) {
			if (i > 0) Rigs.lay(table, Rigs.UPGRADES[i], MOTION_DATA[i + 1]); // the rig lays out the first
			check.accept(table.preview().isOf(Rigs.GENERATORS.get(i + 1).asItem()), "generator " + (i + 2) + " is made with " + MOTION_DATA[i + 1] + ", got " + table.preview());
			table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(MOTION_DATA[i]));
			check.accept(table.preview().isEmpty(), "and not with " + MOTION_DATA[i]);
			table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.PERPETUAL_MOTION_5));
			check.accept(!table.preview().isEmpty(), "T5 does for generator " + (i + 2));
		}

		// the wire's limit is per world tick, and this whole test is one
		r = rig.apply("creative", 1);
		long wired = 0;
		for (int i = -3; i <= 3; i++) wired += r.be(5, i, 0, MachineBlockEntity.class).getEnergy();
		check.accept(wired == Rf.WIRE_PER_TICK, "a creative generator fills a run of wire in one tick, got " + wired);
		r.set(3, -4, 0, ModBlocks.ELECTRONUM_BATTERY_BANK);
		r.set(4, -4, 1, ModBlocks.ALLOY_MACHINE);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 40);
		int beside = r.be(3, -4, 0, MachineBlockEntity.class).getEnergy(), above = r.be(4, -4, 1, MachineBlockEntity.class).getEnergy();
		check.accept(beside == Rf.BANK_MAX && above == Rf.ALLOY_MAX, "and what touches it, got " + beside + " and " + above);
	}

	private static int stored(Rig r, int[]... at) { return Arrays.stream(at).mapToInt(p -> r.be(p[0], p[1], 0, MachineBlockEntity.class).getEnergy()).sum(); }

	private static void alloyMachine(Rig r, BiConsumer<Boolean, String> check) {
		AlloyMachineBlockEntity machine = r.be(4, 0, 0, AlloyMachineBlockEntity.class);
		int[][] power = {{4, 0}, {5, 0}, {4, 1}};
		ItemStack out = machine.getStack(AlloyMachineBlockEntity.SLOT_OUTPUT);
		int used = Rf.ALLOY_MAX + 2 * Rf.BANK_MAX - stored(r, power);
		check.accept(out.isOf(ModItems.ELECTRONUM_INGOT) && out.getCount() == 2 && machine.inputs().stream().allMatch(s -> s.getCount() == 6), "the alloy machine makes two alloys in 20 s, got " + out);
		check.accept(used == 400 * 250, "on 250 RF a tick, used " + used);
		for (int[] p : power) r.be(p[0], p[1], 0, MachineBlockEntity.class).setEnergy(0);
		machine.setEnergy(100 * Rf.ALLOY_PER_TICK);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 300);
		check.accept(out.getCount() == 2 && machine.getEnergy() == 0 && !machine.getCachedState().get(AlloyFurnaceBlock.LIT), "it stops when the power runs out halfway");
		machine.setEnergy(100 * Rf.ALLOY_PER_TICK);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 100);
		check.accept(machine.getStack(AlloyMachineBlockEntity.SLOT_OUTPUT).getCount() == 3 && machine.getEnergy() == 0, "and finishes with the other half");
		machine.setEnergy(Rf.ALLOY_MAX);
		machine.setStack(0, ItemStack.EMPTY);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 100);
		check.accept(machine.getEnergy() == Rf.ALLOY_MAX, "with nothing to alloy it uses nothing");
		check.accept(machine.isValid(0, new ItemStack(Items.COAL)) && !machine.isValid(0, new ItemStack(Items.IRON_INGOT)) && !machine.isValid(AlloyMachineBlockEntity.SLOT_OUTPUT, new ItemStack(Items.COAL)), "each input takes a different ingredient");
	}

	private static void breaking(Rig r, BiConsumer<Boolean, String> check) {
		BreakingMachineBlockEntity machine = r.be(4, 0, 0, BreakingMachineBlockEntity.class);
		ChestBlockEntity chest = r.be(4, -2, 0, ChestBlockEntity.class);
		int[][] power = {{4, 0}, {5, 0}};
		java.util.function.IntConsumer run = ticks -> Rig.fastForward(r.world, r.at(5, 0, 0), 10, ticks);
		java.util.function.ToIntFunction<Item> got = i -> chest.count(i) + machine.count(i);
		check.accept(machine.front().equals(r.at(4, 1, 0)) && r.get(4, 1, 0).isAir() && got.applyAsInt(Items.COBBLESTONE) == 1, "stone breaks into cobblestone");
		run.accept(200);
		check.accept(chest.count(Items.COBBLESTONE) == 1 && stored(r, power) == Rf.BANK_MAX - 500, "one break costs 500 RF and an empty space nothing, used " + (Rf.BANK_MAX - stored(r, power)));
		int before = stored(r, power);
		for (Block b : new Block[]{Blocks.BEDROCK, Blocks.WATER, ModBlocks.CREATIVE_GENERATOR}) {
			r.set(4, 1, 0, b);
			run.accept(100);
			check.accept(r.get(4, 1, 0).isOf(b) && machine.status() == (b == Blocks.WATER ? BreakingMachineBlockEntity.Status.NOTHING : BreakingMachineBlockEntity.Status.REFUSED), "the breaking machine leaves " + b + " alone");
		}
		check.accept(stored(r, power) == before, "and spends nothing on them");
		Object[] drops = {Blocks.DIAMOND_ORE, Items.DIAMOND, Blocks.OAK_LOG, Items.OAK_LOG, Blocks.DIRT, Items.DIRT, Blocks.OBSIDIAN, Items.OBSIDIAN, Blocks.COBWEB, Items.STRING, Blocks.SNOW_BLOCK, Items.SNOWBALL, Blocks.GLASS, null};
		for (int i = 0; i < drops.length; i += 2) {
			r.set(4, 1, 0, (Block) drops[i]);
			run.accept(200);
			check.accept(r.get(4, 1, 0).isAir() && (drops[i + 1] == null || got.applyAsInt((Item) drops[i + 1]) > 0), drops[i] + " breaks and drops " + drops[i + 1]);
		}
		check.accept(got.applyAsInt(Items.DIAMOND_ORE) + got.applyAsInt(Items.GLASS) == 0 && stored(r, power) == before - 7 * 500, "without silk touch, for 500 RF each");
		r.set(4, 1, 0, ModBlocks.DRONE_SHELL);
		run.accept(300);
		check.accept(r.get(4, 1, 0).isOf(ModBlocks.DRONE_SHELL), "drone shell is as slow as with a netherite pickaxe");
		run.accept(100);
		check.accept(r.get(4, 1, 0).isAir(), "but breaks");
		r.set(4, 1, 0, Blocks.STONE);
		r.set(4, 0, 1, Blocks.REDSTONE_BLOCK);
		run.accept(100);
		check.accept(r.get(4, 1, 0).isOf(Blocks.STONE) && machine.status() == BreakingMachineBlockEntity.Status.REDSTONE, "a redstone signal stops it");
		r.set(4, 0, 1, Blocks.AIR);
		r.set(4, -1, 0, Blocks.AIR);
		for (int i = 0; i < BreakingMachineBlockEntity.SLOTS; i++) machine.setStack(i, new ItemStack(Items.DIRT, 64));
		before = stored(r, power);
		run.accept(200);
		check.accept(r.get(4, 1, 0).isOf(Blocks.STONE) && machine.status() == BreakingMachineBlockEntity.Status.FULL && machine.count(Items.DIRT) == 9 * 64 && stored(r, power) == before, "without room it waits, and spends nothing");
		machine.setStack(4, ItemStack.EMPTY);
		run.accept(60);
		check.accept(r.get(4, 1, 0).isAir() && machine.getStack(4).isOf(Items.COBBLESTONE), "and goes on once there is some");
	}

	// ---- the processing experiment, and what its data is for ---------------------------------------------------------

	/** Breaking a half-done, charged experiment with cogs in it leaves the bare item, silk touch or not, and no cogs. Puts a copy to one side to do it. */
	private static void broken(Rig r, ProcessingExperimentBlockEntity halfway, BiConsumer<Boolean, String> check) {
		BlockPos at = r.at(2, 0, 0);
		ItemStack silk = new ItemStack(Items.NETHERITE_PICKAXE);
		silk.addEnchantment(r.world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.SILK_TOUCH), 1);
		for (ItemStack tool : new ItemStack[]{new ItemStack(Items.NETHERITE_PICKAXE), silk}) {
			r.set(2, 0, 0, ModBlocks.PROCESSING_EXPERIMENT);
			ProcessingExperimentBlockEntity copy = r.be(2, 0, 0, ProcessingExperimentBlockEntity.class);
			copy.read(halfway.createNbt(r.world.getRegistryManager()), r.world.getRegistryManager());
			var drops = Block.getDroppedStacks(r.get(2, 0, 0), r.world, at, copy, null, tool);
			check.accept(copy.count(ModItems.IRON_COG) == 50 && drops.size() == 1 && ItemStack.areEqual(drops.getFirst(), new ItemStack(ModBlocks.PROCESSING_EXPERIMENT)), "a broken experiment drops only a blank one, got " + drops);
			var spilled = org.devines.paratech.machine.Spills.breakBlock(r.world, at);
			check.accept(spilled.isEmpty() && r.get(2, 0, 0).isAir(), "and its cogs are gone, got " + spilled);
		}
	}


	private static void processing(BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		Rig r = rig.apply("processing", 60 * 20);
		ProcessingExperimentBlockEntity running = r.be(4, -2, 0, ProcessingExperimentBlockEntity.class), finished = r.be(4, 2, 0, ProcessingExperimentBlockEntity.class);
		check.accept(running.processed().iron() >= 57 && running.processed().cogs() <= 60 && AnomalyData.of(r.get(4, -2, 0)) == null, "an experiment takes a cog a second and is no source yet, got " + running.processed());
		check.accept(AnomalyData.of(r.get(4, 2, 0)) == AnomalyData.PROCESSING_1, "a finished one with power holds T1 Processing data");
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 160 * 20);
		check.accept(running.processed().complete() && running.isEmpty() && AnomalyData.of(r.get(4, -2, 0)) == AnomalyData.PROCESSING_1, "220 seconds finish an experiment, got " + running.processed());
		ChestBlockEntity chest = r.be(4, -4, 0, ChestBlockEntity.class);
		check.accept(chest.count(ModItems.IRON_COG) == 28 && chest.count(ModItems.CARBON_STEEL_COG) == 6 && chest.count(ModItems.SCRANTONUM_COG) == 3,
			"a tube gives it 100, 10 and 1 cogs and no more, left " + chest.count(ModItems.IRON_COG) + ", " + chest.count(ModItems.CARBON_STEEL_COG) + ", " + chest.count(ModItems.SCRANTONUM_COG));

		r.set(5, 2, 0, Blocks.AIR);
		finished.setEnergy(10 * Rf.EXPERIMENT_PER_TICK);
		for (int i = 0; i < 10; i++) finished.serverTick(r.world);
		check.accept(finished.getEnergy() == 0, "staying a source takes 100 RF a tick, left " + finished.getEnergy());
		for (int i = 0; i < 30; i++) finished.serverTick(r.world);
		check.accept(r.get(4, 2, 0).get(ProcessingExperimentBlock.STAGE) == ProcessingExperimentBlock.Stage.DORMANT && AnomalyData.of(r.get(4, 2, 0)) == null, "without power it is no source");
		finished.setEnergy(1_000);
		finished.serverTick(r.world);
		check.accept(AnomalyData.of(r.get(4, 2, 0)) == AnomalyData.PROCESSING_1, "and with power it is one again");

		// a new one filled by hand and by hopper, then timed to the tick
		r.set(3, 0, 0, ModBlocks.PROCESSING_EXPERIMENT);
		ProcessingExperimentBlockEntity fresh = r.be(3, 0, 0, ProcessingExperimentBlockEntity.class);
		FakePlayer player = FakePlayer.get(r.world);
		player.getInventory().clear();
		for (int i = 0; i < 2; i++) player.getInventory().setStack(i, new ItemStack(ModItems.IRON_COG, 64));
		player.getInventory().setStack(2, new ItemStack(ModItems.CARBON_STEEL_COG, 4));
		var screen = new org.devines.paratech.screen.ProcessingExperimentScreenHandler(0, player.getInventory(), fresh, fresh.gui);
		for (int i = 0; i < 3; i++) screen.quickMove(player, screen.machineSlots() + 27 + i);
		check.accept(fresh.count(ModItems.IRON_COG) == 100 && player.getInventory().count(ModItems.IRON_COG) == 28 && fresh.count(ModItems.CARBON_STEEL_COG) == 4, "by hand it takes 100 iron cogs, got " + fresh.count(ModItems.IRON_COG));
		player.getInventory().clear();
		for (Item cog : new Item[]{ModItems.IRON_COG, ModItems.CARBON_STEEL_COG, ModItems.SCRANTONUM_COG, ModItems.NETHERITE_COG})
			for (int i = 0; i < 20; i++) net.minecraft.block.entity.HopperBlockEntity.transfer(null, fresh, new ItemStack(cog), Direction.UP);
		check.accept(fresh.count(ModItems.IRON_COG) == 100 && fresh.count(ModItems.CARBON_STEEL_COG) == 10 && fresh.count(ModItems.SCRANTONUM_COG) == 1 && fresh.count(ModItems.NETHERITE_COG) == 0, "hoppers fill it up to its quotas");
		for (int i = 0; i < 40; i++) fresh.serverTick(r.world);
		check.accept(fresh.processed().equals(Processed.NONE), "without power it does nothing");
		int ticks = 0;
		long used = 0;
		while (!fresh.processed().complete() && ticks < 10_000) {
			fresh.setEnergy(Rf.EXPERIMENT_MAX);
			fresh.serverTick(r.world);
			used += Rf.EXPERIMENT_MAX - fresh.getEnergy();
			if (++ticks == 1_005) {
				check.accept(fresh.processed().equals(new Processed(50, 0, 0, 5)) && fresh.room(0) == 0, "fifty cogs in 50 s, and no room for more, got " + fresh.processed());
				broken(r, fresh, check);
				ProcessingExperimentBlockEntity loaded = new ProcessingExperimentBlockEntity(fresh.getPos(), fresh.getCachedState());
				loaded.read(fresh.createNbt(r.world.getRegistryManager()), r.world.getRegistryManager());
				check.accept(loaded.processed().equals(fresh.processed()) && loaded.count(ModItems.IRON_COG) == 50 && loaded.getEnergy() == fresh.getEnergy(), "progress survives saving, got " + loaded.processed());
			}
		}
		check.accept(ticks == 4_220 && used == 422_000, "111 s of cogs and 100 s more at 100 RF a tick, got " + ticks + " ticks and " + used + " RF");

		// the recipes: the experiment's needs no data
		r = rig.apply("processing_recipes", 0);
		Block[] results = {ModBlocks.PROCESSING_EXPERIMENT, ModBlocks.HYPER_COMPRESSION_MACHINE, ModBlocks.MATERIAL_ENCODING_MACHINE};
		for (int i = 0; i < 3; i++) {
			ReconstitutionTableBlockEntity table = r.be(4, 2 * i - 2, 0, ReconstitutionTableBlockEntity.class);
			check.accept(table.preview().isOf(results[i].asItem()), "a table makes " + results[i] + ", got " + table.preview());
			for (ItemStack tool : new ItemStack[]{ItemStack.EMPTY, new ItemStack(ModItems.ANOMALOUS_DATA_TOOL), ModItems.tool(AnomalyData.FORMATION_1)}) {
				table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, tool);
				check.accept(table.preview().isEmpty() == (i > 0), results[i] + (i > 0 ? " needs T1 Processing data" : " needs no data") + ", with " + DataToolItem.data(tool));
			}
		}
		r.set(4, 0, 0, ModBlocks.RECONSTITUTION_MACHINE);
		CrafterBlockEntity crafter = r.be(4, 0, 0, CrafterBlockEntity.class);
		for (int i = 0; i < crafter.cells; i++) {
			crafter.setPattern(i, Rigs.ingredient(Rigs.PROCESSING[0].charAt(i), 1));
			crafter.setStack(i, Rigs.ingredient(Rigs.PROCESSING[0].charAt(i), 1));
		}
		crafter.setEnergy(Rf.CRAFTER_MAX);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 30);
		check.accept(crafter.getStack(crafter.slotOutput).isOf(ModBlocks.PROCESSING_EXPERIMENT.asItem()), "a reconstitution machine makes one without a data tool, got " + crafter.getStack(crafter.slotOutput));
	}

	/** What both rigs show after a minute: the bank's 100,000 RF made five, and tubes carried everything. */
	private static ConverterBlockEntity converter(Rig r, Item material, int each, Item product, int[] generator, BiConsumer<Boolean, String> check) {
		ConverterBlockEntity machine = r.be(4, 0, 0, ConverterBlockEntity.class);
		int made = r.be(4, 2, 0, ChestBlockEntity.class).count(product), left = r.be(4, -2, 0, ChestBlockEntity.class).count(material) + machine.count(material);
		check.accept(made == 5, "the time for five makes 5 of " + product + ", got " + made);
		r.set(generator[0], generator[1], generator[2], Blocks.AIR);
		machine.setEnergy(0);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 30);
		check.accept(left + 5 * each == (each == 1 ? 16 : 64), each + " " + material + " each, left " + left);
		check.accept(machine.status() == ConverterBlockEntity.Status.POWER && !machine.getCachedState().get(AlloyFurnaceBlock.LIT), "then it is out of power, got " + machine.status());
		for (int i : new int[]{-1, 1}) r.set(4, i, 0, Blocks.AIR); // no more tubes
		machine.clear();
		return machine;
	}

	private static void converts(Rig r, ConverterBlockEntity machine, Item in, int each, Item out, BiConsumer<Boolean, String> check) {
		machine.clear();
		boolean sheet = each > 1;
		int time = sheet ? 600 : 100, rf = sheet ? 200 : 1_000;
		machine.setEnergy(machine.getMaxEnergy());
		ItemStack rest = net.minecraft.block.entity.HopperBlockEntity.transfer(null, machine, new ItemStack(in, each), Direction.UP);
		int used = 0;
		for (int i = 0; i < time - 1; i++) {
			int had = machine.getEnergy();
			machine.serverTick(r.world);
			used += had - machine.getEnergy();
			machine.setEnergy(machine.getMaxEnergy());
		}
		boolean early = !machine.getStack(ConverterBlockEntity.SLOT_OUTPUT).isEmpty();
		machine.serverTick(r.world);
		ItemStack made = machine.getStack(ConverterBlockEntity.SLOT_OUTPUT);
		check.accept(rest.isEmpty() && !early && made.isOf(out) && made.getCount() == 1 && machine.getStack(0).isEmpty() && used == (time - 1) * rf && machine.getEnergy() == machine.getMaxEnergy() - rf,
			each + " " + in + " make " + out + " in " + time / 20 + " s for " + rf + " RF a tick, got " + made + " with " + used + " RF used");
	}

	private static void compression(Rig r, BiConsumer<Boolean, String> check) {
		ConverterBlockEntity machine = converter(r, Items.IRON_INGOT, 4, ModItems.SHEETS.get(2), new int[]{4, 0, 1}, check);
		Item[] ingots = {Items.COPPER_INGOT, Items.GOLD_INGOT, Items.IRON_INGOT, Items.NETHERITE_INGOT, ModItems.ELECTRONUM_INGOT, ModItems.CARBON_STEEL_INGOT, ModItems.SCRANTONUM_INGOT, ModItems.BALANCE_INGOT};
		for (int i = 0; i < ingots.length; i++) converts(r, machine, ingots[i], 4, ModItems.SHEETS.get(i), check);
		check.accept(!machine.isValid(0, new ItemStack(ModItems.BLURITE_INGOT)) && !machine.isValid(0, new ItemStack(Items.DIAMOND)) && !machine.isValid(1, new ItemStack(Items.IRON_INGOT))
			&& machine.canExtract(1, ItemStack.EMPTY, Direction.DOWN) && !machine.canExtract(0, ItemStack.EMPTY, Direction.DOWN), "it takes only what it can compress, and gives only sheets");
		machine.clear();
		machine.setStack(0, new ItemStack(Items.IRON_INGOT, 3));
		machine.serverTick(r.world);
		check.accept(machine.status() == ConverterBlockEntity.Status.TOO_FEW, "three ingots are too few");
		machine.setStack(0, new ItemStack(Items.IRON_INGOT, 64));

		// cooling: water of any sort on any side, and none of it used up
		machine.setEnergy(Rf.COMPRESS_MAX);
		for (int i = 0; i < 50; i++) machine.serverTick(r.world);
		check.accept(r.get(5, 0, 0).isOf(Blocks.WATER) && machine.getEnergy() == Rf.COMPRESS_MAX - 50 * 200, "the water isn't used up");
		r.set(5, 0, 0, Blocks.AIR);
		for (int i = 0; i < 200; i++) machine.serverTick(r.world);
		check.accept(machine.status() == ConverterBlockEntity.Status.WATER && machine.getEnergy() == Rf.COMPRESS_MAX - 50 * 200 && machine.getStack(1).isEmpty() && !machine.getCachedState().get(AlloyFurnaceBlock.LIT), "without water it stops and uses nothing, got " + machine.status());
		r.set(5, 0, 0, Blocks.LAVA);
		machine.serverTick(r.world);
		check.accept(machine.status() == ConverterBlockEntity.Status.WATER, "lava doesn't cool");
		r.set(5, 0, 0, Blocks.AIR);
		BlockState[] cools = {Blocks.WATER.getDefaultState(), net.minecraft.fluid.Fluids.WATER.getFlowing(3, false).getBlockState(), Blocks.OAK_SLAB.getDefaultState().with(net.minecraft.state.property.Properties.WATERLOGGED, true)};
		for (Direction d : Direction.values()) {
			BlockPos side = machine.getPos().offset(d);
			for (BlockState water : cools) {
				r.world.setBlockState(side, water, Block.NOTIFY_LISTENERS);
				machine.setEnergy(1_000);
				machine.serverTick(r.world);
				check.accept(machine.status() == ConverterBlockEntity.Status.WORKING, water + " cools it from " + d + ", got " + machine.status());
			}
			r.world.setBlockState(side, d == Direction.DOWN ? Blocks.SMOOTH_STONE.getDefaultState() : Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		// it carried on from the 50 ticks before: 18 more above, then the rest
		r.set(5, 0, 0, Blocks.WATER);
		for (int i = 68; i < 500; i++) { machine.setEnergy(1_000); machine.serverTick(r.world); }
		machine.setEnergy(Rf.COMPRESS_MAX);
		ConverterBlockEntity loaded = ConverterBlockEntity.compression(machine.getPos(), machine.getCachedState());
		loaded.read(machine.createNbt(r.world.getRegistryManager()), r.world.getRegistryManager());
		loaded.setWorld(r.world);
		for (int i = 0; i < 99; i++) loaded.serverTick(r.world);
		check.accept(loaded.getStack(1).isEmpty(), "it keeps its progress while it waits, no more and no less");
		loaded.serverTick(r.world);
		check.accept(loaded.getStack(1).getCount() == 1, "also through saving and loading");
		machine.setStack(1, new ItemStack(ModItems.SHEETS.get(0), 1));
		machine.serverTick(r.world);
		check.accept(machine.status() == ConverterBlockEntity.Status.FULL, "another metal's sheet in the way stops it");
		machine.setEnergy(0);
		wired(r, machine, check);
	}

	private static void encoding(Rig r, BiConsumer<Boolean, String> check) {
		ConverterBlockEntity machine = converter(r, Items.DIAMOND, 1, ModItems.ENCODED.get(7), new int[]{5, 0, 0}, check);
		Item[] in = {Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT, ModItems.ELECTRONUM_INGOT, ModItems.CARBON_STEEL_INGOT, ModItems.BLURITE_INGOT, Items.OBSIDIAN, Items.DIAMOND, Items.EMERALD};
		for (int i = 0; i < in.length; i++) converts(r, machine, in[i], 1, ModItems.ENCODED.get(i), check);
		check.accept(!machine.isValid(0, new ItemStack(Items.NETHERITE_INGOT)) && !machine.isValid(0, new ItemStack(ModItems.ENCODED.getFirst())), "it takes only what it can encode");
		machine.setEnergy(0);
		wired(r, machine, check);
	}

	/** A creative generator fills it through Electronum Wire. */
	private static void wired(Rig r, ConverterBlockEntity machine, BiConsumer<Boolean, String> check) {
		machine.clear();
		r.set(3, 0, 0, ModBlocks.ELECTRONUM_WIRE);
		r.set(2, 0, 0, ModBlocks.ELECTRONUM_WIRE);
		r.set(2, 1, 0, ModBlocks.CREATIVE_GENERATOR);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 2);
		check.accept(machine.getEnergy() == machine.getMaxEnergy(), "electronum wire fills " + machine.getCachedState().getBlock() + ", got " + machine.getEnergy());
	}

	private static void gateway(Rig r, BiConsumer<Boolean, String> check) {
		MachineBlockEntity gateway = r.be(3, 0, 0, MachineBlockEntity.class);
		check.accept(gateway.getEnergy() == 50_000 && gateway.accepts(true), "a gateway holds one teleport's power and takes more from a bank");
		int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
		boolean sameChunk = true;
		for (int i = 0; i < 2_000; i++) {
			BlockPos to = GatewayBlockEntity.roll(r.world, gateway.getPos(), r.world.getRandom());
			sameChunk &= new net.minecraft.util.math.ChunkPos(to).equals(new net.minecraft.util.math.ChunkPos(gateway.getPos()));
			lowest = Math.min(lowest, to.getY());
			highest = Math.max(highest, to.getY());
		}
		check.accept(sameChunk && lowest >= r.world.getBottomY() + 5 && highest < r.world.getTopYInclusive() && lowest < 0 && highest > 250, "gateways reach all of their chunk between bedrock and the build limit, got " + lowest + " to " + highest);
		GatewayResidue residue = GatewayBlockEntity.leaveResidue(r.world, r.at(2, 0, 0));
		for (int i = 0; i < 11_999; i++) residue.tick();
		boolean lasted = !residue.isRemoved();
		residue.tick();
		check.accept(lasted && residue.isRemoved(), "a gateway's residue lasts ten minutes");
		check.accept(!r.world.getEntitiesByClass(GatewayResidue.class, new Box(r.at(3, 0, 1)), e -> true).isEmpty(), "the gateway setup comes with something to record");
	}

	/** What the tool records from where, with a player's eyes put at a distance from things. */
	private static void capture(Rig r, BiConsumer<Boolean, String> check) {
		FakePlayer player = FakePlayer.get(r.world);
		BlockPos husk = r.at(9, -3, 0);
		// the husk is 0.6 wide, so its face is 0.3 nearer than its middle
		BiFunction<Double, Float, AnomalyData> from = (distance, pitch) -> {
			Vec3d at = husk.toBottomCenterPos().offset(r.forward.getOpposite(), distance + 0.3);
			player.refreshPositionAndAngles(at.x, at.y, at.z, r.forward.getPositiveHorizontalDegrees(), pitch);
			player.setHeadYaw(player.getYaw()); // aim follows the head, and a new entity's points a few random degrees off
			return DataToolItem.aimedAt(r.world, player);
		};
		Entity mob = r.world.getOtherEntities(null, new Box(husk)).stream().filter(e -> e.getType() == EntityType.HUSK).findFirst().orElse(null);
		check.accept(mob != null && Rf.CAPTURE_RANGE == 5, "a husk to record, from 5 blocks at most");
		if (mob == null) return;
		check.accept(from.apply(4.8, 0f) == AnomalyData.MONSTER_1 && DataToolItem.inRange(player, mob), "a monster under 5 blocks away can be recorded, and is outlined");
		check.accept(from.apply(5.5, 0f) == null && !DataToolItem.inRange(player, mob), "a monster over 5 blocks away can't, and isn't");
		mob.discard();
		GatewayResidue residue = GatewayBlockEntity.leaveResidue(r.world, husk);
		check.accept(from.apply(4.0, 0f) == AnomalyData.SPATIAL_2 && from.apply(5.5, 0f) == null, "a gateway's residue gives T2 Spatial, as close as a monster");
		check.accept(from.apply(-0.3, 0f) == AnomalyData.SPATIAL_2, "also from inside it, where the gateway puts you");
		check.accept(!residue.canHit() && !residue.isAttackable() && !residue.isCollidable() && !residue.isPushable() && !residue.damage(r.world, r.world.getDamageSources().generic(), 100) && residue.isAlive(), "and nothing else can touch it");
		r.world.setBlockState(husk.offset(r.forward.getOpposite(), 2).up(), Blocks.STONE.getDefaultState());
		check.accept(from.apply(4.0, 0f) == null, "nothing is recorded through a wall");
		check.accept(AnomalyData.SPATIAL_2.covers(AnomalyData.SPATIAL_1) && !AnomalyData.SPATIAL_1.covers(AnomalyData.SPATIAL_2), "T2 Spatial does for T1");
		player.refreshPositionAndAngles(r.world.getSpawnPos(), 0, 0);
	}

	private static void storage(BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		Rig r = rig.apply("storage", 0);
		StorageBlockEntity slot = r.be(4, -2, 0, StorageBlockEntity.class), catalog = r.be(4, 0, 0, StorageBlockEntity.class), barrel = r.be(4, 2, 0, StorageBlockEntity.class);
		check.accept(slot.shown().size() == 1 && slot.shown().getFirst().isOf(Items.COBBLESTONE) && catalog.shown().size() == 6, "containers show what they hold");
		StorageBlockEntity client = new StorageBlockEntity(catalog.getPos(), catalog.getCachedState());
		client.read(catalog.toInitialChunkDataNbt(r.world.getRegistryManager()), r.world.getRegistryManager());
		check.accept(client.shown().size() == 6, "and tell clients");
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
		check.accept(StaircaseLayout.LOOP.stream().allMatch(p -> at.apply(new BlockPos(p.getX(), -p.getY(), p.getZ())).isOf(ModBlocks.SPATIAL_LOOP)), "the layout knows where the loop is");
		StairChecks.run(r, check);
		check.accept(walls, "the shaft is closed all round");
		check.accept(dark, "nothing inside gives light");
		check.accept(at.apply(new BlockPos(0, -1, -1)).isOf(Blocks.IRON_DOOR), "an iron door on the hut");
		var loud = new java.util.TreeSet<String>();
		for (int d = StaircaseLayout.ROOF; d <= 0; d++) for (int x = StaircaseLayout.X0; x <= StaircaseLayout.X1; x++) for (int z = StaircaseLayout.Z0; z <= StaircaseLayout.Z1; z++) {
			BlockState s = StaircaseLayout.at(x, z, d);
			if (s == null) continue;
			String id = Registries.BLOCK.getId(s.getBlock()).getPath();
			if (id.contains("copper") || id.contains("yellow") || id.contains("black_") || s.isOf(Blocks.LIGHTNING_ROD)) loud.add(id);
		}
		check.accept(loud.isEmpty(), "the entrance is plain gray, but has " + loud);
		// walk it: from the door to the bottom landing there is always a step with headroom
		check.accept(walkable(at), "the stairs can be walked to the bottom");
		BlockPos beside = r.at(8 + 10, -2, -1 - 40);
		r.world.setBlockState(beside, Blocks.AIR.getDefaultState());
		int left = 0;
		for (int d = 39; d <= 41; d++) for (int z = 8; z <= 9; z++) if (at.apply(new BlockPos(2, d, z)).isOf(ModBlocks.SPATIAL_LOOP)) left++;
		check.accept(left == 0, "breaking a wall beside the loop clears it, " + left + " left");
		check.accept(StairChecks.wells(r).isEmpty(), "with the loop broken nobody is drawn at a copy");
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
		for (long seed = 0; seed < 40; seed++) for (boolean large : new boolean[]{true, false}) {
			var shape = large ? Drones.large(seed) : Drones.small(seed);
			String name = (large ? "large" : "small") + " drone " + seed;
			long shells = shape.values().stream().filter(s -> s.isIn(Drones.SHELLS)).count(), parts = shape.values().stream().filter(s -> s.isIn(Drones.COMPONENTS)).count();
			long kinds = shape.values().stream().filter(Drones::isDrone).map(BlockState::getBlock).distinct().count();
			check.accept(large ? shells > 150 && parts > 20 : shells > 20 && shells < 60 && parts >= 1, name + " has " + shells + " shell and " + parts + " component blocks");
			check.accept(kinds >= 4, name + " mixes only " + kinds + " kinds of block");
			// from outside, going anywhere that isn't shell or component, how many components can be touched?
			var queue = new java.util.ArrayDeque<BlockPos>(List.of(new BlockPos(12, 12, 12)));
			var seen = new java.util.HashSet<>(queue);
			var bare = new java.util.HashSet<BlockPos>();
			while (!queue.isEmpty()) {
				BlockPos p = queue.poll();
				for (Direction d : Direction.values()) {
					BlockPos n = p.offset(d);
					if (Math.max(Math.abs(n.getX()), Math.max(Math.abs(n.getY()), Math.abs(n.getZ()))) > 12) continue;
					BlockState there = shape.getOrDefault(n, Blocks.AIR.getDefaultState());
					if (there.isIn(Drones.COMPONENTS)) bare.add(n);
					else if (!there.isIn(Drones.SHELLS) && seen.add(n)) queue.add(n);
				}
			}
			check.accept(bare.size() <= (large ? 4 : 0), name + " leaves " + bare.size() + " components bare");
		}
		check.accept(Drones.isDrone(r.get(12, 0, 4)) && !Drones.isDrone(r.get(12, 0, 6)), "the large drone's dome stands on the ground");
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
		for (BlockPos p : BlockPos.iterate(low.add(-2, 0, -2), low.add(14, 6, 14))) if (Drones.isDrone(world.getBlockState(p))) world.setBlockState(p, Blocks.DEEPSLATE.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	private static void obelisk(Rig r, BiConsumer<Boolean, String> check) {
		// layout space: x = east = -right, z = forward from the ground block (15, 0, -1)
		java.util.function.Function<BlockPos, BlockState> at = p -> r.world.getBlockState(r.at(15 + p.getZ(), -p.getX(), p.getY() - 1));
		int hearts = 0, stone = 0;
		boolean ours = true;
		for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) for (int y = 1; y <= ObeliskLayout.TOP; y++) {
			BlockState s = at.apply(new BlockPos(x, y, z));
			if (s.isOf(ModBlocks.OBELISK_HEART)) hearts++;
			if (!s.isAir()) { stone++; ours &= ObeliskBlock.is(s); }
		}
		check.accept(hearts == 1 && at.apply(ObeliskLayout.HEART).isOf(ModBlocks.OBELISK_HEART), "an obelisk has one heart, got " + hearts);
		check.accept(ours && stone > 15_000, "nothing on an obelisk gives it away, " + stone + " blocks");
		// walk from the ground beside it to the roof, a block up or down at a time with headroom
		var queue = new java.util.ArrayDeque<BlockPos>(List.of(new BlockPos(-10, 0, 12)));
		var seen = new java.util.HashSet<>(queue);
		boolean roof = false;
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			roof |= p.getY() == ObeliskLayout.ROOF;
			for (Direction d : Direction.Type.HORIZONTAL) for (int dy = -1; dy <= 1; dy++) {
				BlockPos n = p.offset(d).up(dy);
				if (Math.max(Math.abs(n.getX()), Math.abs(n.getZ())) > 12 || n.getY() < 0 || seen.contains(n)) continue;
				if (at.apply(n).isAir() || !at.apply(n.up()).isAir() || !at.apply(n.up(2)).isAir()) continue;
				seen.add(n);
				queue.add(n);
			}
		}
		check.accept(roof, "the walkway leads to the roof");
		// awareness: walking straight away from it, or back
		BlockPos heart = new BlockPos(0, 64, 0).add(ObeliskLayout.HEART);
		boolean flicker = false;
		for (double away = 0; away <= 100; away += 0.5) {
			Vec3d p = new Vec3d(ObeliskLayout.RADIUS + 1 + away, 65, 0);
			flicker |= ObeliskLayout.noticed(heart, p, Integer.MAX_VALUE) && ObeliskLayout.outOfRange(heart, p);
			check.accept(ObeliskLayout.noticed(heart, p, 0) == away <= 10 && ObeliskLayout.noticed(heart, p, 60) == away <= 48 && ObeliskLayout.outOfRange(heart, p) == away > 48, "awareness of the obelisk " + away + " blocks away");
		}
		check.accept(!flicker, "the obelisk is never noticed where it is forgotten at once");
		rarity(r.world, check);
	}

	/** Forests only, and further between than anything of vanilla's, but the finder still gets there. */
	private static void rarity(ServerWorld world, BiConsumer<Boolean, String> check) {
		var structure = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(Paratech.id("basalt_obelisk"));
		var biomes = structure.getValidBiomes().stream().map(b -> b.getKey().orElseThrow().getValue().getPath()).collect(java.util.stream.Collectors.toSet());
		check.accept(biomes.equals(java.util.Set.of("forest", "flower_forest", "birch_forest", "old_growth_birch_forest", "dark_forest", "pale_garden")), "obelisks stand in forests only, got " + biomes);
		int ours = 0, widest = 0;
		for (var set : world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET).getIndexedEntries()) {
			if (!(set.value().placement() instanceof net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement p)) continue;
			String id = set.getKey().orElseThrow().getValue().toString();
			if (id.equals("paratech:basalt_obelisks")) ours = p.getSpacing();
			else if (id.startsWith("minecraft:")) widest = Math.max(widest, p.getSpacing());
		}
		check.accept(ours >= 2 * widest, "obelisks are spaced far wider than any vanilla structure: " + ours + " against " + widest + " chunks");
	}

	/** Bedrock and drone blocks around the bottom of spawn. */
	private static int[] count(ServerWorld world, BlockPos low) {
		int[] n = new int[2];
		for (BlockPos p : BlockPos.iterate(low.add(-2, 0, -2), low.add(14, 6, 14))) {
			BlockState s = world.getBlockState(p);
			if (s.isOf(Blocks.BEDROCK)) n[0]++;
			if (Drones.isDrone(s)) n[1]++;
		}
		return n;
	}

	/** The data tool's looks: every one can be reached, none goes back as data is added, and each has its model and texture. */
	private static void dataToolLook(BiConsumer<Boolean, String> check) {
		List<AnomalyData> all = List.of(AnomalyData.values());
		check.accept(DataToolLook.core(List.of()) == 0 && DataToolLook.lights(List.of()) == 0, "a data tool with nothing on it is asleep");
		check.accept(DataToolLook.core(all) == DataToolLook.STAGES && DataToolLook.lights(all) == DataToolLook.LIGHTS, "a data tool with everything on it has every light and the last core");
		check.accept(DataToolLook.core(DataToolItem.data(ModItems.tool(AnomalyData.values()))) == DataToolLook.STAGES, "...also when only the highest tiers are kept");
		check.accept(DataToolLook.core(all.subList(0, all.size() - 1)) < DataToolLook.STAGES, "one tier short is not the last core");
		for (int n = 1; n <= all.size(); n++) check.accept(DataToolLook.core(all.subList(0, n)) >= DataToolLook.core(all.subList(0, n - 1)) && DataToolLook.lights(all.subList(0, n)) >= DataToolLook.lights(all.subList(0, n - 1)),
			"more data never looks like less, at " + all.get(n - 1));
		for (int i = 0; i <= DataToolLook.STAGES; i++) check.accept(DataToolLook.core(DataToolLook.example(i)) == i, "some data shows core " + i);
		List<String> models = new ArrayList<>(List.of("data_tool_body", "linking_tool", "linking_tool_pending"));
		for (int i = 0; i <= DataToolLook.STAGES; i++) models.add("data_tool_core_" + i);
		for (int i = 0; i <= DataToolLook.LIGHTS; i++) models.add("data_tool_lights_" + i);
		for (String m : models) check.accept(Selftest.class.getResource("/assets/paratech/models/item/" + m + ".json") != null && Selftest.class.getResource("/assets/paratech/textures/item/" + m + ".png") != null, m + " has a model and a texture");
	}

	private static void registries(ServerWorld world, BiConsumer<Boolean, String> check) {
		var reg = world.getRegistryManager();
		for (String s : List.of("basalt_obelisk", "paraspatial_staircase", "quiet_library", "micro_factory", "sealed_chamber")) check.accept(reg.getOrThrow(RegistryKeys.STRUCTURE).containsId(Paratech.id(s)), "structure " + s + " loads");
		for (String f : List.of("dead_large_drone", "dead_small_drone", "drone_scrap", "cognitohazard_glyphs")) check.accept(reg.getOrThrow(RegistryKeys.PLACED_FEATURE).containsId(Paratech.id(f)), "feature " + f + " loads");
		for (var tag : List.of(Drones.SHELLS, Drones.COMPONENTS)) for (Block b : tagged(tag)) check.accept(b.getDefaultState().isIn(BlockTags.NEEDS_DIAMOND_TOOL), b + " needs a diamond pickaxe");
		check.accept(tagged(Drones.SHELLS).size() == 5 && tagged(Drones.COMPONENTS).size() == 4, "five kinds of shell and four of component");
		// a diamond pickaxe does 8 a tick against 30 x hardness
		for (Block b : tagged(Drones.SHELLS)) check.accept(Math.round(b.getHardness() * 30 / Items.DIAMOND_PICKAXE.getDefaultStack().getMiningSpeedMultiplier(b.getDefaultState())) == 400, b + " takes 20 s with a diamond pickaxe");
		for (Block b : Registries.BLOCK) {
			if (!Registries.BLOCK.getId(b).getNamespace().equals(Paratech.MOD_ID) || b == ModBlocks.SPATIAL_LOOP || b == ModBlocks.OBELISK_HEART) continue;
			check.accept(Language.getInstance().hasTranslation(b.getTranslationKey()), "no name for " + b);
			if (b == ModBlocks.CREATIVE_GENERATOR || b instanceof org.devines.paratech.thaumaturgy.ResidueBlock || b instanceof org.devines.paratech.memetic.GlyphBlock) continue;
			check.accept(b.getDefaultState().isIn(b == ModBlocks.GATEWAY_EXPERIMENT ? BlockTags.AXE_MINEABLE : BlockTags.PICKAXE_MINEABLE), b + " mines with the right tool");
			check.accept(b.getLootTableKey().isPresent() && world.getServer().getReloadableRegistries().getLootTable(b.getLootTableKey().get()) != net.minecraft.loot.LootTable.EMPTY, b + " drops nothing");
		}
		for (Item i : Registries.ITEM) if (Registries.ITEM.getId(i).getNamespace().equals(Paratech.MOD_ID)) check.accept(Language.getInstance().hasTranslation(i.getTranslationKey()), "no name for " + i);
		// a text under an item's name shows what it holds or costs, or is its designer's own words; how a thing works belongs in docs/ or REI
		Set<Item> speak = Stream.of(ModItems.GUIDE_TO_HIDE_TANNING, ModItems.ELECTRONUM_BATTERY, ModItems.CLASS_F_AMNESTICS, ModItems.CLASS_E_AMNESTICS, ModBlocks.GATEWAY_EXPERIMENT,
			ModBlocks.GLYPH_EXPERIMENT, ModBlocks.THAUMATURGY_EXPERIMENT, ModBlocks.THAUMATURGY_EXPERIMENT_2, ModBlocks.PROCESSING_EXPERIMENT_2, ModBlocks.IRON_SHEET_FRAME).map(ItemConvertible::asItem).collect(Collectors.toSet());
		for (Item i : Registries.ITEM) {
			if (!Registries.ITEM.getId(i).getNamespace().equals(Paratech.MOD_ID)) continue;
			List<Text> lines = new ArrayList<>();
			i.appendTooltip(new ItemStack(i), Item.TooltipContext.create(world), lines, TooltipType.BASIC);
			check.accept(lines.isEmpty() != speak.contains(i), i + (speak.contains(i) ? " says what it holds or costs" : " needs no description, got " + lines));
		}
		// a machine keeps its charge as an item
		ItemStack bank = new ItemStack(ModBlocks.ELECTRONUM_BATTERY_BANK);
		bank.set(ModComponents.ENERGY, 1234);
		check.accept(bank.getOrDefault(ModComponents.ENERGY, 0) == 1234, "a bank item holds its charge");
	}

	private Selftest() {}
}
