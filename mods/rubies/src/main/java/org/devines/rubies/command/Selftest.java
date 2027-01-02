package org.devines.rubies.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.devines.packcore.Power;
import org.devines.rubies.machine.MachineBlock;
import org.devines.rubies.Rubies;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.ModComponents;
import org.devines.rubies.ModItems;
import org.devines.rubies.ModWorld;
import org.devines.rubies.Spu;
import org.devines.rubies.item.LithiumBatteryItem;
import org.devines.rubies.machine.BatteryBufferBlock;
import org.devines.rubies.machine.BatteryBufferBlockEntity;
import org.devines.rubies.machine.BurrMillBlockEntity;
import org.devines.rubies.machine.MachineBlockEntity;
import org.devines.rubies.machine.MachiningTableBlockEntity;
import org.devines.rubies.machine.SimpleGeneratorBlock;
import org.devines.rubies.machine.SimpleGeneratorBlockEntity;
import org.devines.rubies.power.CopperDustBlock;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.ModRecipes;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/** /rubies selftest: builds every rig in the sky over spawn, checks the rules, tears it down. Prints RUBIES_SELFTEST PASS/FAIL. */
final class Selftest {
	private static final int SPACING = 14;

	static int run(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		ServerWorld world = src.getServer().getOverworld();
		BlockPos spawn = world.getSpawnPos();
		BlockPos base = new BlockPos(spawn.getX(), 280, spawn.getZ());
		List<Rig> built = new ArrayList<>();
		int[] slot = {0};
		java.util.function.Function<String, Rig> rig = name -> {
			Rig r = new Rig(world, base.east(SPACING * slot[0]++), Direction.SOUTH);
			if (name != null) RubiesCommand.build(r, name, null);
			built.add(r);
			return r;
		};
		try {
			recipes(world, check);
			grindingRig(rig.apply("grinding"), check);
			noFreeMatter(world, check);
			everyRigBuilds(rig, check);
			glowAndRange(rig.apply("range"), check);
			climbing(rig.apply("climb"), check);
			redstone(rig.apply("redstone"), check);
			machines(rig.apply(null), check);
			batteries(rig.apply(null), check);
			hopperRules(rig.apply(null), check);
			drops(rig.apply(null), check);
			PowerChecks.run(rig.apply(null), check);
			tableScreen(rig.apply("table"), check);
			AutoTableChecks.rig(rig.apply("auto"), check);
			Rig near = new Rig(world, base.up(12), Direction.SOUTH); // right over spawn, where dropped items can be found
			built.add(near);
			AutoTableChecks.run(near, check);
			registries(world, check);
			org.devines.packcore.PowerChecks.language(Rubies.MOD_ID, check);
			gemPatch(world, base.south(28), "ruby", ModWorld.RUBY_ORE_PATCH, ModBlocks.RUBY_ORE, ModBlocks.DEEPSLATE_RUBY_ORE, check);
			gemPatch(world, base.south(28), "sapphire", ModWorld.SAPPHIRE_ORE_PATCH, ModBlocks.SAPPHIRE_ORE, ModBlocks.DEEPSLATE_SAPPHIRE_ORE, check);
			for (var extra : RubiesCommand.EXTRA_CHECKS) extra.accept(world, check);
		} finally {
			for (Rig r : built) {
				r.wipe(0, 22, -5, 5, 6);
				for (Entity e : world.getOtherEntities(null, new Box(r.at(-2, -6, -3).toCenterPos(), r.at(24, 6, 8).toCenterPos()))) e.discard();
			}
		}
		String result = failures.isEmpty() ? "RUBIES_SELFTEST PASS (" + checks[0] + " checks)"
			: "RUBIES_SELFTEST FAIL: " + String.join("; ", failures.stream().distinct().limit(12).toList());
		Rubies.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	// ---- recipes --------------------------------------------------------------------------------------------------

	private static ItemStack grind(ServerWorld world, Item item) {
		SingleStackRecipeInput in = new SingleStackRecipeInput(new ItemStack(item));
		return world.getRecipeManager().getFirstMatch(ModRecipes.GRINDING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private static ItemStack machine(ServerWorld world, Item... grid) {
		List<ItemStack> stacks = Arrays.stream(grid).map(i -> i == null ? ItemStack.EMPTY : new ItemStack(i)).toList();
		MachiningInput in = new MachiningInput(stacks);
		return world.getRecipeManager().getFirstMatch(ModRecipes.MACHINING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private static void recipes(ServerWorld world, BiConsumer<Boolean, String> check) {
		check.accept(grind(world, Items.IRON_INGOT).isOf(ModItems.IRON_DUST), "iron ingot grinds to iron dust");
		check.accept(grind(world, Items.GOLD_INGOT).isOf(ModItems.GOLD_DUST), "gold ingot grinds to gold dust");
		check.accept(grind(world, Items.COPPER_INGOT).isOf(ModItems.COPPER_DUST), "copper ingot grinds to copper dust");
		check.accept(grind(world, Items.SAND).isEmpty(), "sand doesn't grind");
		for (Item[] step : new Item[][]{{Items.STONE, Items.COBBLESTONE}, {Items.COBBLESTONE, Items.GRAVEL}, {Items.GRAVEL, Items.SAND}, {Items.DEEPSLATE, Items.COBBLED_DEEPSLATE},
			{Items.COBBLED_DEEPSLATE, Items.GRAVEL}, {Items.MOSSY_COBBLESTONE, Items.GRAVEL}, {Items.DIRT, Items.CLAY}}) {
			ItemStack out = grind(world, step[0]);
			check.accept(out.isOf(step[1]) && out.getCount() == 1, step[0] + " grinds into one " + step[1] + ", got " + out);
		}
		for (Item[] gem : new Item[][]{{ModItems.RUBY, ModItems.RUBY_DUST}, {ModItems.SAPPHIRE, ModItems.SAPPHIRE_DUST}}) {
			ItemStack out = grind(world, gem[0]);
			check.accept(out.isOf(gem[1]) && out.getCount() == 1, gem[0] + " grinds into one " + gem[1] + ", got " + out);
		}
		for (Item[] raw : new Item[][]{{Items.RAW_IRON, ModItems.IRON_DUST}, {Items.RAW_GOLD, ModItems.GOLD_DUST}, {Items.RAW_COPPER, ModItems.COPPER_DUST}, {ModItems.RAW_LITHIUM, ModItems.LITHIUM_DUST},
			{ModItems.RAW_RUBY, ModItems.RUBY_DUST}, {ModItems.RAW_SAPPHIRE, ModItems.SAPPHIRE_DUST}}) {
			ItemStack out = grind(world, raw[0]);
			check.accept(out.isOf(raw[1]) && out.getCount() == 2, raw[0] + " grinds into two " + raw[1] + ", got " + out);
		}
		for (Item[] dust : new Item[][]{{ModItems.IRON_DUST, Items.IRON_INGOT}, {ModItems.GOLD_DUST, Items.GOLD_INGOT}, {ModItems.COPPER_DUST, Items.COPPER_INGOT}, {ModItems.LITHIUM_DUST, ModItems.LITHIUM_INGOT}})
			for (var type : List.of(net.minecraft.recipe.RecipeType.SMELTING, net.minecraft.recipe.RecipeType.BLASTING))
				check.accept(cook(world, type, dust[0]).isOf(dust[1]), dust[0] + " cooks into " + dust[1] + " (" + type + ")");
		Item I = Items.IRON_INGOT, L = ModItems.LITHIUM_INGOT;
		check.accept(machine(world, I, null, I, null, I, I, I, I).isOf(ModItems.BURR), "burr pattern crafts a burr");
		check.accept(machine(world, null, I, null, I, I, I, I, I).isOf(ModItems.BURR), "mirrored burr pattern crafts a burr");
		check.accept(machine(world, L, L, null, null, L, L, null, null).isOf(ModItems.LITHIUM_PLATE), "plate at the left");
		check.accept(machine(world, null, L, L, null, null, L, L, null).isOf(ModItems.LITHIUM_PLATE), "plate in the middle");
		check.accept(machine(world, null, null, L, L, null, null, L, L).isOf(ModItems.LITHIUM_PLATE), "plate at the right");
		check.accept(machine(world, L, L, I, null, L, L, null, null).isEmpty(), "an extra item spoils the plate");
		check.accept(machine(world, L, L, null, null, L, null, null, null).isEmpty(), "three lithium make nothing");
		check.accept(machine(world, I, null, I, null, I, I, I, null).isEmpty(), "an incomplete burr makes nothing");
	}

	/** Every mill of the grinding rig turns its 8 into what the recipe says, on what it was charged with. */
	private static void grindingRig(Rig r, BiConsumer<Boolean, String> check) {
		int mills = 0;
		for (int f = 2; f <= (RubiesCommand.GRINDS.size() + 4) / 5 * 2; f += 2) for (int rr = -4; rr <= 4; rr += 2) {
			if (!(r.world.getBlockEntity(r.at(f, rr, 0)) instanceof BurrMillBlockEntity mill)) continue;
			mills++;
			ItemStack in = mill.getStack(0).copy(), one = grind(r.world, in.getItem());
			mill.fastForward(8 * Spu.MILL_DEFAULT_TICKS);
			ItemStack out = mill.getStack(1);
			check.accept(in.getCount() == 8 && mill.getStack(0).isEmpty() && out.isOf(one.getItem()) && out.getCount() == 8 * one.getCount() && mill.getEnergy() == Spu.MILL_MAX - 8 * Spu.MILL_PER_GRIND,
				"a mill grinds 8 " + in.getItem() + " into " + 8 * one.getCount() + " " + one.getItem() + ", got " + out + " with " + mill.getEnergy() + " RF left");
		}
		long expected = RubiesCommand.GRINDS.stream().filter(i -> RubiesCommand.grinds(r.world, i)).count();
		check.accept(mills == expected && mills >= RubiesCommand.GRINDS.size() - 1, "the grinding rig has a mill for each thing it lists, got " + mills);
	}

	/** What an item can be worked into, and how many one of it makes. */
	private record Step(Item to, double gain) {}

	/**
	 * Nothing that grinds can be turned back into more of itself: follows every burr mill, cooking, stonecutting and crafting recipe that takes
	 * one kind of item, whichever mod adds it. Recipes that mix items are left out.
	 */
	private static void noFreeMatter(ServerWorld world, BiConsumer<Boolean, String> check) {
		java.util.Map<Item, List<Step>> steps = new java.util.HashMap<>();
		java.util.Set<Item> ground = new java.util.LinkedHashSet<>();
		var display = net.minecraft.recipe.display.SlotDisplayContexts.createParameters(world);
		for (var entry : world.getRecipeManager().values()) {
			var recipe = entry.value();
			List<net.minecraft.recipe.Ingredient> in;
			ItemStack out;
			if (recipe instanceof org.devines.rubies.recipe.GrindingRecipe g) { in = List.of(g.ingredient()); out = g.result(); }
			else if (recipe instanceof net.minecraft.recipe.SingleStackRecipe s) { in = List.of(s.ingredient()); out = s.craft(new SingleStackRecipeInput(ItemStack.EMPTY), world.getRegistryManager()); }
			else if (recipe instanceof net.minecraft.recipe.ShapedRecipe || recipe instanceof net.minecraft.recipe.ShapelessRecipe) {
				in = recipe.getIngredientPlacement().getIngredients();
				out = recipe.getDisplays().getFirst().result().getFirst(display);
			} else continue;
			if (in.isEmpty() || out.isEmpty()) continue;
			for (var item : in.getFirst().getMatchingItems().toList()) {
				if (!in.stream().allMatch(i -> i.test(new ItemStack(item.value())))) continue;
				steps.computeIfAbsent(item.value(), i -> new ArrayList<>()).add(new Step(out.getItem(), out.getCount() / (double) in.size()));
				if (recipe instanceof org.devines.rubies.recipe.GrindingRecipe) ground.add(item.value());
			}
		}
		check.accept(ground.contains(Items.STONE) && steps.values().stream().mapToInt(List::size).sum() > 500, "the recipes to follow were found");
		for (Item start : ground) {
			java.util.Map<Item, Double> most = new java.util.HashMap<>(java.util.Map.of(start, 1.0));
			List<Item> next = List.of(start);
			for (int round = 0; round < 12 && !next.isEmpty(); round++) {
				java.util.Set<Item> better = new java.util.LinkedHashSet<>();
				for (Item from : next) for (Step step : steps.getOrDefault(from, List.of())) {
					double made = most.get(from) * step.gain;
					if (made > most.getOrDefault(step.to, 0.0) + 1e-9) { most.put(step.to, made); better.add(step.to); }
				}
				next = List.copyOf(better);
			}
			check.accept(most.get(start) < 1 + 1e-6, "one " + start + " can't be worked into more than one " + start + ", got " + most.get(start));
		}
	}

	private static void everyRigBuilds(java.util.function.Function<String, Rig> rig, BiConsumer<Boolean, String> check) {
		for (String name : RubiesCommand.RIGS) {
			if (List.of("range", "climb", "redstone", "grinding", "auto").contains(name)) continue; // built by their own checks
			try { rig.apply(name); check.accept(true, ""); }
			catch (RuntimeException e) { Rubies.LOGGER.error("rig {} threw", name, e); check.accept(false, "rig " + name + " threw " + e); }
		}
	}

	/** Drive the machining table's real screen like a player: take the burr, then lay out and take a plate. */
	private static void tableScreen(Rig r, BiConsumer<Boolean, String> check) {
		net.fabricmc.fabric.api.entity.FakePlayer player = net.fabricmc.fabric.api.entity.FakePlayer.get(r.world);
		MachiningTableBlockEntity table = r.machine(2, 0, 0);
		var handler = new org.devines.rubies.screen.MachiningTableScreenHandler(0, player.getInventory(), table, table.gui);
		int out = MachiningTableBlockEntity.GRID, hotbar0 = handler.machineSlots() + 27;
		var PICKUP = net.minecraft.screen.slot.SlotActionType.PICKUP;
		check.accept(handler.getSlot(out).getStack().isOf(ModItems.BURR), "screen shows the burr");
		handler.onSlotClick(out, 0, PICKUP, player);
		check.accept(handler.getCursorStack().isOf(ModItems.BURR) && table.isEmpty(), "clicking the output takes the burr and uses the grid");
		handler.setCursorStack(ItemStack.EMPTY);
		player.getInventory().setStack(0, new ItemStack(ModItems.LITHIUM_INGOT, 4));
		handler.onSlotClick(hotbar0, 0, PICKUP, player);
		for (int slot : new int[]{0, 1, 4, 5}) handler.onSlotClick(slot, 1, PICKUP, player);
		check.accept(handler.getCursorStack().isEmpty(), "four lithium laid out one by one");
		check.accept(handler.getSlot(out).getStack().isOf(ModItems.LITHIUM_PLATE), "screen shows a plate for a 2x2 of lithium, got " + handler.getSlot(out).getStack() + " with " + table.getEnergy() + " RF");
		handler.onSlotClick(out, 0, PICKUP, player);
		check.accept(handler.getCursorStack().isOf(ModItems.LITHIUM_PLATE) && table.isEmpty(), "taking the plate uses the lithium");
		handler.setCursorStack(ItemStack.EMPTY);
		handler.onClosed(player);
		player.getInventory().clear();
	}

	// ---- the wire -------------------------------------------------------------------------------------------------

	private static int glow(Rig r, int f, int rr, int u) {
		org.devines.rubies.power.CopperWire.flush(r.world); // the glow settles at the end of the tick
		BlockState s = r.world.getBlockState(r.at(f, rr, u));
		return s.getBlock() instanceof CopperDustBlock ? s.get(CopperDustBlock.POWER) : -1;
	}

	private static void glowAndRange(Rig r, BiConsumer<Boolean, String> check) {
		check.accept(glow(r, 3, 0, 0) == 15, "dust beside a charged generator glows 15, got " + glow(r, 3, 0, 0));
		check.accept(glow(r, 10, 0, 0) == 8, "glow dims by one per block (8 at the 8th), got " + glow(r, 10, 0, 0));
		check.accept(glow(r, 17, 0, 0) == 1, "15th dust glows 1, got " + glow(r, 17, 0, 0));
		check.accept(glow(r, 18, 0, 0) == 0 && glow(r, 19, 0, 0) == 0, "dust past 15 is dark");
		SimpleGeneratorBlockEntity gen = r.machine(2, 0, 0);
		BurrMillBlockEntity near = r.machine(17, 1, 0), far = r.machine(20, 0, 0);
		gen.fastForward(Spu.PULSE);
		check.accept(near.getEnergy() == Spu.WIRE_PER_SECOND, "mill at the 15th dust gets a push, got " + near.getEnergy());
		check.accept(far.getEnergy() == 0, "mill past the 15th dust gets nothing, got " + far.getEnergy());
		check.accept(gen.getEnergy() == Spu.GENERATOR_MAX - Spu.WIRE_PER_SECOND, "generator paid for one push, has " + gen.getEnergy());
		gen.setEnergy(0);
		check.accept(glow(r, 3, 0, 0) == 0 && glow(r, 12, 0, 0) == 0, "an empty generator leaves the wire dark");
		gen.setEnergy(5);
		check.accept(glow(r, 3, 0, 0) == 15, "charging the generator relights the wire");
		r.world.setBlockState(r.at(8, 0, 0), Blocks.AIR.getDefaultState());
		check.accept(glow(r, 7, 0, 0) == 11 && glow(r, 9, 0, 0) == 0, "cutting the wire darkens the far side, got " + glow(r, 7, 0, 0) + "/" + glow(r, 9, 0, 0));
		r.set(8, 0, 0, ModBlocks.COPPER_DUST);
		check.accept(glow(r, 9, 0, 0) == 9, "mending the wire relights it, got " + glow(r, 9, 0, 0));
		// copper ports show where dust touches a machine (generator: dust south of it; near mill: dust east of it)
		BlockState gs = r.world.getBlockState(r.at(2, 0, 0)), ms = r.world.getBlockState(r.at(17, 1, 0));
		check.accept(gs.get(MachineBlock.PORTS.get(Direction.SOUTH)) && !gs.get(MachineBlock.PORTS.get(Direction.NORTH)),
			"the generator shows a port only toward the wire, got " + gs);
		check.accept(ms.get(MachineBlock.PORTS.get(Direction.EAST)) && !ms.get(MachineBlock.PORTS.get(Direction.WEST)), "the mill shows a port toward the wire, got " + ms);
		r.world.setBlockState(r.at(3, 0, 0), Blocks.AIR.getDefaultState());
		check.accept(!r.world.getBlockState(r.at(2, 0, 0)).get(MachineBlock.PORTS.get(Direction.SOUTH)), "taking the dust away closes the port");
		r.set(3, 0, 0, ModBlocks.COPPER_DUST);
		check.accept(r.world.getBlockState(r.at(2, 0, 0)).get(MachineBlock.PORTS.get(Direction.SOUTH)), "putting it back opens the port");
		r.world.setBlockState(r.at(4, 1, 0), ModBlocks.BURR_MILL.getDefaultState());
		check.accept(r.world.getBlockState(r.at(4, 1, 0)).get(MachineBlock.PORTS.get(Direction.EAST)), "a machine set beside dust (not by a player) shows its port");
		r.world.setBlockState(r.at(4, 1, 0), Blocks.AIR.getDefaultState());
		// dust drops when its floor goes
		r.world.setBlockState(r.at(19, 0, -1), Blocks.AIR.getDefaultState());
		check.accept(!(r.world.getBlockState(r.at(19, 0, 0)).getBlock() instanceof CopperDustBlock), "dust breaks when the block under it goes");
	}

	private static void climbing(Rig r, BiConsumer<Boolean, String> check) {
		check.accept(glow(r, 4, -2, 1) == 14 && glow(r, 5, -2, 1) == 13 && glow(r, 6, -2, 0) == 12, "wire climbs a step and drops down, glow "
			+ glow(r, 4, -2, 1) + "/" + glow(r, 5, -2, 1) + "/" + glow(r, 6, -2, 0));
		check.accept(glow(r, 4, 2, 1) == 0, "a block over the dust stops the climb, glow " + glow(r, 4, 2, 1));
		for (int lane : new int[]{-2, 2}) ((MachineBlockEntity) r.machine(2, lane, 0)).fastForward(Spu.PULSE);
		check.accept(((MachineBlockEntity) r.machine(7, -2, 0)).getEnergy() > 0, "energy travels over the step");
		check.accept(((MachineBlockEntity) r.machine(7, 2, 0)).getEnergy() == 0, "energy doesn't pass a blocked climb");
		symmetric(r, 1, 9, -3, 3, 0, 2, check);

		// blocking and unblocking the climb on the left lane relights the wire past it
		r.set(3, -2, 1, Blocks.STONE);
		check.accept(glow(r, 4, -2, 1) == 0 && glow(r, 6, -2, 0) == 0, "a block put over the dust cuts the climb, glow " + glow(r, 4, -2, 1));
		r.set(3, -2, 1, Blocks.AIR);
		check.accept(glow(r, 4, -2, 1) == 14 && glow(r, 6, -2, 0) == 12, "taking it away mends the climb, glow " + glow(r, 4, -2, 1));
		// glass doesn't stop it (not a solid block, like redstone)
		r.set(3, -2, 1, Blocks.GLASS);
		check.accept(glow(r, 4, -2, 1) == 14, "glass over the dust doesn't cut the climb, glow " + glow(r, 4, -2, 1));
		r.set(3, -2, 1, Blocks.AIR);
		// knocking out the step drops the dust on it, and the wire past it goes dark
		r.set(4, -2, 0, Blocks.AIR);
		check.accept(glow(r, 4, -2, 1) == -1 && glow(r, 6, -2, 0) == 0, "removing the step breaks the dust on it and darkens the rest");

		// climbing onto a hopper, which dust can lie on
		r.set(4, 0, 0, Blocks.HOPPER);
		r.set(3, 0, 0, ModBlocks.COPPER_DUST);
		r.set(4, 0, 1, ModBlocks.COPPER_DUST);
		r.machine(2, 0, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX);
		check.accept(glow(r, 4, 0, 1) == 14, "dust climbs onto a hopper, glow " + glow(r, 4, 0, 1));
		symmetric(r, 1, 9, -3, 3, 0, 2, check);
	}

	/** Every link goes both ways (the BFS for glow and for energy must not depend on which end it starts from). */
	private static void symmetric(Rig r, int f0, int f1, int r0, int r1, int u0, int u1, BiConsumer<Boolean, String> check) {
		for (int f = f0; f <= f1; f++) for (int rr = r0; rr <= r1; rr++) for (int u = u0; u <= u1; u++) {
			BlockPos p = r.at(f, rr, u);
			if (!org.devines.rubies.power.CopperWire.isDust(r.world, p)) continue;
			for (BlockPos n : org.devines.rubies.power.CopperWire.links(r.world, p))
				check.accept(org.devines.rubies.power.CopperWire.links(r.world, n).contains(p), "link " + p + " -> " + n + " goes both ways");
		}
	}

	private static void redstone(Rig r, BiConsumer<Boolean, String> check) {
		Direction towardCopper = r.right.getOpposite();
		check.accept(!RubiesCommand.redstoneLit(r.world, r.at(7, 0, 0)), "copper wire doesn't light a redstone lamp");
		check.accept(!RubiesCommand.redstoneConnects(r.world, r.at(4, 1, 0), towardCopper), "redstone dust doesn't connect to copper dust");
		BlockState copper = r.world.getBlockState(r.at(4, 0, 0));
		check.accept(!copper.get(CopperDustBlock.EAST).isConnected() || r.right != Direction.EAST, "copper dust doesn't connect to redstone dust (east)");
		check.accept(!copper.get(CopperDustBlock.WEST).isConnected() || r.right != Direction.WEST, "copper dust doesn't connect to redstone dust (west)");
		BlockPos lever = r.at(2, 1, 0);
		((LeverBlock) Blocks.LEVER).togglePower(r.world.getBlockState(lever), r.world, lever, null);
		check.accept(RubiesCommand.redstoneLit(r.world, r.at(8, 1, 0)), "the redstone line beside still works");
		check.accept(glow(r, 6, 0, 0) == 12, "redstone power doesn't change copper glow, got " + glow(r, 6, 0, 0));
		check.accept(!RubiesCommand.redstoneLit(r.world, r.at(7, 0, 0)), "copper lamp still off with redstone on beside it");
	}

	// ---- machines -------------------------------------------------------------------------------------------------

	private static void machines(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 12, -3, 3, 3);
		// generator: coal burns into power, lights, and keeps the bucket from lava
		SimpleGeneratorBlockEntity gen = r.machine(2, -2, 0, ModBlocks.SIMPLE_GENERATOR, 0, new ItemStack(Items.COAL, 2));
		gen.fastForward(1);
		check.accept(gen.isBurning() && r.world.getBlockState(r.at(2, -2, 0)).get(SimpleGeneratorBlock.LIT), "generator lights on coal");
		check.accept(gen.getStack(0).getCount() == 1, "generator took one coal");
		gen.fastForward(Spu.GENERATOR_TICKS_PER_SPU);
		check.accept(gen.getEnergy() == Power.spu(1), "one SPU per " + Spu.GENERATOR_TICKS_PER_SPU + " burn ticks, got " + gen.getEnergy());
		SimpleGeneratorBlockEntity oneCoal = r.machine(10, -2, 0, ModBlocks.SIMPLE_GENERATOR, 0, new ItemStack(Items.COAL, 1));
		oneCoal.fastForward(1700);
		check.accept(oneCoal.getEnergy() == Power.spu(320), "one coal makes 320 SPU, got " + oneCoal.getEnergy());
		// a nearly full generator pauses its burn once full instead of wasting the coal, and resumes when drained
		SimpleGeneratorBlockEntity paused = r.machine(8, -2, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX - Power.spu(1), new ItemStack(Items.COAL, 2));
		paused.fastForward(Spu.GENERATOR_TICKS_PER_SPU * 5);
		check.accept(paused.getEnergy() == Spu.GENERATOR_MAX && paused.isBurning() && paused.getStack(0).getCount() == 1, "a full generator keeps its burn paused");
		paused.setEnergy(0);
		paused.fastForward(Spu.GENERATOR_TICKS_PER_SPU * 5);
		check.accept(paused.getEnergy() == Power.spu(5) && paused.getStack(0).getCount() == 1, "drained, it resumes the same coal, got " + paused.getEnergy());
		SimpleGeneratorBlockEntity lava = r.machine(4, -2, 0, ModBlocks.SIMPLE_GENERATOR, 0, new ItemStack(Items.LAVA_BUCKET));
		lava.fastForward(1);
		check.accept(lava.getStack(0).isOf(Items.BUCKET), "lava bucket leaves a bucket");
		SimpleGeneratorBlockEntity full = r.machine(6, -2, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX, new ItemStack(Items.COAL, 4));
		full.fastForward(1);
		check.accept(!full.isBurning() && full.getStack(0).getCount() == 4, "a full generator takes no fuel");

		// burr mill: one grind per 100 ticks; won't start without the power for it
		BurrMillBlockEntity mill = r.machine(2, 2, 0, ModBlocks.BURR_MILL, Spu.MILL_MAX, new ItemStack(Items.IRON_INGOT, 2));
		mill.fastForward(Spu.MILL_DEFAULT_TICKS);
		check.accept(mill.getStack(1).isOf(ModItems.IRON_DUST) && mill.getStack(1).getCount() == 1, "mill made one iron dust");
		check.accept(mill.getEnergy() == Spu.MILL_MAX - Spu.MILL_PER_GRIND && mill.getStack(0).getCount() == 1, "mill spent " + Spu.MILL_PER_GRIND + " RF and one ingot");
		BurrMillBlockEntity weak = r.machine(4, 2, 0, ModBlocks.BURR_MILL, Spu.MILL_PER_GRIND - 1, new ItemStack(Items.IRON_INGOT, 2));
		weak.fastForward(Spu.MILL_DEFAULT_TICKS * 2);
		check.accept(weak.getStack(1).isEmpty(), "mill without enough SPU doesn't grind");
		BurrMillBlockEntity doubler = r.machine(12, 2, 0, ModBlocks.BURR_MILL, Spu.MILL_MAX, new ItemStack(Items.RAW_IRON, 1));
		doubler.fastForward(Spu.MILL_DEFAULT_TICKS + 5);
		check.accept(doubler.getStack(1).isOf(ModItems.IRON_DUST) && doubler.getStack(1).getCount() == 2 && doubler.getStack(0).isEmpty(),
			"the mill grinds one raw iron into two iron dust, got " + doubler.getStack(1));

		// machining table: preview, craft, cost, empty grid after
		ItemStack i = new ItemStack(Items.IRON_INGOT);
		MachiningTableBlockEntity table = r.machine(8, 2, 0, ModBlocks.MACHINING_TABLE, Spu.TABLE_MAX, i.copy(), ItemStack.EMPTY, i.copy(), ItemStack.EMPTY, i.copy(), i.copy(), i.copy(), i.copy());
		check.accept(table.preview().isOf(ModItems.BURR), "table shows a burr");
		ItemStack made = table.craft();
		check.accept(made.isOf(ModItems.BURR) && table.getEnergy() == Spu.TABLE_MAX - Spu.TABLE_PER_CRAFT && table.isEmpty(), "table crafted a burr for " + Spu.TABLE_PER_CRAFT + " RF and used the grid");
		check.accept(table.craft().isEmpty(), "nothing left to craft");
		MachiningTableBlockEntity flat = r.machine(10, 2, 0, ModBlocks.MACHINING_TABLE, Spu.TABLE_PER_CRAFT - 1, new ItemStack(ModItems.LITHIUM_INGOT), new ItemStack(ModItems.LITHIUM_INGOT),
			ItemStack.EMPTY, ItemStack.EMPTY, new ItemStack(ModItems.LITHIUM_INGOT), new ItemStack(ModItems.LITHIUM_INGOT));
		check.accept(flat.preview().isEmpty(), "table with too little SPU shows nothing");
		flat.receiveCopperEnergy(5);
		check.accept(flat.preview().isOf(ModItems.LITHIUM_PLATE), "powering the table shows the plate");

		// direct contact: a generator pushes into the machine beside it
		r.machine(2, 0, 0, ModBlocks.SIMPLE_GENERATOR, 2 * Spu.WIRE_PER_SECOND);
		BurrMillBlockEntity beside = r.machine(3, 0, 0, ModBlocks.BURR_MILL, 0);
		((MachineBlockEntity) r.machine(2, 0, 0)).fastForward(Spu.PULSE);
		check.accept(beside.getEnergy() == Spu.WIRE_PER_SECOND, "generator powers a machine touching it");
	}

	private static void batteries(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 12, -3, 3, 3);
		SimpleGeneratorBlockEntity gen = r.machine(2, -2, 0, ModBlocks.SIMPLE_GENERATOR, 1_000, ItemStack.EMPTY, new ItemStack(ModItems.LITHIUM_BATTERY));
		gen.fastForward(2 * Spu.PULSE);
		check.accept(LithiumBatteryItem.getEnergy(gen.getStack(1)) == 2 * Spu.BATTERY_PER_SECOND && gen.getEnergy() == 1_000 - 2 * Spu.BATTERY_PER_SECOND,
			"generator charges a battery " + Spu.BATTERY_PER_SECOND + " RF/s, battery " + LithiumBatteryItem.getEnergy(gen.getStack(1)) + ", generator " + gen.getEnergy());

		BatteryBufferBlockEntity buf = r.machine(2, 2, 0, ModBlocks.BATTERY_BUFFER, 0, LithiumBatteryItem.charged(ModItems.LITHIUM_BATTERY, Spu.BATTERY_MAX));
		buf.fastForward(2 * Spu.PULSE);
		check.accept(buf.getEnergy() == 2 * Spu.BATTERY_PER_SECOND && LithiumBatteryItem.getEnergy(buf.getStack(0)) == Spu.BATTERY_MAX - 2 * Spu.BATTERY_PER_SECOND,
			"buffer drains a battery " + Spu.BATTERY_PER_SECOND + " RF/s, has " + buf.getEnergy());
		check.accept(r.world.getBlockState(r.at(2, 2, 0)).get(BatteryBufferBlock.CHARGE) == 1, "buffer front shows one bar");
		buf.setEnergy(Spu.BUFFER_MAX);
		buf.fastForward(1);
		check.accept(r.world.getBlockState(r.at(2, 2, 0)).get(BatteryBufferBlock.CHARGE) == 4, "full buffer shows four bars");

		// buffer -> wire -> mill, but never into another buffer
		r.dust(3, 6, 2, 0);
		BurrMillBlockEntity mill = r.machine(7, 2, 0, ModBlocks.BURR_MILL, 0);
		BatteryBufferBlockEntity other = r.machine(5, 3, 0, ModBlocks.BATTERY_BUFFER, 0);
		check.accept(glow(r, 3, 2, 0) == 15, "a charged buffer lights its wire");
		buf.fastForward(Spu.PULSE);
		check.accept(mill.getEnergy() == Spu.WIRE_PER_SECOND, "buffer powers the mill down the wire");
		check.accept(other.getEnergy() == 0, "buffer doesn't feed another buffer");
		// generator -> buffer
		SimpleGeneratorBlockEntity feeder = r.machine(5, 4, 0, ModBlocks.SIMPLE_GENERATOR, 2 * Spu.WIRE_PER_SECOND);
		feeder.fastForward(Spu.PULSE);
		check.accept(other.getEnergy() == Spu.WIRE_PER_SECOND, "generator fills a buffer beside it, got " + other.getEnergy());
	}

	private static void hopperRules(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 6, -2, 2, 3);
		BurrMillBlockEntity mill = r.machine(2, 0, 0, ModBlocks.BURR_MILL, 0);
		check.accept(mill.canInsert(0, new ItemStack(Items.IRON_INGOT), Direction.UP), "hoppers put ingots into the mill");
		check.accept(!mill.canInsert(0, new ItemStack(Items.SAND), Direction.UP), "hoppers can't put sand into the mill");
		check.accept(Arrays.equals(mill.getAvailableSlots(Direction.DOWN), new int[]{BurrMillBlockEntity.SLOT_OUTPUT}), "hoppers take dust from the mill's bottom");
		SimpleGeneratorBlockEntity gen = r.machine(4, 0, 0, ModBlocks.SIMPLE_GENERATOR, 0);
		check.accept(gen.canInsert(0, new ItemStack(Items.COAL), Direction.UP) && !gen.canInsert(0, new ItemStack(Items.DIRT), Direction.UP), "generator takes fuel only");
		check.accept(gen.canInsert(1, new ItemStack(ModItems.LITHIUM_BATTERY), Direction.NORTH), "generator takes a battery from the side");
		check.accept(!gen.canExtract(1, new ItemStack(ModItems.LITHIUM_BATTERY), Direction.DOWN), "an uncharged battery stays in the generator");
		check.accept(gen.canExtract(1, LithiumBatteryItem.charged(ModItems.LITHIUM_BATTERY, Spu.BATTERY_MAX), Direction.DOWN), "a full battery comes out the bottom");
		MachiningTableBlockEntity table = r.machine(2, 2, 0, ModBlocks.MACHINING_TABLE, 0);
		check.accept(table.getAvailableSlots(Direction.UP).length == 0, "hoppers leave the machining table alone");
	}

	private static List<ItemStack> drops(ServerWorld world, BlockPos pos, ItemStack tool) {
		BlockState s = world.getBlockState(pos);
		BlockEntity be = world.getBlockEntity(pos);
		return Block.getDroppedStacks(s, world, pos, be, null, tool);
	}

	private static void drops(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 6, -2, 2, 3);
		ServerWorld w = r.world;
		r.set(2, 0, 0, ModBlocks.LITHIUM_ORE);
		ItemStack pick = new ItemStack(Items.IRON_PICKAXE);
		check.accept(drops(w, r.at(2, 0, 0), pick).stream().anyMatch(s -> s.isOf(ModItems.RAW_LITHIUM)), "lithium ore drops raw lithium");
		ItemStack silk = new ItemStack(Items.IRON_PICKAXE);
		silk.addEnchantment(w.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
		check.accept(drops(w, r.at(2, 0, 0), silk).stream().anyMatch(s -> s.isOf(ModBlocks.LITHIUM_ORE.asItem())), "silk touch drops the ore block");
		for (Block b : List.of(ModBlocks.LITHIUM_ORE, ModBlocks.DEEPSLATE_LITHIUM_ORE, ModBlocks.SIMPLE_GENERATOR, ModBlocks.BURR_MILL, ModBlocks.AUTO_MACHINING_TABLE, ModBlocks.BATTERY_BUFFER))
			check.accept(b.getDefaultState().isIn(BlockTags.PICKAXE_MINEABLE), Registries.BLOCK.getId(b) + " mines with a pickaxe");
		check.accept(ModBlocks.MACHINING_TABLE.getDefaultState().isIn(BlockTags.AXE_MINEABLE), "machining table mines with an axe");
		check.accept(ModBlocks.LITHIUM_ORE.getDefaultState().isIn(BlockTags.NEEDS_STONE_TOOL), "lithium ore needs a stone pickaxe");
		for (Block b : List.of(ModBlocks.RUBY_ORE, ModBlocks.DEEPSLATE_RUBY_ORE, ModBlocks.SAPPHIRE_ORE, ModBlocks.DEEPSLATE_SAPPHIRE_ORE)) {
			Item raw = RubiesCommand.isRuby(b.getDefaultState()) ? ModItems.RAW_RUBY : ModItems.RAW_SAPPHIRE;
			r.set(2, 0, 0, b);
			check.accept(b.getDefaultState().isIn(BlockTags.PICKAXE_MINEABLE) && b.getDefaultState().isIn(BlockTags.NEEDS_IRON_TOOL), Registries.BLOCK.getId(b) + " needs an iron pickaxe");
			check.accept(drops(w, r.at(2, 0, 0), pick).stream().anyMatch(s -> s.isOf(raw)), Registries.BLOCK.getId(b) + " drops " + raw);
			check.accept(drops(w, r.at(2, 0, 0), silk).stream().anyMatch(s -> s.isOf(b.asItem())), "silk touch keeps " + Registries.BLOCK.getId(b));
		}
		r.set(2, 0, 0, Blocks.AIR);
		r.machine(4, 0, 0, ModBlocks.BURR_MILL, 42);
		List<ItemStack> millDrops = drops(w, r.at(4, 0, 0), pick);
		check.accept(millDrops.stream().anyMatch(s -> s.isOf(ModBlocks.BURR_MILL.asItem()) && s.getOrDefault(ModComponents.ENERGY, 0) == 42), "a broken mill keeps its 42 RF: " + millDrops);
		BurrMillBlockEntity placed = r.machine(4, 2, 0, ModBlocks.BURR_MILL, 0);
		placed.readComponents(millDrops.getFirst());
		check.accept(placed.getEnergy() == 42, "placing it back restores the power, got " + placed.getEnergy());
		r.set(2, 2, 0, ModBlocks.COPPER_DUST);
		check.accept(drops(w, r.at(2, 2, 0), ItemStack.EMPTY).stream().anyMatch(s -> s.isOf(ModItems.COPPER_DUST)), "copper dust drops itself");
	}

	private static ItemStack cook(ServerWorld world, net.minecraft.recipe.RecipeType<? extends net.minecraft.recipe.AbstractCookingRecipe> type, Item in) {
		var input = new net.minecraft.recipe.input.SingleStackRecipeInput(new ItemStack(in));
		return world.getRecipeManager().getFirstMatch(type, input, world).map(r -> r.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private static void registries(ServerWorld world, BiConsumer<Boolean, String> check) {
		for (var type : List.of(net.minecraft.recipe.RecipeType.SMELTING, net.minecraft.recipe.RecipeType.BLASTING))
			for (Item in : List.of(ModItems.RAW_LITHIUM, ModBlocks.LITHIUM_ORE.asItem(), ModBlocks.DEEPSLATE_LITHIUM_ORE.asItem()))
				check.accept(cook(world, type, in).isOf(ModItems.LITHIUM_INGOT), in + " cooks into a lithium ingot (" + type + ")");
		for (var type : List.of(net.minecraft.recipe.RecipeType.SMELTING, net.minecraft.recipe.RecipeType.BLASTING)) {
			check.accept(cook(world, type, ModItems.RAW_RUBY).isOf(ModItems.RUBY), "raw ruby cooks into a ruby (" + type + ")");
			check.accept(cook(world, type, ModItems.RAW_SAPPHIRE).isOf(ModItems.SAPPHIRE), "raw sapphire cooks into a sapphire (" + type + ")");
		}
		check.accept(Registries.ITEM.get(Identifier.of("cheloniculture", "raw_ruby")) == ModItems.RAW_RUBY && Registries.ITEM.get(Identifier.of(Rubies.OLD_ID, "burr")) == ModItems.BURR,
			"old ids (cheloniculture:raw_ruby, devinemod:burr) load as the Rubies items");
		check.accept(Registries.BLOCK_ENTITY_TYPE.get(Identifier.of(Rubies.OLD_ID, "burr_mill")) == ModBlocks.BURR_MILL_BE, "old block entity id devinemod:burr_mill loads as the burr mill");
		check.accept(cook(world, net.minecraft.recipe.RecipeType.SMELTING, Items.COPPER_INGOT).isEmpty(), "copper dust only comes from the burr mill, not a furnace");
		var placed = world.getRegistryManager().getOrThrow(RegistryKeys.PLACED_FEATURE);
		check.accept(placed.contains(ModWorld.LITHIUM_ORE) && placed.contains(ModWorld.LITHIUM_ORE_DRY), "lithium ore features are registered");
		check.accept(placed.contains(ModWorld.RUBY_ORE_PATCH) && placed.contains(ModWorld.SAPPHIRE_ORE_PATCH), "the ruby and sapphire ore patch features are registered");
		try (var in = Rubies.class.getResourceAsStream("/assets/rubies/lang/en_us.json")) {
			JsonObject lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
			for (Identifier id : Registries.ITEM.getIds()) if (id.getNamespace().equals(Rubies.MOD_ID))
				check.accept(lang.has(Registries.ITEM.get(id).getTranslationKey()), "lang has " + Registries.ITEM.get(id).getTranslationKey());
			for (String key : List.of("itemGroup.rubies", "tooltip.rubies.spu", "tooltip.rubies.stored", "gui.rubies.needs", "gui.rubies.pattern", "gui.rubies.stock"))
				check.accept(lang.has(key), "lang has " + key);
			for (String rig : RubiesCommand.RIGS) check.accept(lang.has("command.rubies.rig." + rig), "lang has command.rubies.rig." + rig);
		} catch (Exception e) {
			check.accept(false, "couldn't read the lang file: " + e);
		}
	}

	/**
	 * Runs a gem's patch feature (the one world generation places) in a block of stone over deepslate, a few times:
	 * each run should leave a dense cluster, with stone ore above and deepslate ore below, close around its center.
	 */
	private static void gemPatch(ServerWorld world, BlockPos center, String gem, net.minecraft.registry.RegistryKey<net.minecraft.world.gen.feature.PlacedFeature> patch,
		Block inStone, Block inDeepslate, BiConsumer<Boolean, String> check) {
		var feature = world.getRegistryManager().getOrThrow(RegistryKeys.PLACED_FEATURE).getOptional(patch)
			.map(e -> e.value().feature().value()).orElse(null);
		if (feature == null) { check.accept(false, "no " + gem + " patch feature"); return; }
		int h = 9, v = 6;
		BlockPos lo = center.add(-h, -v, -h), hi = center.add(h, v, h);
		int stoneOre = 0, deepOre = 0, smallest = Integer.MAX_VALUE, farthest = 0;
		try {
			for (long seed = 1; seed <= 4; seed++) {
				for (BlockPos p : BlockPos.iterate(lo, hi)) world.setBlockState(p, (p.getY() < center.getY() ? Blocks.DEEPSLATE : Blocks.STONE).getDefaultState(), Block.NOTIFY_LISTENERS);
				feature.generate(world, world.getChunkManager().getChunkGenerator(), net.minecraft.util.math.random.Random.create(seed), center);
				int count = 0;
				for (BlockPos p : BlockPos.iterate(lo, hi)) {
					BlockState s = world.getBlockState(p);
					if (!s.isOf(inStone) && !s.isOf(inDeepslate)) continue;
					count++;
					if (s.isOf(inStone)) stoneOre++; else deepOre++;
					farthest = Math.max(farthest, Math.max(Math.abs(p.getX() - center.getX()), Math.abs(p.getZ() - center.getZ())));
				}
				smallest = Math.min(smallest, count);
			}
		} finally {
			for (BlockPos p : BlockPos.iterate(lo, hi)) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		check.accept(smallest >= 15, "every " + gem + " patch has at least 15 ore, smallest had " + smallest);
		check.accept(stoneOre > 0 && deepOre > 0, gem + " patches use the stone ore in stone and the deepslate ore in deepslate (" + stoneOre + "/" + deepOre + ")");
		check.accept(farthest <= 8, "a " + gem + " patch stays within 8 blocks of its center, reached " + farthest);
	}

	private Selftest() {}
}
