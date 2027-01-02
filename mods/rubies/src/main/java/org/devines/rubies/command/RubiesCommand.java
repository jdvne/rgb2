package org.devines.rubies.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeverBlock;
import net.minecraft.block.RedstoneWireBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.packcore.Power;
import org.devines.rubies.Rubies;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.ModItems;
import org.devines.rubies.Spu;
import org.devines.rubies.item.LithiumBatteryItem;
import org.devines.rubies.machine.AutoMachiningTableBlockEntity;
import org.devines.rubies.machine.MachineBlockEntity;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.rubies.recipe.ModRecipes;

import java.util.ArrayList;
import java.util.List;

/**
 * /rubies (op only): test rigs for playtesting, fast-forward, energy, an ore finder, a kit, and the checks that
 * {@code ./dev smoke} and {@code ./dev worldgen} run.
 */
public final class RubiesCommand {
	/** Self-test checks that synergies add. */
	public static final List<java.util.function.BiConsumer<net.minecraft.server.world.ServerWorld, java.util.function.BiConsumer<Boolean, String>>> EXTRA_CHECKS = new java.util.ArrayList<>();
	static final List<String> RIGS = List.of("power", "range", "climb", "redstone", "battery", "hoppers", "table", "auto", "grinding");
	/** What the grinding rig shows, rows of five from the left. End stone grinds only with Cheloniculture; synergies add their own. */
	public static final List<Item> GRINDS = new ArrayList<>(List.of(Items.STONE, Items.COBBLESTONE, Items.GRAVEL, Items.DEEPSLATE, Items.COBBLED_DEEPSLATE,
		Items.MOSSY_COBBLESTONE, Items.DIRT, ModItems.RAW_LITHIUM, ModItems.RAW_SAPPHIRE, Items.END_STONE));
	static final List<String> ORES = List.of("lithium", "ruby", "sapphire");
	private static final SuggestionProvider<ServerCommandSource> RIG_NAMES = (c, b) -> CommandSource.suggestMatching(RIGS, b);

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal(Rubies.MOD_ID).requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.literal("rig").then(CommandManager.argument("name", StringArgumentType.word()).suggests(RIG_NAMES)
				.executes(c -> rig(c, StringArgumentType.getString(c, "name")))))
			.then(CommandManager.literal("ff").then(CommandManager.argument("seconds", IntegerArgumentType.integer(1, 3600))
				.executes(c -> fastForward(c, IntegerArgumentType.getInteger(c, "seconds")))))
			.then(CommandManager.literal("energy").then(CommandManager.argument("spu", IntegerArgumentType.integer(0, 100000))
				.executes(c -> energy(c, IntegerArgumentType.getInteger(c, "spu")))))
			.then(CommandManager.literal("ore").executes(c -> ore(c, "lithium"))
				.then(CommandManager.argument("kind", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(ORES, b))
					.executes(c -> ore(c, StringArgumentType.getString(c, "kind")))))
			.then(CommandManager.literal("kit").executes(RubiesCommand::kit))
			.then(CommandManager.literal("worldgen").executes(c -> OreChecks.run(c.getSource())))
			.then(CommandManager.literal("selftest").executes(c -> {
				try { return Selftest.run(c.getSource()); }
				catch (Throwable e) { Rubies.LOGGER.error("RUBIES_SELFTEST FAIL: threw", e); throw e; }
			})));
	}

	private static void say(ServerCommandSource src, String key, Object... args) {
		src.sendFeedback(() -> Text.translatable(key, args), false);
	}

	private static void give(PlayerEntity player, ItemStack... stacks) {
		for (ItemStack s : stacks) player.getInventory().offerOrDrop(s);
	}

	private static ItemStack stack(Item item, int count) { return new ItemStack(item, count); }

	// ---- rigs -----------------------------------------------------------------------------------------------------

	private static int rig(CommandContext<ServerCommandSource> c, String name) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		if (!RIGS.contains(name)) { c.getSource().sendError(Text.literal("Rigs: " + String.join(", ", RIGS))); return 0; }
		Rig rig = new Rig(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
		build(rig, name, player);
		say(c.getSource(), "command.rubies.rig." + name);
		return 1;
	}

	/** The rigs; {@code player} may be null (self test). */
	static void build(Rig rig, String name, PlayerEntity player) {
		ItemStack none = ItemStack.EMPTY;
		switch (name) {
			case "power" -> {   // generator with coal -> 7 dust -> burr mill with iron; a machining table on the wire's side
				rig.clear(1, 11, -3, 3, 4);
				rig.machine(2, 0, 0, ModBlocks.SIMPLE_GENERATOR, 0, stack(Items.COAL, 8));
				rig.machine(10, 0, 0, ModBlocks.BURR_MILL, 0, stack(Items.IRON_INGOT, 16));
				rig.machine(6, 1, 0, ModBlocks.MACHINING_TABLE, 0);
				rig.dust(3, 9, 0, 0);
				if (player != null) give(player, stack(ModItems.COPPER_DUST, 32), stack(Items.COAL, 16), stack(Items.IRON_INGOT, 16), stack(ModItems.LITHIUM_INGOT, 8));
			}
			case "range" -> {   // charged generator, 17 dust: a mill at the 15th (in reach) and one past the 17th (out of reach)
				rig.clear(1, 21, -2, 2, 3);
				rig.machine(2, 0, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX);
				rig.machine(17, 1, 0, ModBlocks.BURR_MILL, 0, stack(Items.IRON_INGOT, 16));
				rig.machine(20, 0, 0, ModBlocks.BURR_MILL, 0, stack(Items.IRON_INGOT, 16));
				rig.dust(3, 19, 0, 0);
			}
			case "climb" -> {   // two lanes up a step and down again; the right lane has a block over its bottom dust
				rig.clear(1, 9, -3, 3, 4);
				for (int lane : new int[]{-2, 2}) {
					rig.machine(2, lane, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX);
					rig.set(4, lane, 0, Blocks.STONE);
					rig.set(5, lane, 0, Blocks.STONE);
					rig.machine(7, lane, 0, ModBlocks.BURR_MILL, 0, stack(Items.IRON_INGOT, 8));
					rig.set(3, lane, 0, ModBlocks.COPPER_DUST);
					rig.set(4, lane, 1, ModBlocks.COPPER_DUST);
					rig.set(5, lane, 1, ModBlocks.COPPER_DUST);
					rig.set(6, lane, 0, ModBlocks.COPPER_DUST);
				}
				rig.set(3, 2, 1, Blocks.STONE); // a block over the right lane's first dust: no climbing there
			}
			case "redstone" -> { // copper wire into a redstone lamp, and a redstone line with a lever beside it
				rig.clear(1, 9, -2, 3, 3);
				rig.machine(2, 0, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX);
				rig.dust(3, 6, 0, 0);
				rig.set(7, 0, 0, Blocks.REDSTONE_LAMP);
				rig.set(2, 1, 0, Blocks.LEVER.getDefaultState().with(LeverBlock.FACE, net.minecraft.block.enums.BlockFace.FLOOR));
				for (int f = 3; f <= 7; f++) rig.set(f, 1, 0, Blocks.REDSTONE_WIRE);
				rig.set(8, 1, 0, Blocks.REDSTONE_LAMP); // one past the copper lamp: a powered lamp would light its neighbor
			}
			case "battery" -> {  // left: generator charging an empty battery; right: buffer draining a full battery into a mill
				rig.clear(1, 8, -3, 3, 3);
				rig.machine(2, -2, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX, none, new ItemStack(ModItems.LITHIUM_BATTERY));
				rig.machine(2, 2, 0, ModBlocks.BATTERY_BUFFER, 0, LithiumBatteryItem.charged(ModItems.LITHIUM_BATTERY, Spu.BATTERY_MAX));
				rig.machine(7, 2, 0, ModBlocks.BURR_MILL, 0, stack(Items.IRON_INGOT, 16));
				rig.dust(3, 6, 2, 0);
				if (player != null) give(player, LithiumBatteryItem.charged(ModItems.LITHIUM_BATTERY, Spu.BATTERY_MAX), new ItemStack(ModItems.LITHIUM_BATTERY));
			}
			case "hoppers" -> {  // hopper feeds coal into a generator and iron into a mill beside it; a hopper under the mill fills a chest
				rig.clear(1, 6, -2, 2, 5);
				rig.set(3, 0, 0, Blocks.CHEST);
				rig.set(3, 0, 1, Blocks.HOPPER);
				rig.machine(3, 0, 2, ModBlocks.BURR_MILL, 0);
				rig.set(3, 0, 3, Blocks.HOPPER);
				rig.machine(3, -1, 2, ModBlocks.SIMPLE_GENERATOR, 0);
				rig.set(3, -1, 3, Blocks.HOPPER);
				rig.set(3, -1, 1, Blocks.STONE);
				if (rig.world.getBlockEntity(rig.at(3, 0, 3)) instanceof HopperBlockEntity h) h.setStack(0, stack(Items.IRON_INGOT, 16));
				if (rig.world.getBlockEntity(rig.at(3, -1, 3)) instanceof HopperBlockEntity h) h.setStack(0, stack(Items.COAL, 16));
			}
			case "table" -> {    // a charged machining table with a mirrored burr already laid out
				rig.clear(1, 4, -2, 2, 3);
				ItemStack i = stack(Items.IRON_INGOT, 1);
				rig.machine(2, 0, 0, ModBlocks.MACHINING_TABLE, 5 * Spu.TABLE_PER_CRAFT, none, i.copy(), none, i.copy(), i.copy(), i.copy(), i.copy(), i.copy());
				if (player != null) give(player, stack(ModItems.LITHIUM_INGOT, 8), stack(Items.IRON_INGOT, 12));
			}
			case "auto" -> {     // two auto tables, each fed by a chest and a hopper above and emptied by a hopper below, on one generator between them
				rig.clear(1, 5, -3, 3, 6);
				rig.set(3, 0, 1, Blocks.STONE);
				rig.machine(3, 0, 2, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX, stack(Items.COAL, 16));
				List<MachiningRecipe> recipes = machining(rig.world);
				autoTable(rig, 3, -2, recipes.stream().filter(m -> m.result().isOf(ModItems.BURR)).findFirst().orElseThrow());
				autoTable(rig, 3, 2, recipes.getFirst());
				for (int r : new int[]{-1, 1}) { rig.set(3, r, 1, Blocks.STONE); rig.set(3, r, 2, ModBlocks.COPPER_DUST); }
				if (player != null) give(player, stack(ModItems.LITHIUM_INGOT, 16), stack(Items.BUCKET, 1));
			}
			case "grinding" -> { // a charged mill for everything that isn't an ingot or an old ore, whatever mod or synergy grinds it
				rig.clear(1, (GRINDS.size() + 4) / 5 * 2 + 1, -5, 5, 3);
				int at = 0;
				for (Item in : GRINDS) {
					if (!grinds(rig.world, in)) continue;
					rig.machine(2 + at / 5 * 2, at % 5 * 2 - 4, 0, ModBlocks.BURR_MILL, Spu.MILL_MAX, stack(in, 8));
					at++;
				}
			}
			default -> throw new IllegalArgumentException(name);
		}
	}

	/** Every machining recipe, whichever mod's, the one with the most kinds of parts first. */
	static List<MachiningRecipe> machining(ServerWorld world) {
		return world.getRecipeManager().values().stream().filter(e -> e.value() instanceof MachiningRecipe)
			.sorted(java.util.Comparator.comparingInt((net.minecraft.recipe.RecipeEntry<?> e) -> -((MachiningRecipe) e.value()).key().size()).thenComparing(e -> e.id().getValue()))
			.map(e -> (MachiningRecipe) e.value()).toList();
	}

	/** An item for each cell of a recipe's first layout. */
	static List<ItemStack> parts(MachiningRecipe recipe) {
		var layout = recipe.layouts().getFirst();
		List<ItemStack> out = new ArrayList<>();
		for (int i = 0; i < AutoMachiningTableBlockEntity.GRID; i++)
			out.add(layout.containsKey(i) ? new ItemStack(layout.get(i).getMatchingItems().findFirst().orElseThrow().value()) : ItemStack.EMPTY);
		return out;
	}

	/** An auto table two up, set to {@code recipe} with parts for 4 in stock and for 8 more in the chest above it. */
	private static void autoTable(Rig rig, int f, int r, MachiningRecipe recipe) {
		rig.set(f, r, 0, Blocks.CHEST);
		rig.set(f, r, 1, Blocks.HOPPER);
		AutoMachiningTableBlockEntity table = rig.machine(f, r, 2, ModBlocks.AUTO_MACHINING_TABLE, Spu.AUTO_TABLE_MAX);
		rig.set(f, r, 3, Blocks.HOPPER);
		rig.set(f, r, 4, Blocks.CHEST);
		List<ItemStack> parts = parts(recipe);
		for (int i = 0; i < parts.size(); i++) {
			if (parts.get(i).isEmpty()) continue;
			table.setPattern(i, parts.get(i));
			table.setStack(i, parts.get(i).copyWithCount(4));
			if (rig.world.getBlockEntity(rig.at(f, r, 4)) instanceof ChestBlockEntity chest) chest.setStack(i, parts.get(i).copyWithCount(8));
		}
	}

	// ---- time, energy, ore, kit -----------------------------------------------------------------------------------

	private static List<MachineBlockEntity> machinesNear(ServerCommandSource src, int radius) {
		List<MachineBlockEntity> out = new ArrayList<>();
		BlockPos center = BlockPos.ofFloored(src.getPosition());
		for (BlockPos p : BlockPos.iterate(center.add(-radius, -radius, -radius), center.add(radius, radius, radius)))
			if (src.getWorld().getBlockEntity(p) instanceof MachineBlockEntity m) out.add(m);
		return out;
	}

	private static int fastForward(CommandContext<ServerCommandSource> c, int seconds) {
		List<MachineBlockEntity> machines = machinesNear(c.getSource(), 24);
		for (int t = 0; t < seconds * 20; t++) for (MachineBlockEntity m : machines) m.fastForward(1); // interleaved, so wire pushes land mid-run
		say(c.getSource(), "command.rubies.ff", machines.size(), seconds);
		return machines.size();
	}

	private static int energy(CommandContext<ServerCommandSource> c, int spu) {
		List<MachineBlockEntity> machines = machinesNear(c.getSource(), 8);
		for (MachineBlockEntity m : machines) m.setEnergy(Power.spu(spu));
		say(c.getSource(), "command.rubies.energy", machines.size(), spu);
		return machines.size();
	}

	/**
	 * Count one kind of ore in the chunks around you and take you to the nearest one (in a little air pocket). Chunks
	 * made before the ore was added have none, so if there's nothing here it tries fresh terrain further along your facing.
	 */
	private static int ore(CommandContext<ServerCommandSource> c, String kind) throws CommandSyntaxException {
		if (!ORES.contains(kind)) { c.getSource().sendError(Text.literal("Unknown ore: " + kind + " (" + String.join(", ", ORES) + ")")); return 0; }
		java.util.function.Predicate<BlockState> ore = oreOf(kind);
		Text name = Text.translatable("command.rubies.ore." + kind);
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		ServerWorld world = c.getSource().getWorld();
		Direction facing = player.getHorizontalFacing();
		int radius = 3, chunks = (radius * 2 + 1) * (radius * 2 + 1);
		for (int hop = 0; hop <= 3; hop++) {
			ChunkPos home = new ChunkPos(player.getChunkPos().x + facing.getOffsetX() * 128 * hop, player.getChunkPos().z + facing.getOffsetZ() * 128 * hop);
			Scan scan = scan(world, ore, home, radius, player.getBlockPos().withY(0).add(facing.getOffsetX() * 2048 * hop, 0, facing.getOffsetZ() * 2048 * hop));
			if (scan.nearest == null) continue;
			BlockPos stand = scan.nearest.offset(facing.getOpposite());
			for (BlockPos p : new BlockPos[]{stand, stand.up()}) if (!ore.test(world.getBlockState(p))) world.setBlockState(p, Blocks.AIR.getDefaultState());
			player.requestTeleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
			say(c.getSource(), hop == 0 ? "command.rubies.ore" : "command.rubies.ore.far", scan.count, chunks,
				String.format("%.1f", scan.count / (double) chunks), scan.nearest.getX(), scan.nearest.getY(), scan.nearest.getZ(), 2048 * hop, name);
			return scan.count;
		}
		say(c.getSource(), "command.rubies.ore.none", chunks, name);
		return 0;
	}

	private record Scan(int count, BlockPos nearest) {}

	/** Ore in the chunks within {@code radius} of {@code home} (generating them if needed); nearest to {@code from} by x/z, then height. */
	private static Scan scan(ServerWorld world, java.util.function.Predicate<BlockState> ore, ChunkPos home, int radius, BlockPos from) {
		int count = 0;
		BlockPos nearest = null;
		double best = Double.MAX_VALUE;
		for (int cx = -radius; cx <= radius; cx++) for (int cz = -radius; cz <= radius; cz++) {
			WorldChunk chunk = world.getChunk(home.x + cx, home.z + cz);
			ChunkSection[] sections = chunk.getSectionArray();
			for (int si = 0; si < sections.length; si++) {
				ChunkSection section = sections[si];
				if (section.isEmpty() || !section.hasAny(ore)) continue;
				int baseY = world.sectionIndexToCoord(si) << 4;
				for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
					if (!ore.test(section.getBlockState(x, y, z))) continue;
					count++;
					BlockPos p = chunk.getPos().getBlockPos(x, baseY + y, z);
					double d = p.withY(0).getSquaredDistance(from) + Math.abs(p.getY() - 40); // prefer near, and not too deep
					if (d < best) { best = d; nearest = p; }
				}
			}
		}
		return new Scan(count, nearest);
	}

	static boolean isLithium(BlockState s) { return s.isOf(ModBlocks.LITHIUM_ORE) || s.isOf(ModBlocks.DEEPSLATE_LITHIUM_ORE); }

	static boolean isRuby(BlockState s) { return s.isOf(ModBlocks.RUBY_ORE) || s.isOf(ModBlocks.DEEPSLATE_RUBY_ORE); }

	static boolean isSapphire(BlockState s) { return s.isOf(ModBlocks.SAPPHIRE_ORE) || s.isOf(ModBlocks.DEEPSLATE_SAPPHIRE_ORE); }

	/** @param kind one of {@link #ORES} */
	private static java.util.function.Predicate<BlockState> oreOf(String kind) {
		return switch (kind) {
			case "ruby" -> RubiesCommand::isRuby;
			case "sapphire" -> RubiesCommand::isSapphire;
			default -> RubiesCommand::isLithium;
		};
	}

	private static int kit(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		give(c.getSource().getPlayerOrThrow(),
			new ItemStack(ModBlocks.SIMPLE_GENERATOR), new ItemStack(ModBlocks.MACHINING_TABLE), new ItemStack(ModBlocks.AUTO_MACHINING_TABLE), new ItemStack(ModBlocks.BURR_MILL), new ItemStack(ModBlocks.BATTERY_BUFFER),
			new ItemStack(ModItems.LITHIUM_BATTERY), stack(ModItems.COPPER_DUST, 64), stack(ModItems.LITHIUM_INGOT, 16), stack(ModItems.RUBY, 16), stack(ModItems.SAPPHIRE, 16), stack(Items.IRON_INGOT, 32),
			stack(Items.GOLD_INGOT, 16), stack(Items.COPPER_INGOT, 16), stack(Items.COAL, 32), stack(Items.BRICK, 16));
		return 1;
	}

	// ---- helpers shared with the self test ------------------------------------------------------------------------

	static boolean grinds(ServerWorld world, Item in) {
		return world.getRecipeManager().getFirstMatch(ModRecipes.GRINDING, new SingleStackRecipeInput(stack(in, 1)), world).isPresent();
	}

	static boolean redstoneLit(ServerWorld world, BlockPos lamp) {
		BlockState s = world.getBlockState(lamp);
		return s.contains(net.minecraft.state.property.Properties.LIT) && s.get(net.minecraft.state.property.Properties.LIT);
	}

	static boolean redstoneConnects(ServerWorld world, BlockPos wire, Direction dir) {
		BlockState s = world.getBlockState(wire);
		return s.isOf(Blocks.REDSTONE_WIRE) && s.get(RedstoneWireBlock.DIRECTION_TO_WIRE_CONNECTION_PROPERTY.get(dir)).isConnected();
	}

	static int itemsAround(ServerWorld world, BlockPos pos, Item item) {
		return world.getEntitiesByType(EntityType.ITEM, new Box(pos).expand(3), e -> e.getStack().isOf(item)).stream().mapToInt(e -> e.getStack().getCount()).sum();
	}

	static ItemStack chestItem(ServerWorld world, BlockPos chest) {
		return world.getBlockEntity(chest) instanceof ChestBlockEntity c ? c.getStack(0) : ItemStack.EMPTY;
	}

	private RubiesCommand() {}
}
