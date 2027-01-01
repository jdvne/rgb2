package org.devines.cheloniculture.command;

import org.devines.cheloniculture.behavior.Duel;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.behavior.Pack;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerState;
import org.devines.cheloniculture.behavior.Roles;
import org.devines.cheloniculture.behavior.TurtleBrain;
import org.devines.cheloniculture.automation.TubeBlock;
import org.devines.cheloniculture.automation.TankParts;
import org.devines.cheloniculture.automation.NurseryBlock;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import org.devines.cheloniculture.ModScreens;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.serialization.JsonOps;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.climate.ClimateFamily;
import org.devines.cheloniculture.automation.*;
import org.devines.cheloniculture.item.TurtleCarrierItem;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.block.IncubatorBlock;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.mixin.MobEntityAccessor;
import org.devines.cheloniculture.mixin.TurtleEntityAccessor;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.screen.SaddleScreenHandler;
import net.minecraft.entity.Saddleable;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Marker;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** /cheloniculture spawn|demo|info|simulate|selftest  (op only; meant for balancing and automated checks). */
public final class ChelonicultureCommand {
	private static final SuggestionProvider<ServerCommandSource> TYPES = (ctx, b) -> CommandSource.suggestMatching(TurtleTypes.ids(), b);

	public static void register(CommandDispatcher<ServerCommandSource> d) {
		d.register(CommandManager.literal("cheloniculture").requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.literal("spawn").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> spawn(c, StringArgumentType.getString(c, "type"), false))
				.then(CommandManager.literal("baby").executes(c -> spawn(c, StringArgumentType.getString(c, "type"), true)))
				.then(CommandManager.literal("plain").executes(c -> CombatCommands.spawnPlain(c, StringArgumentType.getString(c, "type"), false)))
				.then(CommandManager.literal("tamed").executes(c -> CombatCommands.spawnPlain(c, StringArgumentType.getString(c, "type"), true)))))
			.then(CommandManager.literal("pair").then(CommandManager.argument("a", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> pair(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "a")))
				.then(CommandManager.argument("b", StringArgumentType.word()).suggests(TYPES)
					.executes(c -> pair(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"))))))
			.then(CommandManager.literal("lay").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> lay(c, StringArgumentType.getString(c, "type"), 2))
				.then(CommandManager.argument("eggs", IntegerArgumentType.integer(1, 4))
					.executes(c -> lay(c, StringArgumentType.getString(c, "type"), IntegerArgumentType.getInteger(c, "eggs"))))))
			.then(CommandManager.literal("incubate").then(CommandManager.argument("ticks", IntegerArgumentType.integer(1, 100000))
				.executes(c -> incubate(c, IntegerArgumentType.getInteger(c, "ticks")))
				.then(CommandManager.literal("all").executes(c -> incubateAll(c, IntegerArgumentType.getInteger(c, "ticks"))))))
			.then(CommandManager.literal("carrier").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> carrier(c, StringArgumentType.getString(c, "type"), false))
				.then(CommandManager.literal("baby").executes(c -> carrier(c, StringArgumentType.getString(c, "type"), true)))))
			.then(CommandManager.literal("tank").then(CommandManager.argument("width", IntegerArgumentType.integer(2, 16))
				.then(CommandManager.argument("depth", IntegerArgumentType.integer(2, 16))
					.executes(c -> tank(c, IntegerArgumentType.getInteger(c, "width"), IntegerArgumentType.getInteger(c, "depth"), NurseryRealm.OVERWORLD))
					.then(CommandManager.literal("nether").executes(c -> tank(c, IntegerArgumentType.getInteger(c, "width"), IntegerArgumentType.getInteger(c, "depth"), NurseryRealm.NETHER)))
					.then(CommandManager.literal("end").executes(c -> tank(c, IntegerArgumentType.getInteger(c, "width"), IntegerArgumentType.getInteger(c, "depth"), NurseryRealm.END))))))
			.then(CommandManager.literal("machines").then(CommandManager.argument("ticks", IntegerArgumentType.integer(1, 24000))
				.executes(c -> machines(c, IntegerArgumentType.getInteger(c, "ticks")))))
			.then(CommandManager.literal("showcase").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> showcase(c, StringArgumentType.getString(c, "type")))
				.then(CommandManager.literal("ready").executes(c -> showcaseReady(c, StringArgumentType.getString(c, "type"))))))
			.then(TurtleRigs.command())
			.then(CommandManager.literal("demo").executes(ChelonicultureCommand::demo))
			.then(CommandManager.literal("lineup").executes(ChelonicultureCommand::lineup))
			.then(CommandManager.literal("clutch").then(CommandManager.argument("a", StringArgumentType.word()).suggests(TYPES)
				.then(CommandManager.argument("b", StringArgumentType.word()).suggests(TYPES)
					.executes(c -> clutch(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"))))))
			.then(HabitatCommands.node())
			.then(FloorCommands.node())
			.then(CommandManager.literal("visit").then(CommandManager.argument("structure", StringArgumentType.word())
				.suggests((ctx, b) -> CommandSource.suggestMatching(STRUCTURES, b))
				.executes(c -> visit(c, StringArgumentType.getString(c, "structure")))))
			.then(NestCommands.node())
			.then(CommandManager.literal("worldgen").executes(c -> NestChecks.worldgen(c.getSource())))
			.then(CommandManager.literal("nesteggs").executes(c -> nestEggs(c, null, null))
				.then(CommandManager.literal("pool").then(CommandManager.argument("pool", StringArgumentType.word())
					.suggests((ctx, b) -> CommandSource.suggestMatching(java.util.Arrays.stream(org.devines.cheloniculture.world.NestEggs.Pool.values()).map(org.devines.cheloniculture.world.NestEggs.Pool::asString), b))
					.executes(c -> nestEggsFrom(c, StringArgumentType.getString(c, "pool")))))
				.then(CommandManager.argument("a", StringArgumentType.word()).suggests(TYPES)
					.then(CommandManager.argument("b", StringArgumentType.word()).suggests(TYPES)
						.executes(c -> nestEggs(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"))))))
			.then(CommandManager.literal("wildclutch").then(CommandManager.argument("pool", StringArgumentType.word())
				.suggests((ctx, b) -> CommandSource.suggestMatching(java.util.Arrays.stream(org.devines.cheloniculture.world.NestEggs.Pool.values()).map(org.devines.cheloniculture.world.NestEggs.Pool::asString), b))
				.executes(c -> wildClutch(c, StringArgumentType.getString(c, "pool")))))
			.then(CommandManager.literal("eggkit").executes(ChelonicultureCommand::eggKit))
			.then(CommandManager.literal("hatch").executes(ChelonicultureCommand::hatch))
			.then(CommandManager.literal("tuberace").executes(ChelonicultureCommand::tubeRace))
			.then(CommandManager.literal("tubeturtle").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> tubeTurtle(c, StringArgumentType.getString(c, "type")))))
			.then(CommandManager.literal("tidegate").executes(c -> tideGate(c, 0))
				.then(CommandManager.literal("dry").executes(c -> tideGate(c, 1)))
				.then(CommandManager.literal("open").executes(c -> tideGate(c, 2)))
				.then(CommandManager.literal("turtles").executes(c -> tideTurtles(c.getSource(), c.getSource().getPlayerOrThrow().getBlockPos(), 3))))
			.then(CommandManager.literal("hoppers").executes(ChelonicultureCommand::hopperRig))
			.then(CommandManager.literal("nursery").executes(c -> nurseryHere(c, NurseryRealm.OVERWORLD))
				.then(CommandManager.literal("nether").executes(c -> nurseryHere(c, NurseryRealm.NETHER)))
				.then(CommandManager.literal("end").executes(c -> nurseryHere(c, NurseryRealm.END))))
			.then(CommandManager.literal("realmincubators").executes(ChelonicultureCommand::realmIncubators))
			.then(MinerCommands.node())
			.then(FarmerCommands.node())
			.then(CatalogCommands.node(TYPES))
			.then(CommandManager.literal("info").executes(ChelonicultureCommand::info))
			.then(CommandManager.literal("genes").executes(c -> genes(c, ""))
					.then(CommandManager.argument("genes", StringArgumentType.greedyString())
						.suggests((c, b) -> CommandSource.suggestMatching(java.util.Arrays.stream(Trait.values()).map(Trait::id), b))
						.executes(c -> genes(c, StringArgumentType.getString(c, "genes")))))
			.then(CommandManager.literal("simulate")
				.then(CommandManager.argument("a", StringArgumentType.word()).suggests(TYPES)
					.then(CommandManager.argument("b", StringArgumentType.word()).suggests(TYPES)
						.then(CommandManager.argument("n", IntegerArgumentType.integer(1, 200000))
							.executes(c -> simulate(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"), IntegerArgumentType.getInteger(c, "n")))))))
			.then(CommandManager.literal("selftest").executes(c -> {
				// these checks are about this mod alone: what synergies drop from dead turtles is theirs to check
				List<TurtleHooks.DeathDrops> synergies = List.copyOf(TurtleHooks.DEATH_DROPS);
				TurtleHooks.DEATH_DROPS.clear();
				// brigadier hides exceptions behind "an unexpected error"; log them so smoke shows the cause
				try { return selftest(c); }
				catch (Throwable e) { Cheloniculture.LOGGER.error("CHELO_SELFTEST FAIL: threw", e); throw e; }
				finally { TurtleHooks.DEATH_DROPS.addAll(synergies); }
			})));
	}

	/**
	 * Spawn a turtle the way vanilla does: {@code initialize()} sets its home to where it stands. Without that its home stays at
	 * (0,0,0) and the laying goal (which needs home within 9 blocks) never starts.
	 */
	public static TurtleEntity spawnTurtle(ServerWorld world, net.minecraft.util.math.Vec3d pos, TurtleType type, boolean baby, boolean inLove) {
		TurtleEntity t = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
		if (t == null) return null;
		t.refreshPositionAndAngles(pos.x, pos.y, pos.z, world.getRandom().nextFloat() * 360f, 0);
		t.initialize(world, world.getLocalDifficulty(t.getBlockPos()), SpawnReason.COMMAND, null);
		t.setAttached(ModAttachments.GENOME, Genetics.wild(type, world.getRandom()));
		if (baby) t.setBreedingAge(-100); // grows up (and drops its resources) after ~5 seconds
		if (inLove) t.setLoveTicks(600);
		world.spawnEntity(t);
		return t;
	}

	private static final List<String> STRUCTURES = List.of("turtle_nest", "gravel_nest", "ruined_lab", "tide_gate_ruins", "buried_tide_gate", "soul_nest", "end_nest");

	/** Teleports the player to the nearest not-yet-generated structure of that kind (generating it) (underwater ones: just above it, with night vision),
	 * in whatever dimension it is. Under an End nest it leaves a platform to stand on. */
	private static int visit(CommandContext<ServerCommandSource> c, String id) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		net.minecraft.server.network.ServerPlayerEntity player = src.getPlayerOrThrow();
		ServerWorld world = src.getServer().getWorld(NestCommands.dimension(id));
		if (world == null) { src.sendError(Text.literal("This server doesn't have the dimension " + id + " is in")); return 0; }
		var registry = world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.STRUCTURE);
		var entry = registry.getEntry(net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, id)).orElse(null);
		if (entry == null) { src.sendError(Text.literal("Unknown structure: " + id)); return 0; }
		// skip ones in chunks that already exist (like treasure maps do): those were built by older code, or already found
		var list = net.minecraft.registry.entry.RegistryEntryList.of(entry);
		BlockPos from = NestCommands.from(world, player);
		var found = world.getChunkManager().getChunkGenerator().locateStructure(world, list, from, 100, true);
		// a soul nest can find a cave in its spot and give up: on to the next one
		for (int i = 0; i < 8 && found != null && NestCommands.givenUp(world, id, found.getFirst(), entry.value()); i++)
			found = world.getChunkManager().getChunkGenerator().locateStructure(world, list, from, 100, true);
		if (found == null) { src.sendError(Text.literal("No new " + id + " within 1600 blocks")); return 0; }
		BlockPos at = found.getFirst();
		var start = world.getChunk(at).getStructureStart(entry.value()); // generates the chunk
		if (start == null || !start.hasChildren()) { src.sendError(Text.literal("Found " + id + " at " + at.toShortString() + " but it has no pieces")); return 0; }
		var box = start.getBoundingBox();
		int floor = box.getMinY() + 8; // the piece box reaches 8 below its floor
		int x = box.getCenter().getX(), z = box.getCenter().getZ();
		for (BlockPos p : BlockPos.iterate(box.getMinX() >> 4, 0, box.getMinZ() >> 4, box.getMaxX() >> 4, 0, box.getMaxZ() >> 4)) world.getChunk(p.getX(), p.getZ());
		if (world.getRegistryKey() != net.minecraft.world.World.OVERWORLD) {
			var kind = id.equals("end_nest") ? org.devines.cheloniculture.world.RuinStructure.Kind.END_NEST : org.devines.cheloniculture.world.RuinStructure.Kind.SOUL_NEST;
			NestCommands.arrive(player, world, kind, new BlockPos(box.getMinX(), floor, box.getMinZ()));
			player.giveItemStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.BRUSH));
			src.sendFeedback(() -> Text.literal("Teleported to the " + id + " at " + x + " " + floor + " " + z), false);
			return 1;
		}
		boolean wet = id.equals("ruined_lab") || id.equals("tide_gate_ruins");
		double y = wet ? floor + 8 : world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) + 1;
		// stand off to the north so it is in view, looking at it
		player.teleport(world, x + 0.5, y, box.getMinZ() - 3 + 0.5, java.util.Set.of(), 0, wet ? 50 : 30, true);
		if (wet) {
			player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION, 20 * 600, 0, false, false));
			player.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.WATER_BREATHING, 20 * 600, 0, false, false));
		}
		src.sendFeedback(() -> Text.literal("Teleported to the " + id + " at " + x + " " + floor + " " + z), false);
		return 1;
	}

	/** Gives two nest eggs (one clutch) with the given parent types, or random nest-pool parents. */
	private static int nestEggs(CommandContext<ServerCommandSource> c, String a, String b) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var r = src.getWorld().getRandom();
		var parents = org.devines.cheloniculture.world.NestEggs.roll(org.devines.cheloniculture.world.NestEggs.Pool.NEST, r);
		if (a != null) {
			if (!TurtleTypes.exists(a) || !TurtleTypes.exists(b)) { src.sendError(Text.literal("Unknown type")); return 0; }
			parents = new org.devines.cheloniculture.Clutch.Parents(Genetics.wild(TurtleTypes.byId(a), r), Genetics.wild(TurtleTypes.byId(b), r));
		}
		src.getPlayerOrThrow().giveItemStack(org.devines.cheloniculture.world.NestEggs.egg(parents, 2));
		var p = parents;
		src.sendFeedback(() -> Text.literal("Gave 2 nest eggs: " + p.mother().type() + " x " + p.father().type()), false);
		return 1;
	}

	@org.jetbrains.annotations.Nullable
	private static org.devines.cheloniculture.world.NestEggs.Pool pool(String id) {
		return java.util.Arrays.stream(org.devines.cheloniculture.world.NestEggs.Pool.values()).filter(p -> p.asString().equals(id)).findFirst().orElse(null);
	}

	/** Puts a wild clutch (4 eggs, parents kept secret) from a pool into the incubator next to you, placing one if there is none. */
	private static int wildClutch(CommandContext<ServerCommandSource> c, String poolId) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		var pool = pool(poolId);
		if (pool == null) { src.sendError(Text.literal("Unknown pool: " + poolId)); return 0; }
		BlockPos here = BlockPos.ofFloored(src.getPosition());
		IncubatorBlockEntity inc = null;
		for (BlockPos p : BlockPos.iterate(here.add(-4, -2, -4), here.add(4, 2, 4))) if (world.getBlockEntity(p) instanceof IncubatorBlockEntity be) { inc = be; break; }
		if (inc == null) {
			BlockPos at = here.east(2);
			world.setBlockState(at, ModBlocks.INCUBATOR.getDefaultState());
			inc = world.getBlockEntity(at) instanceof IncubatorBlockEntity be ? be : null;
			if (inc == null) { src.sendError(Text.literal("Could not place an incubator")); return 0; }
			inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 16));
		}
		int taken = inc.addEggs(4, org.devines.cheloniculture.world.NestEggs.roll(pool, world.getRandom()), world.getRandom());
		src.sendFeedback(() -> Text.literal(taken > 0 ? "Put a wild " + poolId + " clutch in the incubator (parents secret; /cheloniculture incubate 6000 hatches it)" : "The incubator is full"), false);
		return taken > 0 ? 1 : 0;
	}

	/** Egg items to compare: two wild nest eggs (parents ???), two bred red x yellow eggs (parents named), and sand to place them on. */
	private static int eggKit(CommandContext<ServerCommandSource> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var r = src.getWorld().getRandom();
		var player = src.getPlayerOrThrow();
		player.giveItemStack(org.devines.cheloniculture.world.NestEggs.egg(org.devines.cheloniculture.world.NestEggs.roll(org.devines.cheloniculture.world.NestEggs.Pool.NEST, r), 2));
		player.giveItemStack(org.devines.cheloniculture.world.NestEggs.bredEgg(new org.devines.cheloniculture.Clutch.Parents(Genetics.wild(TurtleTypes.RED, r), Genetics.wild(TurtleTypes.YELLOW, r)), 2));
		player.giveItemStack(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SAND, 4));
		src.sendFeedback(() -> Text.literal("Gave 2 wild nest eggs, 2 bred red x yellow eggs (separate stacks) and sand to place them on"), false);
		return 1;
	}

	/** Gives two nest eggs rolled from a pool, the way a nest or ruin would (parents shown in chat for testing). */
	private static int nestEggsFrom(CommandContext<ServerCommandSource> c, String poolId) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var pool = pool(poolId);
		if (pool == null) { src.sendError(Text.literal("Unknown pool: " + poolId)); return 0; }
		var parents = org.devines.cheloniculture.world.NestEggs.roll(pool, src.getWorld().getRandom());
		src.getPlayerOrThrow().giveItemStack(org.devines.cheloniculture.world.NestEggs.egg(parents, 2));
		src.sendFeedback(() -> Text.literal("Gave 2 " + poolId + " eggs (secret: " + parents.mother().type() + " " + parents.mother().traits()
			+ " x " + parents.father().type() + " " + parents.father().traits() + ")"), false);
		return 1;
	}

	/** Two 10-block small tube runs side by side to your south, the far one water-filled, a baby turtle sent down each. */
	private static int tubeRace(CommandContext<ServerCommandSource> c) {
		ServerCommandSource src = c.getSource();
		buildTubeRace(src.getWorld(), BlockPos.ofFloored(src.getPosition()));
		src.sendFeedback(() -> Text.literal("Tube race to your south: red baby in the air tube (near), blue baby in the water-filled tube (far). Blue should come out first, in half the time."), false);
		return 1;
	}

	/** An adult of the given type crawling through a slow 14-block large tube to your south (how big it looks in a tube). */
	private static int tubeTurtle(CommandContext<ServerCommandSource> c, String typeId) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		ServerWorld world = src.getWorld();
		BlockPos o = BlockPos.ofFloored(src.getPosition());
		clearBox(world, o.add(-1, 0, 2), o.add(16, 3, 4));
		for (int x = 0; x < 14; x++) world.setBlockState(o.add(x, 1, 3), ModAutomation.LARGE_TUBE.getDefaultState(), net.minecraft.block.Block.NOTIFY_ALL);
		world.setBlockState(o.add(-1, 1, 3), ModAutomation.TIDE_GATE.getDefaultState()); // closes the start
		for (int x = 0; x < 14; x++) {
			BlockPos p = o.add(x, 1, 3);
			world.setBlockState(p, ((TubeBlock) ModAutomation.LARGE_TUBE).connected(world, p), net.minecraft.block.Block.NOTIFY_ALL);
		}
		if (world.getBlockEntity(o.add(0, 1, 3)) instanceof TubeBlockEntity t) {
			t.put(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.byId(typeId), world.getRandom()), false)));
		}
		src.sendFeedback(() -> Text.literal("A " + typeId + " turtle is crawling through the large tube 3 blocks to your south"), false);
		return 1;
	}

	static void buildTubeRace(ServerWorld world, BlockPos o) {
		clearBox(world, o.add(-1, 0, 2), o.add(12, 3, 6));
		for (int lane = 0; lane < 2; lane++) {
			boolean filled = lane == 1;
			for (int x = 0; x < 10; x++) {
				world.setBlockState(o.add(x, 1, 3 + lane * 2), ModAutomation.SMALL_TUBE.getDefaultState().with(TubeBlock.FILLED, filled), net.minecraft.block.Block.NOTIFY_ALL);
			}
			// a tide gate closes the start (tubes join it but it takes no babies), so the only way out is the far end
			world.setBlockState(o.add(-1, 1, 3 + lane * 2), ModAutomation.TIDE_GATE.getDefaultState());
			for (int x = 0; x < 10; x++) {
				BlockPos p = o.add(x, 1, 3 + lane * 2);
				world.setBlockState(p, ((TubeBlock) ModAutomation.SMALL_TUBE).connected(world, p), net.minecraft.block.Block.NOTIFY_ALL);
			}
			if (world.getBlockEntity(o.add(0, 1, 3 + lane * 2)) instanceof TubeBlockEntity t) {
				t.put(Cargo.of(StoredTurtle.of(Genetics.wild(filled ? TurtleTypes.BLUE : TurtleTypes.RED, world.getRandom()), true)));
			}
		}
	}

	/** Hatches every turtle egg block within 8 blocks right now, the way vanilla does (so clutches apply). */
	private static int hatch(CommandContext<ServerCommandSource> c) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		BlockPos center = BlockPos.ofFloored(src.getPosition());
		int babies = 0;
		for (BlockPos p : BlockPos.iterate(center.add(-8, -4, -8), center.add(8, 4, 8))) {
			var st = world.getBlockState(p);
			if (!st.isOf(Blocks.TURTLE_EGG)) continue;
			BlockPos pos = p.toImmutable();
			int eggs = st.get(net.minecraft.block.TurtleEggBlock.EGGS);
			world.removeBlock(pos, false);
			world.syncWorldEvent(net.minecraft.world.WorldEvents.BLOCK_BROKEN, pos, net.minecraft.block.Block.getRawIdFromState(st));
			for (int j = 0; j < eggs; j++) {
				TurtleEntity t = EntityType.TURTLE.create(world, SpawnReason.BREEDING);
				if (t == null) continue;
				t.setBreedingAge(-24000);
				t.setHomePos(pos);
				t.refreshPositionAndAngles(pos.getX() + 0.3 + j * 0.2, pos.getY(), pos.getZ() + 0.3, 0, 0);
				world.spawnEntity(t);
				babies++;
			}
		}
		int n = babies;
		src.sendFeedback(() -> Text.literal(n == 0 ? "No turtle eggs within 8 blocks" : "Hatched " + n + " turtle(s); scan them with the genome scanner"), false);
		return n;
	}

	private static int spawn(CommandContext<ServerCommandSource> c, String typeId, boolean baby) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		if (spawnTurtle(src.getWorld(), src.getPosition(), TurtleTypes.byId(typeId), baby, false) == null) return 0;
		src.sendFeedback(() -> Text.literal("Spawned a " + (baby ? "baby " : "") + typeId + " turtle" + (baby ? " (grows up in 5s)" : "")), true);
		return 1;
	}

	/** Test helper: one tagged adult of every type in a fenced stone pen south of you (leads, names). */
	private static int lineup(CommandContext<ServerCommandSource> c) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		BlockPos o = BlockPos.ofFloored(src.getPosition()).south(3);
		List<TurtleType> all = TurtleTypes.all();
		int cols = 10, rows = (all.size() + cols - 1) / cols;
		clearBox(world, o.add(-1, 0, -1), o.add(cols * 3, 6, rows * 4));
		for (BlockPos p : BlockPos.iterate(o.add(-2, -1, -2), o.add(cols * 3 + 1, -1, rows * 4 + 1))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		for (BlockPos p : BlockPos.iterate(o.add(-2, 0, -2), o.add(cols * 3 + 1, 0, rows * 4 + 1))) {
			boolean edge = p.getX() == o.getX() - 2 || p.getX() == o.getX() + cols * 3 + 1 || p.getZ() == o.getZ() - 2 || p.getZ() == o.getZ() + rows * 4 + 1;
			if (edge && !p.equals(o.add(-2, 0, -2).east(2))) world.setBlockState(p, Blocks.OAK_FENCE.getDefaultState());
		}
		for (int i = 0; i < all.size(); i++) {
			TurtleEntity t = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(o.add((i % cols) * 3, 0, (i / cols) * 4)), all.get(i), false, false);
			if (t == null) continue;
			t.setAttached(ModAttachments.TAG_SIDE, "left"); // stays put, never swims off
			t.setPersistent();
		}
		src.sendFeedback(() -> Text.literal("Penned one tagged adult of each of the " + all.size() + " types south of you (the gap in the north fence lets you lead them out)."), false);
		return 1;
	}

	/** Test helper: a sand block 2 ahead of you with a clutch of 3 eggs laid by an {@code a} and a {@code b} turtle. */
	private static int clutch(CommandContext<ServerCommandSource> c, String a, String b) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(a) || !TurtleTypes.exists(b)) { src.sendError(Text.literal("Unknown type")); return 0; }
		ServerWorld world = src.getWorld();
		net.minecraft.util.math.Direction facing = src.getEntity() != null ? src.getEntity().getHorizontalFacing() : net.minecraft.util.math.Direction.SOUTH;
		BlockPos pos = BlockPos.ofFloored(src.getPosition()).offset(facing, 2);
		world.setBlockState(pos.down(), Blocks.SAND.getDefaultState());
		world.setBlockState(pos, Blocks.TURTLE_EGG.getDefaultState().with(net.minecraft.block.TurtleEggBlock.EGGS, 3));
		TurtleHooks.recordClutch(world, pos, Genetics.wild(TurtleTypes.byId(a), world.getRandom()), Genetics.wild(TurtleTypes.byId(b), world.getRandom()));
		src.sendFeedback(() -> Text.literal("A clutch of 3 " + a + " x " + b + " eggs sits 2 blocks ahead"), false);
		return 1;
	}

	/** Test helper: two adult turtles already in love, so they mate right away (stand on a sand beach near water, then watch them lay). */
	private static int pair(CommandContext<ServerCommandSource> c, String a, String b) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(a) || !TurtleTypes.exists(b)) { src.sendError(Text.literal("Unknown type")); return 0; }
		spawnTurtle(src.getWorld(), src.getPosition(), TurtleTypes.byId(a), false, true);
		spawnTurtle(src.getWorld(), src.getPosition().add(0.6, 0, 0), TurtleTypes.byId(b), false, true);
		src.sendFeedback(() -> Text.literal("Spawned a " + a + " + " + b + " pair in love. They should mate, then the mother walks to nearby sand and lays (home = here)."), true);
		return 1;
	}

	/** Test helper: pretend a turtle of {@code type} just laid {@code eggs} eggs where you stand (an incubator within reach takes them). */
	private static int lay(CommandContext<ServerCommandSource> c, String typeId, int eggs) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		Genome g = Genetics.wild(TurtleTypes.byId(typeId), src.getWorld().getRandom());
		boolean ok = IncubatorBlockEntity.tryAbsorb(src.getWorld(), BlockPos.ofFloored(src.getPosition()), g, g, eggs);
		src.sendFeedback(() -> Text.literal(ok ? "Incubator absorbed a clutch of " + eggs + " " + typeId + " egg(s)" : "No incubator with room within " + IncubatorBlockEntity.ABSORB_RADIUS + " blocks of you; a real turtle would leave an egg block"), false);
		return ok ? 1 : 0;
	}

	/** Test helper: fast-forward the nearest incubator (within 16 blocks) by N ticks. */
	private static int incubate(CommandContext<ServerCommandSource> c, int ticks) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		BlockPos here = BlockPos.ofFloored(src.getPosition());
		IncubatorBlockEntity best = null; BlockPos bestPos = null; double bd = 1e9;
		for (BlockPos p : BlockPos.iterate(here.add(-16, -8, -16), here.add(16, 8, 16))) {
			if (world.getBlockEntity(p) instanceof IncubatorBlockEntity be && p.getSquaredDistance(here) < bd) { best = be; bestPos = p.toImmutable(); bd = p.getSquaredDistance(here); }
		}
		if (best == null) { src.sendError(Text.literal("No incubator within 16 blocks")); return 0; }
		for (int i = 0; i < ticks; i++) IncubatorBlockEntity.tick(world, bestPos, world.getBlockState(bestPos), best);
		IncubatorBlockEntity inc = best;
		src.sendFeedback(() -> Text.literal("Advanced the incubator " + ticks + " ticks; " + inc.clutchCount() + " clutch(es) left"), false);
		return 1;
	}

	/** Test helper: fast-forward every incubator within 32 blocks by N ticks. */
	private static int incubateAll(CommandContext<ServerCommandSource> c, int ticks) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		BlockPos here = BlockPos.ofFloored(src.getPosition());
		List<BlockPos> found = new java.util.ArrayList<>();
		for (BlockPos p : BlockPos.iterate(here.add(-32, -8, -32), here.add(32, 8, 32)))
			if (world.getBlockEntity(p) instanceof IncubatorBlockEntity) found.add(p.toImmutable());
		for (BlockPos p : found) if (world.getBlockEntity(p) instanceof IncubatorBlockEntity be)
			for (int i = 0; i < ticks; i++) IncubatorBlockEntity.tick(world, p, world.getBlockState(p), be);
		src.sendFeedback(() -> Text.literal("Advanced " + found.size() + " incubator(s) " + ticks + " ticks"), false);
		return found.size();
	}

	/** Test helper: a carrier holding a bred turtle (spawn eggs only make wild ones, which are worth no pearls). */
	private static int carrier(CommandContext<ServerCommandSource> c, String typeId, boolean baby) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		var stack = new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER);
		TurtleCarrierItem.set(stack, StoredTurtle.of(Genetics.wild(TurtleTypes.byId(typeId), src.getWorld().getRandom()).withBred(true), baby));
		src.getPlayerOrThrow().getInventory().offerOrDrop(stack);
		return 1;
	}

	/**
	 * Test helper: a tide gate frame 5 blocks ahead of the player, standing across their view with its bottom row on the
	 * ground (turtles step up into it) and prismarine slabs in front of and behind it. Mode 0: water inside, seven pearls in, the player gets the eighth. Mode 1
	 * ("dry"): all eight pearls, no water; the player gets water buckets. Mode 2 ("open"): open, with three releasable
	 * turtles and a tagged one that should stay.
	 */
	private static int tideGate(CommandContext<ServerCommandSource> c, int mode) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		net.minecraft.util.math.Direction facing = player.getHorizontalFacing();
		net.minecraft.util.math.Direction.Axis axis = facing.rotateYClockwise().getAxis();
		BlockPos feet = player.getBlockPos();
		BlockPos origin = feet.offset(facing, 5).up();
		TidePortal.Gate g = new TidePortal.Gate(origin, axis);
		clearBox(world, g.at(-2, -1).offset(facing, -3), g.at(3, 3).offset(facing, 3)); // room in front of and behind it
		buildTideGate(world, origin, axis, mode == 0 ? 7 : 8, mode != 1);
		tideGateSteps(world, g);
		switch (mode) {
			case 0 -> {
				player.getInventory().offerOrDrop(new net.minecraft.item.ItemStack(ModItems.PEARL));
				src.sendFeedback(() -> Text.literal("Built a water-filled tide gate frame 5 blocks ahead with 7 of 8 pearls. Put the pearl you got into the empty socket (bottom row, right)."), false);
			}
			case 1 -> {
				player.getInventory().offerOrDrop(new net.minecraft.item.ItemStack(net.minecraft.item.Items.WATER_BUCKET));
				src.sendFeedback(() -> Text.literal("Built a tide gate frame 5 blocks ahead with all 8 pearls but no water. Empty the water bucket onto any frame: it fills the whole opening."), false);
			}
			default -> {
				TidePortal.tryOpen(world, origin.down());
				tideTurtles(src, feet.offset(facing, 2), 3);
				TurtleEntity keeper = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(feet.offset(facing, 2)), TurtleTypes.SOFT, false, false);
				if (keeper != null) {
					TurtleHooks.setGenome(keeper, TurtleHooks.genomeOf(keeper).withBred(true));
					TurtleHooks.applyTag(keeper, "left", new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG));
				}
				src.sendFeedback(() -> Text.literal("Opened a tide gate 5 blocks ahead. Three bred turtles should walk in for pearls; the tagged one stays."), false);
			}
		}
		return 1;
	}

	/**
	 * Test helper: four stations in a row ahead of the player, left to right, each with a hopper on top, one on the near
	 * side and one underneath emptying into a chest: an incubator (name tags on top, coal at the side), a
	 * tide gate machine by water (two full carriers on top), a nursery with two nearly grown hatchlings (seagrass on top
	 * and at the side) and a formed tank (seagrass and two potions into its top glass, seagrass into a side glass and a frame).
	 */
	private static int hopperRig(CommandContext<ServerCommandSource> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		var facing = player.getHorizontalFacing();
		var right = facing.rotateYClockwise();
		BlockPos base = player.getBlockPos().offset(facing, 4).offset(right, -7);
		clearBox(world, base.offset(facing, -2).down(2), base.offset(facing, 3).offset(right, 15).up(4));
		for (BlockPos p : BlockPos.iterate(base.offset(facing, -2).down(2), base.offset(facing, 3).offset(right, 15).down(2))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		java.util.function.BiConsumer<BlockPos, List<net.minecraft.item.ItemStack>> top = (machine, items) -> hopper(world, machine.up(), net.minecraft.util.math.Direction.DOWN, items);
		java.util.function.BiConsumer<BlockPos, List<net.minecraft.item.ItemStack>> side = (machine, items) -> hopper(world, machine.offset(facing.getOpposite()), facing, items);
		java.util.function.Consumer<BlockPos> under = machine -> {
			hopper(world, machine.down(), net.minecraft.util.math.Direction.DOWN, List.of());
			world.setBlockState(machine.down(2), Blocks.CHEST.getDefaultState().with(net.minecraft.block.ChestBlock.FACING, facing.getOpposite()));
		};

		BlockPos inc = base;
		world.setBlockState(inc, ModBlocks.INCUBATOR.getDefaultState());
		top.accept(inc, List.of(new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG, 4)));
		side.accept(inc, List.of(new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 8)));
		under.accept(inc);

		BlockPos gate = base.offset(right, 4);
		world.setBlockState(gate, ModAutomation.TIDE_GATE.getDefaultState());
		world.setBlockState(gate.offset(facing), Blocks.WATER.getDefaultState());
		List<net.minecraft.item.ItemStack> carriers = new ArrayList<>();
		for (int i = 0; i < 2; i++) {
			var carrier = new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER);
			TurtleCarrierItem.set(carrier, StoredTurtle.of(Genetics.wild(TurtleTypes.SOFT, world.getRandom()).withBred(true), false));
			carriers.add(carrier);
		}
		top.accept(gate, carriers);
		under.accept(gate);

		BlockPos nur = base.offset(right, 8);
		buildNursery(world, nur);
		if (world.getBlockEntity(nur) instanceof NurseryBlockEntity n)
			for (int i = 0; i < 2; i++) n.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.SOFT, world.getRandom()).withBred(true), true).withAge(-400)));
		hopper(world, nur.up(2), net.minecraft.util.math.Direction.DOWN, List.of(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 16)));
		side.accept(nur, List.of(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 16)));
		under.accept(nur);

		// a formed 4x4 tank (it is laid out along the world axes): hoppers on its glass and on a frame feed it, the one under it gets nothing
		BlockPos min = base.offset(right, 16).up(2);
		clearBox(world, min.add(-3, -3, -2), min.add(5, 4, 5));
		BlockPos controller = buildTank(world, min, 4, 4);
		if (world.getBlockEntity(controller) instanceof TankBlockEntity t) t.validate();
		hopper(world, min.add(1, 3, 1), net.minecraft.util.math.Direction.DOWN, List.of(ModPotions.stack(ModPotions.GENE_CATALYST), ModPotions.stack(ModPotions.GENETIC_STABILIZER),
			new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 8)));
		hopper(world, min.add(-2, 0, 2), net.minecraft.util.math.Direction.EAST, List.of(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 8)));
		hopper(world, min.add(-2, -1, 3), net.minecraft.util.math.Direction.EAST, List.of(new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 8)));
		hopper(world, min.add(2, -2, 2), net.minecraft.util.math.Direction.DOWN, List.of());
		world.setBlockState(min.add(2, -3, 2), Blocks.CHEST.getDefaultState());
		src.sendFeedback(() -> Text.literal("Hopper rig ahead, left to right: incubator, tide gate (in water), nursery, and a formed tank (hoppers on its top glass, a side glass and a bottom frame). "
			+ "Top and side hoppers should empty into them, except the second potion above the tank, which waits for the first to be used; the chests under the tide gate and nursery fill with pearls, carriers and drops, "
			+ "the ones under the incubator and tank stay empty."), false);
		return 1;
	}

	private static void hopper(ServerWorld world, BlockPos pos, net.minecraft.util.math.Direction facing, List<net.minecraft.item.ItemStack> items) {
		world.setBlockState(pos, Blocks.HOPPER.getDefaultState().with(net.minecraft.block.HopperBlock.FACING, facing));
		if (world.getBlockEntity(pos) instanceof net.minecraft.block.entity.HopperBlockEntity h) for (int i = 0; i < items.size(); i++) h.setStack(i, items.get(i).copy());
	}

	/**
	 * Test helper: a nursery 3 blocks ahead of the given realm (its floors decide it), with an Overworld, a Nether and an End
	 * hatchling, so each realm shows one growing normally and the others stunted or frozen.
	 */
	private static int nurseryHere(CommandContext<ServerCommandSource> c, NurseryRealm realm) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		BlockPos at = player.getBlockPos().offset(player.getHorizontalFacing(), 3);
		clearBox(world, at.add(-1, 0, -1), at.add(2, 3, 2));
		buildNursery(world, at, realm);
		if (world.getBlockEntity(at) instanceof NurseryBlockEntity n) {
			for (NurseryRealm home : NurseryRealm.values())
				n.receive(Cargo.of(StoredTurtle.of(Genetics.wild(realmType(home), world.getRandom()).withBred(true), true)));
			n.setStack(NurseryBlockEntity.SLOT_FOOD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 16));
		}
		src.sendFeedback(() -> Text.literal("Built " + realm.name().toLowerCase(java.util.Locale.ROOT) + " nursery 3 blocks ahead with an Overworld, a Nether and an End hatchling and 16 seagrass. "
			+ "Pool: " + (realm == NurseryRealm.OVERWORLD ? "water" : realm == NurseryRealm.NETHER ? "lava" : "none (end stone)") + "."), false);
		return 1;
	}

	/**
	 * Test helper: four incubators in a row 3 blocks ahead, each with a fueled clutch: a Nether clutch in a Nether-sample
	 * climate incubator (hatches), the same in a plain one (✕, frozen), an End clutch with a Nether sample (frozen) and an
	 * Overworld clutch with a Nether sample (stunted, quarter speed). Six blocks apart so laid eggs don't cross over.
	 */
	private static int realmIncubators(CommandContext<ServerCommandSource> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		var facing = player.getHorizontalFacing();
		var side = facing.rotateYClockwise();
		BlockPos start = player.getBlockPos().offset(facing, 3);
		Genome nether = Genetics.wild(realmType(NurseryRealm.NETHER), world.getRandom()), end = Genetics.wild(realmType(NurseryRealm.END), world.getRandom()),
			overworld = Genetics.wild(realmType(NurseryRealm.OVERWORLD), world.getRandom());
		Object[][] rows = {{true, nether}, {false, nether}, {true, end}, {true, overworld}};
		for (int i = 0; i < rows.length; i++) {
			BlockPos p = start.offset(side, i * 6);
			clearBox(world, p, p.up());
			world.setBlockState(p, ModBlocks.INCUBATOR.getDefaultState().with(org.devines.cheloniculture.climate.Climate.CLIMATE, (Boolean) rows[i][0]));
			if (world.getBlockEntity(p) instanceof IncubatorBlockEntity inc) {
				if ((Boolean) rows[i][0]) {
					var sample = new net.minecraft.item.ItemStack(ModItems.BIOME_SAMPLE);
					sample.set(ModComponents.BIOME, net.minecraft.util.Identifier.ofVanilla("nether_wastes"));
					inc.setStack(IncubatorBlockEntity.SLOT_BIOME, sample);
				}
				inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 16));
				Genome g = (Genome) rows[i][1];
				IncubatorBlockEntity.tryAbsorb(world, p, g, g, 2);
			}
		}
		src.sendFeedback(() -> Text.literal("Four incubators to your right, each with a clutch: Nether eggs + Nether sample (hatches), Nether eggs in a plain incubator (✕), "
			+ "End eggs + Nether sample (✕), Overworld eggs + Nether sample (stunted)."), false);
		return 1;
	}

	/** A type from that dimension (Overworld: soft). */
	public static TurtleType realmType(NurseryRealm realm) {
		if (realm == NurseryRealm.OVERWORLD) return TurtleTypes.SOFT;
		return TurtleTypes.all().stream().filter(t -> NurseryRealm.home(t) == realm).findFirst().orElse(TurtleTypes.SOFT);
	}

	/** Releasable turtles (bred, worth a pearl each) at {@code at}. */
	private static int tideTurtles(ServerCommandSource src, BlockPos at, int n) {
		ServerWorld world = src.getWorld();
		for (int i = 0; i < n; i++) {
			TurtleEntity t = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(at).add(i - 1, 0, 0), i == 1 ? TurtleTypes.NATURE : TurtleTypes.SOFT, false, false);
			if (t != null) TurtleHooks.setGenome(t, TurtleHooks.genomeOf(t).withBred(true));
		}
		BlockPos gate = TidePortal.nearest(world, at);
		src.sendFeedback(() -> Text.literal(n + " releasable turtles spawned" + (gate == null ? "; no open tide gate within " + TidePortal.RANGE + " blocks" : "; nearest open gate at " + gate.toShortString())), false);
		return 1;
	}

	/**
	 * Eight frame blocks around a 2x2 opening at {@code origin} (lower corner), the last {@code pearls} of them pearled (so
	 * an empty socket is the first: bottom row), and the opening filled with water or left empty.
	 */
	public static TidePortal.Gate buildTideGate(ServerWorld world, BlockPos origin, net.minecraft.util.math.Direction.Axis axis, int pearls, boolean water) {
		TidePortal.Gate g = new TidePortal.Gate(origin, axis);
		for (BlockPos p : g.corners()) world.setBlockState(p, TidePortal.CORNER, net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
		List<BlockPos> frames = g.frames();
		net.minecraft.util.math.Direction.Axis normal = axis == net.minecraft.util.math.Direction.Axis.X ? net.minecraft.util.math.Direction.Axis.Z : net.minecraft.util.math.Direction.Axis.X;
		for (int i = 0; i < frames.size(); i++)
			world.setBlockState(frames.get(i), ModAutomation.TIDE_FRAME.getDefaultState().with(TideFrameBlock.PEARLED, i >= frames.size() - pearls).with(TideFrameBlock.AXIS, normal),
				net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
		// no neighbor updates: water placed here would otherwise open a fully pearled ring right away
		for (BlockPos p : g.inside()) world.setBlockState(p, (water ? Blocks.WATER : Blocks.AIR).getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
		return g;
	}

	/** Prismarine brick slabs in front of and behind the gate's bottom row, a half step up for turtles and players. */
	public static void tideGateSteps(ServerWorld world, TidePortal.Gate g) {
		net.minecraft.util.math.Direction front = g.axis() == net.minecraft.util.math.Direction.Axis.X ? net.minecraft.util.math.Direction.SOUTH : net.minecraft.util.math.Direction.EAST;
		for (int along = 0; along <= 1; along++) for (net.minecraft.util.math.Direction d : List.of(front, front.getOpposite())) {
			BlockPos p = g.at(along, -1).offset(d);
			if (world.getBlockState(p).isReplaceable()) world.setBlockState(p, Blocks.PRISMARINE_BRICK_SLAB.getDefaultState());
		}
	}

	/** Tanks recreate a dimension from their bed, and Nether and End turtles only live in their own. */
	private static void tankRealms(ServerWorld world, BlockPos o, java.util.function.BiConsumer<Boolean, String> check) {
		Random r = world.getRandom();
		StoredTurtle overworld = StoredTurtle.of(Genetics.wild(realmType(NurseryRealm.OVERWORLD), r), false);
		StoredTurtle nether = StoredTurtle.of(Genetics.wild(realmType(NurseryRealm.NETHER), r), false);
		StoredTurtle end = StoredTurtle.of(Genetics.wild(realmType(NurseryRealm.END), r), false);
		for (NurseryRealm realm : NurseryRealm.values()) {
			BlockPos c = buildTank(world, o, 4, 4, realm);
			TankShape shape = TankShape.find(world, c).shape();
			check.accept(shape != null && shape.realm() == realm, realm + " tank forms from its bed");
			if (world.getBlockEntity(c) instanceof TankBlockEntity t) {
				t.validate();
				boolean ow = t.priority(Cargo.of(overworld)) > 0, ne = t.priority(Cargo.of(nether)) > 0, en = t.priority(Cargo.of(end)) > 0;
				check.accept(ow && ne == (realm == NurseryRealm.NETHER) && en == (realm == NurseryRealm.END),
					realm + " tank takes Overworld turtles and only its own dimension's others (ow " + ow + ", nether " + ne + ", end " + en + ")");
				var keeper = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
				var carrier = new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER);
				TurtleCarrierItem.set(carrier, realm == NurseryRealm.OVERWORLD ? nether : overworld);
				t.useItem(keeper, carrier);
				check.accept((TurtleCarrierItem.turtle(carrier) != null) == (realm == NurseryRealm.OVERWORLD), realm + " tank: a carrier only empties into it if the turtle fits");
				t.turtles().clear();
				t.clear();
			} else check.accept(false, realm + " tank controller");
			clearBox(world, o.add(-1, -1, -1), o.add(4, 2, 4));
		}
		// mixing two dimensions' beds is no bed at all
		BlockPos c = buildTank(world, o, 4, 4);
		world.setBlockState(o, Blocks.SOUL_SAND.getDefaultState());
		check.accept(TankShape.find(world, c).shape() == null, "a bed of sand, water and soul sand is invalid");
		world.setBlockState(o.add(3, 0, 3), Blocks.WATER.getDefaultState().with(net.minecraft.block.FluidBlock.LEVEL, 3));
		world.setBlockState(o, Blocks.SAND.getDefaultState());
		check.accept(TankShape.find(world, c).shape() == null, "flowing water is not a bed");
		clearBox(world, o.add(-1, -1, -1), o.add(4, 2, 4));
	}

	/** Build a valid tank with the given inside size: floor at {@code min.down()}, controller in the middle of nowhere on the west wall. */
	public static BlockPos buildTank(ServerWorld world, BlockPos min, int width, int depth) { return buildTank(world, min, width, depth, NurseryRealm.OVERWORLD); }

	/** The same, with the bed of {@code realm}: sand + water, soul sand + lava, or end stone. */
	public static BlockPos buildTank(ServerWorld world, BlockPos min, int width, int depth, NurseryRealm realm) {
		var dry = realm == NurseryRealm.NETHER ? Blocks.SOUL_SAND : realm == NurseryRealm.END ? Blocks.END_STONE : Blocks.SAND;
		var wet = realm == NurseryRealm.NETHER ? Blocks.LAVA : realm == NurseryRealm.END ? Blocks.END_STONE : Blocks.WATER;
		for (int x = -1; x <= width; x++) for (int z = -1; z <= depth; z++) for (int y = -1; y <= 2; y++) {
			boolean shell = x == -1 || x == width || z == -1 || z == depth || y == -1 || y == 2;
			int edges = (x == -1 || x == width ? 1 : 0) + (z == -1 || z == depth ? 1 : 0) + (y == -1 || y == 2 ? 1 : 0);
			var state = edges >= 2 ? ModAutomation.TANK_FRAME.getDefaultState()
				: shell ? ModAutomation.TANK_GLASS.getDefaultState()
				: y == 1 ? Blocks.AIR.getDefaultState()
				: (z * width + x < width * depth / 2 ? dry : wet).getDefaultState();
			world.setBlockState(min.add(x, y, z), state);
		}
		BlockPos controller = min.add(-1, 1, 0);
		world.setBlockState(controller, ModAutomation.TANK.getDefaultState());
		return controller;
	}

	private static int tank(CommandContext<ServerCommandSource> c, int width, int depth, NurseryRealm realm) {
		ServerCommandSource src = c.getSource();
		BlockPos min = BlockPos.ofFloored(src.getPosition()).add(3, 1, 0);
		buildTank(src.getWorld(), min, width, depth, realm);
		src.sendFeedback(() -> Text.literal("Built a " + realm.name().toLowerCase(java.util.Locale.ROOT) + " " + width + "x" + depth + " tank (holds " + TankShape.capacity(width, depth) + ") to your east; controller on its west wall"), false);
		return 1;
	}

	private static final String SHOWCASE = "chelo_showcase";

	/** Test helper: one adult (looks, size, abilities) and one baby (drops, 5s later) of a type, replacing the last pair shown. */
	private static int showcase(CommandContext<ServerCommandSource> c, String typeId) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		ServerWorld world = src.getWorld();
		TurtleType type = TurtleTypes.byId(typeId);
		var near = new net.minecraft.util.math.Box(src.getPosition(), src.getPosition()).expand(32);
		for (TurtleEntity old : world.getEntitiesByClass(TurtleEntity.class, near, t -> t.getCommandTags().contains(SHOWCASE))) old.discard();
		var ahead = net.minecraft.util.math.Vec3d.fromPolar(0, src.getRotation().y);
		var side = new net.minecraft.util.math.Vec3d(-ahead.z, 0, ahead.x);
		var front = src.getPosition().add(ahead.multiply(1.5 + type.size()));
		for (boolean baby : new boolean[] {false, true}) {
			TurtleEntity t = spawnTurtle(world, baby ? front.add(side.multiply(1 + type.size())) : front, type, baby, false);
			if (t == null) return 0;
			TurtleHooks.setGenome(t, TurtleHooks.ensureGenome(t)); // size and gene attributes
			t.addCommandTag(SHOWCASE);
		}
		var drops = TurtleHooks.dropItems(type);
		Text drop = drops.isEmpty() ? Text.literal("nothing extra") : drops.size() > 1 ? Text.literal("one of " + drops.size() + " resources") : drops.get(0).getName();
		src.sendFeedback(() -> Text.translatable(type.langKey()).append(": the baby grows in 5s and drops a scute plus ").append(drop), false);
		return 1;
	}

	/** Test helper: the showcase pair, with the adult already yours and carrying its gear. */
	private static int showcaseReady(CommandContext<ServerCommandSource> c, String typeId) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		if (showcase(c, typeId) == 0) return 0;
		var near = new net.minecraft.util.math.Box(src.getPosition(), src.getPosition()).expand(32);
		for (TurtleEntity t : src.getWorld().getEntitiesByClass(TurtleEntity.class, near, t -> t.getCommandTags().contains(SHOWCASE) && !t.isBaby())) {
			if (Miner.isMiner(t)) {
				var state = Miner.state(t);
				state.items.set(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_PICKAXE));
				state.items.set(MinerState.CHEST_SLOT, new net.minecraft.item.ItemStack(net.minecraft.item.Items.CHEST));
				state.items.set(MinerState.FUEL_SLOT, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DRIED_KELP_BLOCK, 4));
				t.setPersistent();
				continue;
			}
			Loyalty.tame(t, player.getUuid());
			if (Pack.canEquip(t)) Pack.equip(t);
			if (Saddles.canSaddle(t)) Saddles.set(t, true);
		}
		return 1;
	}

	/** Test helper: a stocked tank -> incubator -> nursery -> tank / tide gate chain, just south-east of the player. */
	private static int demo(CommandContext<ServerCommandSource> c) {
		ServerCommandSource src = c.getSource();
		buildDemo(src.getWorld(), BlockPos.ofFloored(src.getPosition()).add(9, 1, 5));
		src.sendFeedback(() -> Text.literal("Built a stocked chain to your south-east (it cleared that area). /cheloniculture machines 6000 fast-forwards 5 minutes."), false);
		return 1;
	}

	/** {@code o} is the tank's inside corner; the whole setup spans o + (-6..4, -2..3, -3..4). */
	public static void buildDemo(ServerWorld world, BlockPos o) {
		Random r = world.getRandom();
		clearBox(world, o.add(-7, -1, -4), o.add(5, 3, 5));
		for (BlockPos p : BlockPos.iterate(o.add(-7, -2, -4), o.add(5, -2, 5))) world.setBlockState(p, Blocks.SMOOTH_STONE.getDefaultState());

		BlockPos controller = buildTank(world, o, 4, 4);
		BlockPos incPos = o.add(-3, 0, 2), nurseryPos = o.add(-6, 0, 2), gatePos = o.add(2, 0, -2);
		world.setBlockState(o.add(-2, 0, 2), ModAutomation.SMALL_TUBE.getDefaultState());
		world.setBlockState(incPos, ModBlocks.INCUBATOR.getDefaultState());
		world.setBlockState(o.add(-4, 0, 2), ModAutomation.SMALL_TUBE.getDefaultState());
		buildNursery(world, nurseryPos);
		for (int z = -2; z <= 1; z++) world.setBlockState(o.add(-5, 0, z), ModAutomation.LARGE_TUBE.getDefaultState());
		for (int x = -4; x <= 1; x++) world.setBlockState(o.add(x, 0, -2), ModAutomation.LARGE_TUBE.getDefaultState());
		// a one-block pool behind the gate, walled so the water stays put
		BlockPos pool = gatePos.north();
		for (BlockPos wall : List.of(pool.down(), pool.north(), pool.east(), pool.west())) world.setBlockState(wall, ModAutomation.TANK_GLASS.getDefaultState());
		world.setBlockState(gatePos, ModAutomation.TIDE_GATE.getDefaultState());
		world.setBlockState(pool, Blocks.WATER.getDefaultState());

		if (world.getBlockEntity(controller) instanceof TankBlockEntity tank) {
			tank.validate();
			for (TurtleType t : List.of(TurtleTypes.LARGE, TurtleTypes.SMALL, TurtleTypes.RAINBOW, TurtleTypes.DIAMOND))
				tank.receive(Cargo.of(StoredTurtle.of(Genetics.wild(t, r).withBred(true), false)));
			tank.match(0, 1);
			tank.match(2, 3);
			tank.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 64));
		}
		if (world.getBlockEntity(incPos) instanceof IncubatorBlockEntity inc) {
			inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 16));
			Genome wooden = Genetics.wild(TurtleTypes.WOODEN, r);
			IncubatorBlockEntity.tryAbsorb(world, incPos, wooden, wooden, 2);
		}
		if (world.getBlockEntity(nurseryPos) instanceof NurseryBlockEntity nursery) {
			nursery.setStack(NurseryBlockEntity.SLOT_FOOD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 16));
			for (TurtleType t : List.of(TurtleTypes.RAINBOW, TurtleTypes.COAL, TurtleTypes.LARGE, TurtleTypes.WORLD))
				nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(t, r).withBred(true), true)));
		}
	}

	/** Test helper: fast-forward every tube, machine and incubator nearby. */
	private static int machines(CommandContext<ServerCommandSource> c, int ticks) {
		ServerCommandSource src = c.getSource();
		BlockPos here = BlockPos.ofFloored(src.getPosition());
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(here.add(-24, -6, -24), here.add(24, 6, 24))) {
			var be = src.getWorld().getBlockEntity(p);
			if (be instanceof TubeBlockEntity || be instanceof MachineBlockEntity || be instanceof IncubatorBlockEntity) found.add(p.toImmutable());
		}
		for (int i = 0; i < ticks; i++) tickMachines(src.getWorld(), found);
		src.sendFeedback(() -> Text.literal("Advanced " + found.size() + " machine/tube blocks by " + ticks + " ticks"), false);
		return found.size();
	}

	public static void tickMachines(ServerWorld world, List<BlockPos> positions) {
		for (BlockPos p : positions) {
			var be = world.getBlockEntity(p);
			if (be instanceof TubeBlockEntity t) TubeBlockEntity.tick(world, p, world.getBlockState(p), t);
			else if (be instanceof IncubatorBlockEntity i) IncubatorBlockEntity.tick(world, p, world.getBlockState(p), i);
			else if (be instanceof MachineBlockEntity m) m.serverTick(world);
		}
	}

	@org.jetbrains.annotations.Nullable
	private static TurtleEntity nearest(ServerCommandSource src) {
		TurtleEntity best = null;
		double bd = 64;
		for (TurtleEntity t : src.getWorld().getEntitiesByClass(TurtleEntity.class, new net.minecraft.util.math.Box(src.getPosition(), src.getPosition()).expand(8), e -> true)) {
			double dist = t.squaredDistanceTo(src.getPosition());
			if (dist < bd) { bd = dist; best = t; }
		}
		if (best == null) src.sendError(Text.literal("No turtle within 8 blocks"));
		return best;
	}

	private static int info(CommandContext<ServerCommandSource> c) {
		ServerCommandSource src = c.getSource();
		TurtleEntity best = nearest(src);
		if (best == null) return 0;
		Genome g = TurtleHooks.ensureGenome(best);
		String line = describe(g) + (TurtleHooks.isTagged(best) ? " [tagged]" : " [untagged]");
		src.sendFeedback(() -> Text.literal(line), false);
		return 1;
	}

	/** Test helper: replace the nearest turtle's slot genes (space separated; none clears them). */
	private static int genes(CommandContext<ServerCommandSource> c, String list) {
		ServerCommandSource src = c.getSource();
		List<Trait> slots = new ArrayList<>();
		for (String id : list.trim().split("\\s+")) {
			if (id.isEmpty()) continue;
			Trait t = Trait.byId(id);
			if (t == null) { src.sendError(Text.literal("Unknown gene: " + id)); return 0; }
			slots.add(t);
		}
		TurtleEntity best = nearest(src);
		if (best == null) return 0;
		TurtleHooks.setGenome(best, TurtleHooks.ensureGenome(best).withTraits(slots));
		src.sendFeedback(() -> Text.literal(describe(TurtleHooks.genomeOf(best))), false);
		return 1;
	}

	static String describe(Genome g) {
		StringBuilder sb = new StringBuilder(g.type()).append(g.bred() ? " (bred)" : " (wild)").append(" | ");
		for (Gene gene : Gene.values()) sb.append(gene.id()).append('=').append(String.format("%.1f", g.level(gene))).append('/').append(String.format("%.0f", g.turtleType().cap(gene))).append(' ');
		sb.append("| genes=").append(g.traits());
		return sb.toString();
	}

	private static int simulate(CommandContext<ServerCommandSource> c, String a, String b, int n) {
		if (!TurtleTypes.exists(a) || !TurtleTypes.exists(b)) { c.getSource().sendError(Text.literal("Unknown type")); return 0; }
		Random r = Random.create();
		Map<String, Integer> tally = new LinkedHashMap<>();
		for (int i = 0; i < n; i++) {
			Genome child = Genetics.breed(Genetics.wild(TurtleTypes.byId(a), r), Genetics.wild(TurtleTypes.byId(b), r), r);
			tally.merge(child.type(), 1, Integer::sum);
		}
		StringBuilder sb = new StringBuilder(a + " x " + b + " (" + n + "): ");
		tally.forEach((k, v) -> sb.append(k).append(' ').append(String.format("%.1f%%", 100.0 * v / n)).append("  "));
		c.getSource().sendFeedback(() -> Text.literal(sb.toString()), false);
		return 1;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Self test: prints "CHELO_SELFTEST PASS" / "CHELO_SELFTEST FAIL" (tools/smoke.py waits for it).
	// ------------------------------------------------------------------------------------------------------------

	private static void structuresTest(ServerWorld world, BlockPos base, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		var structures = world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.STRUCTURE);
		var sets = world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.STRUCTURE_SET);
		for (String id : List.of("turtle_nest", "gravel_nest", "ruined_lab", "tide_gate_ruins", "buried_tide_gate")) {
			check.accept(structures.get(net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, id)) instanceof org.devines.cheloniculture.world.RuinStructure, "structure " + id + " registered");
		}
		for (String id : List.of("turtle_nests", "gravel_nests", "ruined_labs", "tide_gate_ruins", "buried_tide_gates")) {
			check.accept(sets.containsId(net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, id)), "structure set " + id + " registered");
		}

		// build each kind a few times (rotations and seeds vary) and count what it left
		var gen = world.getChunkManager().getChunkGenerator();
		for (var kind : org.devines.cheloniculture.world.RuinStructure.Kind.values()) {
			if (kind == org.devines.cheloniculture.world.RuinStructure.Kind.SOUL_NEST || kind == org.devines.cheloniculture.world.RuinStructure.Kind.END_NEST) continue; // NestChecks
			for (int i = 0; i < 4; i++) {
				var piece = new org.devines.cheloniculture.world.RuinPiece(kind, base, net.minecraft.util.BlockRotation.values()[i], r.nextLong());
				var box = piece.getBoundingBox();
				clearBox(world, new BlockPos(box.getMinX() - 1, box.getMinY() - 8, box.getMinZ() - 1), new BlockPos(box.getMaxX() + 1, box.getMaxY(), box.getMaxZ() + 1));
				// ground to build on: sand (a beach; a stony shore for the gravel nest), with a floor of stone below so nothing falls
				var groundBlock = kind == org.devines.cheloniculture.world.RuinStructure.Kind.GRAVEL_NEST ? Blocks.STONE : Blocks.SAND;
				for (BlockPos p : BlockPos.iterate(box.getMinX() - 1, base.getY() - 1, box.getMinZ() - 1, box.getMaxX() + 1, base.getY() - 1, box.getMaxZ() + 1)) world.setBlockState(p, Blocks.STONE.getDefaultState());
				for (BlockPos p : BlockPos.iterate(box.getMinX() - 1, base.getY(), box.getMinZ() - 1, box.getMaxX() + 1, base.getY(), box.getMaxZ() + 1)) world.setBlockState(p, groundBlock.getDefaultState());
				piece.generate(world, world.getStructureAccessor(), gen, r, new net.minecraft.util.math.BlockBox(box.getMinX() - 1, world.getBottomY(), box.getMinZ() - 1, box.getMaxX() + 1, world.getTopYInclusive(), box.getMaxZ() + 1), new net.minecraft.util.math.ChunkPos(base), base);
				int brush = 0, chests = 0, frames = 0, gates = 0, tubes = 0, nursery = 0, layers = 0, frameBlocks = 0, oldGates = 0, gravel = 0, gravelLayers = 0, eggDigs = 0;
				boolean lootOk = true;
				for (BlockPos p : BlockPos.iterate(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ())) {
					var st = world.getBlockState(p);
					if (st.isOf(Blocks.SUSPICIOUS_SAND) || st.isOf(Blocks.SUSPICIOUS_GRAVEL)) {
						brush++;
						lootOk &= world.getBlockEntity(p) instanceof net.minecraft.block.entity.BrushableBlockEntity be && be.createNbt(world.getRegistryManager()).contains("LootTable");
						lootOk &= !world.getBlockState(p.down()).isAir();
					}
					if (st.isOf(Blocks.CHEST)) { chests++; lootOk &= world.getBlockEntity(p) instanceof net.minecraft.block.entity.ChestBlockEntity ch && ch.getLootTable() != null; }
					if (st.isOf(ModAutomation.TANK_FRAME)) frames++;
					if (st.isOf(ModBlocks.SAND_LAYER)) layers++;
					if (st.isOf(Blocks.GRAVEL)) gravel++;
					if (st.isOf(ModBlocks.GRAVEL_LAYER)) gravelLayers++;
					if (st.isOf(Blocks.SUSPICIOUS_GRAVEL) && world.getBlockEntity(p) instanceof net.minecraft.block.entity.BrushableBlockEntity be
						&& be.createNbt(world.getRegistryManager()).getString("LootTable").equals(org.devines.cheloniculture.world.RuinPiece.GRAVEL_NEST_LOOT.getValue().toString())) eggDigs++;
					if (st.isOf(Blocks.STONE_BRICKS) || st.isOf(Blocks.MOSSY_STONE_BRICKS) || st.isOf(Blocks.CRACKED_STONE_BRICKS)) gates++;
					if (st.isOf(ModAutomation.TIDE_FRAME)) {
						frameBlocks++;
						lootOk &= TidePortal.find(world, p, false, false) == null; // a ring is never whole, so it never opens
					}
					if (st.isOf(ModAutomation.TIDE_GATE)) oldGates++;
					if (st.getBlock() instanceof TubeBlock) tubes++;
					if (st.getBlock() instanceof NurseryBlock) { nursery++; lootOk &= !st.get(NurseryBlock.FORMED); }
				}
				String what = kind + " #" + i;
				check.accept(lootOk, what + ": every chest and suspicious block has a loot table and support; ruins stay unformed");
				switch (kind) {
					case NEST -> check.accept(brush >= 1 && brush <= 2 && chests == 0 && layers >= 8, what + ": one or two buried clutches (" + brush + ") under a mound sloping off in sand layers (" + layers + ")");
					case GRAVEL_NEST -> check.accept(eggDigs >= 1 && eggDigs <= 2 && brush > eggDigs && chests == 0 && gravel >= 5 && gravelLayers >= 8,
						what + ": one or two clutches (" + eggDigs + ") and other finds (" + (brush - eggDigs) + ") in suspicious gravel under a gravel heap (" + gravel + ") sloping off in gravel layers (" + gravelLayers + ")");
					case LAB -> check.accept(brush >= 1 && chests == 1 && frames >= 4 && tubes >= 1 && nursery >= 2, what + ": lab has finds " + brush + ", chest " + chests + ", tank frames " + frames + ", tubes " + tubes + ", nursery " + nursery);
					case TIDE_GATE, BURIED_TIDE_GATE -> check.accept(brush >= 1 && chests == 1 && gates >= 40 && frameBlocks >= 2 && frameBlocks <= 7 && oldGates == 0,
						what + ": tide gate ruin has finds " + brush + ", chest " + chests + ", stonework " + gates + ", a broken portal ring of " + frameBlocks + " frames");
				}
				if (kind == org.devines.cheloniculture.world.RuinStructure.Kind.BURIED_TIDE_GATE) {
					check.accept(world.getBlockState(piece.getBoundingBox().getCenter().withY(base.getY())).isOf(Blocks.SAND), what + ": buried under sand");
					int raisedSand = 0;
					for (BlockPos p : BlockPos.iterate(box.getMinX(), base.getY() + 1, box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ())) if (world.getBlockState(p).isOf(Blocks.SAND)) raisedSand++;
					check.accept(raisedSand == 0, what + ": sand fill stops at the beach surface, " + raisedSand + " sand above it");
				}
				if (kind == org.devines.cheloniculture.world.RuinStructure.Kind.TIDE_GATE) {
					// restoring the ring (missing frames, all pearls, water in the opening) makes a working gate, in every rotation
					for (int[] f : org.devines.cheloniculture.world.RuinPiece.gateRing(0)) {
						BlockPos fp = piece.worldPos(f[0], f[1], 2);
						BlockState fs = world.getBlockState(fp);
						world.setBlockState(fp, (fs.isOf(ModAutomation.TIDE_FRAME) ? fs : ModAutomation.TIDE_FRAME.getDefaultState()).with(org.devines.cheloniculture.automation.TideFrameBlock.PEARLED, true)
							.with(org.devines.cheloniculture.automation.TideFrameBlock.WATERLOGGED, true), net.minecraft.block.Block.NOTIFY_LISTENERS);
					}
					// the ring stands on the floor (y 0): its bottom row at y 1, the opening at y 2..3
					check.accept(java.util.Arrays.stream(org.devines.cheloniculture.world.RuinPiece.gateRing(0)).mapToInt(f -> f[1]).min().orElse(0) == 1,
						what + ": the ring's bottom row stands on the floor");
					for (int x = 3; x <= 4; x++) for (int y = 2; y <= 3; y++) world.setBlockState(piece.worldPos(x, y, 2), Blocks.WATER.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS);
					BlockPos anyFrame = piece.worldPos(2, 2, 2);
					check.accept(TidePortal.tryOpen(world, anyFrame) && world.getBlockState(piece.worldPos(3, 2, 2)).isOf(ModAutomation.TIDE_PORTAL),
						what + ": the restored ring opens as a tide gate");
				}
				for (BlockPos p : BlockPos.iterate(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ())) {
					if (world.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
				}
				clearBox(world, new BlockPos(box.getMinX() - 1, box.getMinY() - 8, box.getMinZ() - 1), new BlockPos(box.getMaxX() + 1, box.getMaxY(), box.getMaxZ() + 1));
			}
		}
		// tubes hold water: placed in water they are waterlogged, and stay so when they reconnect
		BlockPos wet = base.up(3);
		world.setBlockState(wet, Blocks.WATER.getDefaultState());
		world.setBlockState(wet, ModAutomation.SMALL_TUBE.getDefaultState().with(TubeBlock.WATERLOGGED, true));
		var tube = (TubeBlock) ModAutomation.SMALL_TUBE;
		check.accept(world.getFluidState(wet).isStill() && tube.connected(world, wet).get(TubeBlock.WATERLOGGED), "waterlogged tube holds water and keeps it when reconnecting");
		check.accept(!ModAutomation.SMALL_TUBE.getDefaultState().get(TubeBlock.WATERLOGGED), "tubes are dry by default");
		// filled (water inside) is separate from waterlogged (water outside), and halves the time per block
		var filled = ModAutomation.SMALL_TUBE.getDefaultState().with(TubeBlock.FILLED, true);
		check.accept(!ModAutomation.SMALL_TUBE.getDefaultState().get(TubeBlock.FILLED) && !filled.get(TubeBlock.WATERLOGGED), "filled and waterlogged are separate");
		check.accept(TubeBlock.ticksPerBlock(filled) * 2 == TubeBlock.ticksPerBlock(ModAutomation.SMALL_TUBE.getDefaultState()), "turtles cross filled tubes twice as fast");
		world.setBlockState(wet, filled);
		check.accept(tube.connected(world, wet).get(TubeBlock.FILLED), "a filled tube stays filled when it reconnects");
		// the tube race: the baby in the water-filled run comes out first
		{
			BlockPos o = base.add(30, 0, 0);
			buildTubeRace(world, o);
			check.accept(world.getBlockEntity(o.add(0, 1, 3)) instanceof TubeBlockEntity tb0 && tb0.cargo() != null, "tube race starts with a turtle in the first tube: " + world.getBlockState(o.add(0, 1, 3)) + " at " + o);
			List<BlockPos> race = new ArrayList<>();
			for (int lane = 0; lane < 2; lane++) for (int x = 0; x < 10; x++) race.add(o.add(x, 1, 3 + lane * 2));
			int airAt = -1, waterAt = -1;
			for (int t = 0; t < 400 && (airAt < 0 || waterAt < 0); t++) {
				for (BlockPos p : race) if (world.getBlockEntity(p) instanceof TubeBlockEntity tb) TubeBlockEntity.tick(world, p, world.getBlockState(p), tb);
				boolean airDone = true, waterDone = true;
				for (BlockPos p : race) if (world.getBlockEntity(p) instanceof TubeBlockEntity tb && tb.cargo() != null) { if (p.getZ() == o.getZ() + 3) airDone = false; else waterDone = false; }
				if (airDone && airAt < 0) airAt = t;
				if (waterDone && waterAt < 0) waterAt = t;
			}
			check.accept(waterAt > 0 && airAt > 0 && waterAt * 2 <= airAt + 2, "tube race: water-filled run is twice as fast (" + waterAt + " vs " + airAt + " ticks)");
			clearBox(world, o.add(-1, 0, 2), o.add(12, 3, 6));
			for (var e : world.getEntitiesByClass(TurtleEntity.class, new net.minecraft.util.math.Box(o).expand(20), e -> true)) e.discard();
		}

		// nursery parts hold water too
		world.setBlockState(wet, ModAutomation.NURSERY_FRAME.getDefaultState().with(NurseryBlock.WATERLOGGED, true));
		check.accept(world.getFluidState(wet).isStill() && !ModAutomation.NURSERY_FRAME.getDefaultState().get(NurseryBlock.WATERLOGGED), "nursery parts can be waterlogged");
		// tide gate frames hold water too, and a waterlogged ring still opens
		world.setBlockState(wet, ModAutomation.TIDE_FRAME.getDefaultState().with(org.devines.cheloniculture.automation.TideFrameBlock.WATERLOGGED, true));
		check.accept(world.getFluidState(wet).isStill() && !ModAutomation.TIDE_FRAME.getDefaultState().get(org.devines.cheloniculture.automation.TideFrameBlock.WATERLOGGED), "tide gate frames can be waterlogged");
		world.setBlockState(wet, Blocks.AIR.getDefaultState());
		// sand layers: 1-8 like snow, never melt, drop one per layer
		world.setBlockState(wet.down(), Blocks.SAND.getDefaultState());
		world.setBlockState(wet, ModBlocks.SAND_LAYER.getDefaultState().with(net.minecraft.block.SnowBlock.LAYERS, 5));
		var layerDrops = net.minecraft.block.Block.getDroppedStacks(world.getBlockState(wet), world, wet, null);
		check.accept(layerDrops.size() == 1 && layerDrops.getFirst().isOf(ModBlocks.SAND_LAYER_ITEM) && layerDrops.getFirst().getCount() == 5, "five sand layers drop five: " + layerDrops);
		check.accept(!world.getBlockState(wet).hasRandomTicks(), "sand layers never melt");
		world.setBlockState(wet, ModBlocks.GRAVEL_LAYER.getDefaultState().with(net.minecraft.block.SnowBlock.LAYERS, 3));
		var gravelDrops = net.minecraft.block.Block.getDroppedStacks(world.getBlockState(wet), world, wet, null);
		check.accept(gravelDrops.size() == 1 && gravelDrops.getFirst().isOf(ModBlocks.GRAVEL_LAYER_ITEM) && gravelDrops.getFirst().getCount() == 3 && !world.getBlockState(wet).hasRandomTicks(),
			"three gravel layers drop three and never melt: " + gravelDrops);
		world.setBlockState(wet.down(), Blocks.AIR.getDefaultState());
		world.setBlockState(wet, Blocks.AIR.getDefaultState());

		// a nest on grass instead of sand is skipped
		var grassNest = new org.devines.cheloniculture.world.RuinPiece(org.devines.cheloniculture.world.RuinStructure.Kind.NEST, base, net.minecraft.util.BlockRotation.NONE, 1);
		var gb = grassNest.getBoundingBox();
		for (BlockPos p : BlockPos.iterate(gb.getMinX(), base.getY(), gb.getMinZ(), gb.getMaxX(), base.getY(), gb.getMaxZ())) world.setBlockState(p, Blocks.GRASS_BLOCK.getDefaultState());
		grassNest.generate(world, world.getStructureAccessor(), gen, r, new net.minecraft.util.math.BlockBox(gb.getMinX(), world.getBottomY(), gb.getMinZ(), gb.getMaxX(), world.getTopYInclusive(), gb.getMaxZ()), new net.minecraft.util.math.ChunkPos(base), base);
		boolean anySus = false;
		for (BlockPos p : BlockPos.iterate(gb.getMinX(), gb.getMinY(), gb.getMinZ(), gb.getMaxX(), gb.getMaxY(), gb.getMaxZ())) anySus |= world.getBlockState(p).isOf(Blocks.SUSPICIOUS_SAND);
		check.accept(!anySus, "no nest off the sand");
		// a gravel nest at a cliff edge (part of its footprint over air) is skipped too
		for (BlockPos p : BlockPos.iterate(gb.getMinX(), base.getY() - 1, gb.getMinZ(), gb.getMaxX(), base.getY(), gb.getMaxZ())) world.setBlockState(p, Blocks.STONE.getDefaultState());
		for (BlockPos p : BlockPos.iterate(gb.getMinX(), base.getY() - 1, gb.getMinZ(), gb.getMinX(), base.getY(), gb.getMaxZ())) world.setBlockState(p, Blocks.AIR.getDefaultState());
		var edgeNest = new org.devines.cheloniculture.world.RuinPiece(org.devines.cheloniculture.world.RuinStructure.Kind.GRAVEL_NEST, base, net.minecraft.util.BlockRotation.NONE, 1);
		edgeNest.generate(world, world.getStructureAccessor(), gen, r, new net.minecraft.util.math.BlockBox(gb.getMinX(), world.getBottomY(), gb.getMinZ(), gb.getMaxX(), world.getTopYInclusive(), gb.getMaxZ()), new net.minecraft.util.math.ChunkPos(base), base);
		boolean anyGravel = false;
		for (BlockPos p : BlockPos.iterate(gb.getMinX(), gb.getMinY(), gb.getMinZ(), gb.getMaxX(), gb.getMaxY(), gb.getMaxZ())) anyGravel |= world.getBlockState(p).isOf(Blocks.SUSPICIOUS_GRAVEL) || world.getBlockState(p).isOf(ModBlocks.GRAVEL_LAYER);
		check.accept(!anyGravel, "no gravel nest hanging off a cliff edge");
		clearBox(world, new BlockPos(gb.getMinX(), gb.getMinY(), gb.getMinZ()), new BlockPos(gb.getMaxX(), gb.getMaxY(), gb.getMaxZ()));

		// loot: the nest's suspicious sand gives 1-2 eggs with parents from the nest pool; lab finds and chests roll
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		for (var key : List.of(org.devines.cheloniculture.world.RuinPiece.NEST_LOOT, org.devines.cheloniculture.world.RuinPiece.GRAVEL_NEST_LOOT, org.devines.cheloniculture.world.RuinPiece.GRAVEL_FINDS_LOOT,
				org.devines.cheloniculture.world.RuinPiece.LAB_DIG_LOOT, org.devines.cheloniculture.world.RuinPiece.GATE_DIG_LOOT,
				org.devines.cheloniculture.world.RuinPiece.LAB_CHEST_LOOT, org.devines.cheloniculture.world.RuinPiece.GATE_CHEST_LOOT)) {
			var table = world.getServer().getReloadableRegistries().getLootTable(key);
			check.accept(table != net.minecraft.loot.LootTable.EMPTY, "loot table " + key.getValue() + " exists");
			boolean dig = key.getValue().getPath().startsWith("archaeology");
			for (int i = 0; i < 40; i++) {
				var ctx = new net.minecraft.loot.context.LootWorldContext.Builder(world).add(net.minecraft.loot.context.LootContextParameters.ORIGIN, base.toCenterPos());
				if (dig) ctx.add(net.minecraft.loot.context.LootContextParameters.THIS_ENTITY, player).add(net.minecraft.loot.context.LootContextParameters.TOOL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.BRUSH));
				var items = table.generateLoot(ctx.build(dig ? net.minecraft.loot.context.LootContextTypes.ARCHAEOLOGY : net.minecraft.loot.context.LootContextTypes.CHEST), r.nextLong());
				check.accept(!items.isEmpty() && (!dig || items.size() == 1), key.getValue() + " rolls " + (dig ? "one find" : "something"));
				for (var stack : items) {
					if (!stack.isOf(net.minecraft.item.Items.TURTLE_EGG)) continue;
					var parents = org.devines.cheloniculture.world.NestEggs.parentsOf(stack);
					check.accept(parents != null, key.getValue() + ": loot eggs have parents");
				}
				if (key == org.devines.cheloniculture.world.RuinPiece.NEST_LOOT) {
					var stack = items.getFirst();
					var parents = org.devines.cheloniculture.world.NestEggs.parentsOf(stack);
					check.accept(stack.getCount() >= 1 && stack.getCount() <= 2 && parents != null
						&& org.devines.cheloniculture.world.NestEggs.Pool.NEST.types().contains(parents.mother().turtleType())
						&& org.devines.cheloniculture.world.NestEggs.Pool.NEST.types().contains(parents.father().turtleType())
						&& !parents.mother().bred(), "nest loot: 1-2 eggs from the nest pool, got " + stack);
				}
				if (key == org.devines.cheloniculture.world.RuinPiece.GRAVEL_NEST_LOOT) {
					var parents = org.devines.cheloniculture.world.NestEggs.parentsOf(items.getFirst());
					check.accept(parents != null && org.devines.cheloniculture.world.NestEggs.Pool.GRAVEL.types().contains(parents.mother().turtleType())
						&& org.devines.cheloniculture.world.NestEggs.Pool.GRAVEL.types().contains(parents.father().turtleType()), "gravel nest loot: eggs from the gravel pool");
				}
			}
		}

		// a nest egg placed on sand hatches from its parents; one put in an incubator is a real clutch, not plain eggs
		var parents = new org.devines.cheloniculture.Clutch.Parents(Genetics.wild(TurtleTypes.RED, r), Genetics.wild(TurtleTypes.YELLOW, r));
		var egg = org.devines.cheloniculture.world.NestEggs.egg(parents, 2);
		var eggCopy = org.devines.cheloniculture.world.NestEggs.egg(parents, 1);
		check.accept(net.minecraft.item.ItemStack.areItemsAndComponentsEqual(egg, eggCopy), "eggs of one nest stack together");
		var otherNest = org.devines.cheloniculture.world.NestEggs.egg(new org.devines.cheloniculture.Clutch.Parents(Genetics.wild(TurtleTypes.RED, r), Genetics.wild(TurtleTypes.YELLOW, r)), 1);
		var bredSame = org.devines.cheloniculture.world.NestEggs.bredEgg(parents, 1);
		check.accept(!net.minecraft.item.ItemStack.areItemsAndComponentsEqual(egg, otherNest) && !net.minecraft.item.ItemStack.areItemsAndComponentsEqual(egg, bredSame)
			&& !net.minecraft.item.ItemStack.areItemsAndComponentsEqual(bredSame, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TURTLE_EGG)),
			"eggs of different parents (or wild vs bred, or plain) never stack");
		check.accept(org.devines.cheloniculture.world.NestEggs.isWild(egg) && !org.devines.cheloniculture.world.NestEggs.isWild(bredSame), "nest eggs are wild, bred eggs are not");
		var json = net.minecraft.item.ItemStack.CODEC.encodeStart(world.getRegistryManager().getOps(JsonOps.INSTANCE), egg).getOrThrow();
		var back = net.minecraft.item.ItemStack.CODEC.parse(world.getRegistryManager().getOps(JsonOps.INSTANCE), json).getOrThrow();
		check.accept(parents.equals(org.devines.cheloniculture.world.NestEggs.parentsOf(back)), "nest egg parents survive saving");
		BlockPos eggPos = base.up(2);
		world.setBlockState(eggPos.down(), Blocks.SAND.getDefaultState());
		world.setBlockState(eggPos, Blocks.TURTLE_EGG.getDefaultState());
		TurtleHooks.onEggPlaced(world, eggPos, egg);
		var clutch = TurtleHooks.findClutch(world, eggPos);
		check.accept(clutch != null && clutch.mother().equals(parents.mother()) && clutch.father().equals(parents.father()), "placed nest egg records its clutch");
		check.accept(clutch != null && clutch.mystery(), "placed nest egg's parents are a mystery");
		check.accept(org.devines.cheloniculture.item.GenomeScannerItem.eggText(clutch).getString().contains("???"), "scanning nest eggs shows Parents: ???, got " + org.devines.cheloniculture.item.GenomeScannerItem.eggText(clutch).getString());
		TurtleHooks.recordClutch(world, eggPos.east(), parents.mother(), parents.father());
		var bredClutch = TurtleHooks.findClutch(world, eggPos.east());
		// silk touch keeps the clutch on the egg item: wild stays wild, bred stays named, plain stays plain
		{
			var silk = new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_PICKAXE);
			silk.addEnchantment(world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.SILK_TOUCH), 1);
			world.setBlockState(eggPos.east().down(), Blocks.SAND.getDefaultState());
			world.setBlockState(eggPos.east(), Blocks.TURTLE_EGG.getDefaultState());
			var wildDrop = net.minecraft.block.Block.getDroppedStacks(world.getBlockState(eggPos), world, eggPos, null, null, silk);
			var bredDrop = net.minecraft.block.Block.getDroppedStacks(world.getBlockState(eggPos.east()), world, eggPos.east(), null, null, silk);
			check.accept(wildDrop.size() == 1 && parents.equals(org.devines.cheloniculture.world.NestEggs.parentsOf(wildDrop.getFirst())) && org.devines.cheloniculture.world.NestEggs.isWild(wildDrop.getFirst()),
				"silk-touched wild egg block drops a wild egg with its parents: " + wildDrop);
			check.accept(bredDrop.size() == 1 && parents.equals(org.devines.cheloniculture.world.NestEggs.parentsOf(bredDrop.getFirst())) && !org.devines.cheloniculture.world.NestEggs.isWild(bredDrop.getFirst()),
				"silk-touched bred egg block drops a bred egg naming its parents: " + bredDrop);
			BlockPos plainPos = eggPos.east(2);
			world.setBlockState(plainPos.down(), Blocks.SAND.getDefaultState());
			world.setBlockState(plainPos, Blocks.TURTLE_EGG.getDefaultState());
			TurtleHooks.onEggPlaced(world, plainPos, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TURTLE_EGG)); // placed plain: no clutch, even if one was recorded here before
			var plainDrop = net.minecraft.block.Block.getDroppedStacks(world.getBlockState(plainPos), world, plainPos, null, null, silk);
			check.accept(plainDrop.size() == 1 && org.devines.cheloniculture.world.NestEggs.parentsOf(plainDrop.getFirst()) == null, "silk-touched plain egg block drops a plain egg");
			TurtleHooks.onEggPlaced(world, plainPos, bredDrop.getFirst());
			check.accept(TurtleHooks.findClutch(world, plainPos) != null && !TurtleHooks.findClutch(world, plainPos).mystery(), "a re-placed bred egg keeps named parents");
			for (BlockPos q : List.of(eggPos.east(), eggPos.east().down(), plainPos, plainPos.down())) world.setBlockState(q, Blocks.AIR.getDefaultState());
		}
		String bredText = org.devines.cheloniculture.item.GenomeScannerItem.eggText(bredClutch).getString();
		check.accept(bredClutch != null && !bredClutch.mystery() && bredText.contains("Red Turtle × Yellow Turtle") && !bredText.contains("Turtle Turtle"),
			"scanning bred eggs names both parents once: " + bredText);
		var vanillaPair = new org.devines.cheloniculture.Clutch(0, Genetics.wild(TurtleTypes.GREEN, r), Genetics.wild(TurtleTypes.GREEN, r), 0, false, Genetics.Inheritance.NORMAL);
		check.accept(!org.devines.cheloniculture.item.GenomeScannerItem.eggText(vanillaPair).getString().contains("Turtle Turtle"), "no doubled \"Turtle Turtle\" in egg text");
		TurtleHooks.onEggPlaced(world, eggPos.up(), new net.minecraft.item.ItemStack(net.minecraft.item.Items.TURTLE_EGG));
		check.accept(TurtleHooks.findClutch(world, eggPos.up()) == null, "plain egg records no clutch");
		world.setBlockState(eggPos, ModBlocks.INCUBATOR.getDefaultState());
		if (world.getBlockEntity(eggPos) instanceof IncubatorBlockEntity inc) {
			check.accept(inc.addEggs(egg.getCount(), parents, r) == 2, "incubator takes the nest eggs");
			var k = inc.clutches().getFirst();
			check.accept(!k.plain() && k.mother().type().equals("red") && k.father().type().equals("yellow"), "incubator keeps nest egg parents");
			check.accept(k.mystery() && !inc.clutches().isEmpty(), "incubator shows nest egg parents as ???");
			inc.addEggs(2, parents, false, r);
			check.accept(inc.clutches().size() == 2 && !inc.clutches().get(1).mystery(), "incubator names the parents of bred egg items");
			inc.clear();
		} else check.accept(false, "incubator placed for nest egg test");
		world.setBlockState(eggPos, Blocks.AIR.getDefaultState());
		world.setBlockState(eggPos.down(), Blocks.AIR.getDefaultState());

		nestPoolsTest(r, check);
		NestChecks.run(world, base, check);
	}

	/** Wild egg parents: random slot genes and values, overworld types only, never past the generation cap. */
	private static void nestPoolsTest(Random r, java.util.function.BiConsumer<Boolean, String> check) {
		for (var pool : org.devines.cheloniculture.world.NestEggs.Pool.values()) {
			if (pool.home != NurseryRealm.OVERWORLD) continue; // NestChecks
			StringBuilder odds = new StringBuilder();
			pool.odds().forEach((t, p) -> odds.append(t.id()).append(' ').append(String.format("%.1f%% ", p * 100)));
			Cheloniculture.LOGGER.info("CHELO nest pool {} mother odds: {}", pool.asString(), odds);
			int n = 2000, withGenes = 0, crosses = 0, deep = 0;
			java.util.Set<TurtleType> seen = new java.util.HashSet<>();
			java.util.Set<List<String>> slotSets = new java.util.HashSet<>();
			double sum = 0, sumSq = 0;
			boolean eligible = true;
			String bad = "";
			for (int i = 0; i < n; i++) {
				var parents = org.devines.cheloniculture.world.NestEggs.roll(pool, r);
				for (var g : List.of(parents.mother(), parents.father())) {
					TurtleType t = g.turtleType();
					seen.add(t);
					int gen = TurtleTypes.generation(t);
					if (!org.devines.cheloniculture.world.NestEggs.wildEligible(t, NurseryRealm.OVERWORLD) || t.has(org.devines.cheloniculture.genetics.Marker.NETHER)
						|| t.has(org.devines.cheloniculture.genetics.Marker.END) || gen > org.devines.cheloniculture.world.NestEggs.MAX_GENERATION) { eligible = false; bad = t.id(); }
					if (gen >= 2) deep++;
					if (!g.traits().isEmpty()) withGenes++;
					slotSets.add(g.traits());
					float speed = g.base(Gene.SPEED);
					sum += speed; sumSq += speed * speed;
					if (g.bred()) { eligible = false; bad = "bred flag"; }
				}
				TurtleType m = parents.mother().turtleType(), f = parents.father().turtleType();
				if (TurtleTypes.CROSSES.stream().anyMatch(c -> (c.a() == m && c.b() == f) || (c.a() == f && c.b() == m))) crosses++;
			}
			double sd = Math.sqrt(sumSq / (2 * n) - Math.pow(sum / (2 * n), 2));
			String p = pool.asString();
			check.accept(eligible, p + " pool: only overworld types, generation <= " + org.devines.cheloniculture.world.NestEggs.MAX_GENERATION + (bad.isEmpty() ? "" : ", got " + bad));
			check.accept(withGenes > 2 * n * 0.7 && slotSets.size() > 50, p + " pool: wild parents carry random slot genes (" + withGenes + "/" + 2 * n + ", " + slotSets.size() + " different sets)");
			check.accept(sd > 1.4, p + " pool: gene values are scattered (speed sd " + String.format("%.2f", sd) + ")");
			check.accept(seen.size() >= 6 && deep > 2 * n * 0.15, p + " pool: some interesting types (" + seen.size() + " types, " + deep + " parents of generation 2+)");
			check.accept(crosses > n * 0.4, p + " pool: many clutches are a real cross (" + crosses + "/" + n + ")");
		}
		int stoneLine = 0;
		var line = java.util.Set.of(TurtleTypes.HARD, TurtleTypes.INDUSTRIAL, TurtleTypes.DIRT, TurtleTypes.GRAVEL, TurtleTypes.STONE, TurtleTypes.ORE);
		for (int i = 0; i < 1000; i++) if (line.contains(org.devines.cheloniculture.world.NestEggs.roll(org.devines.cheloniculture.world.NestEggs.Pool.GRAVEL, r).mother().turtleType())) stoneLine++;
		check.accept(stoneLine > 300, "gravel pool: mostly the stone line (" + stoneLine + "/1000 mothers)");
		check.accept(!org.devines.cheloniculture.world.NestEggs.Pool.GRAVEL.types().contains(TurtleTypes.NETHERRACK)
			&& !org.devines.cheloniculture.world.NestEggs.Pool.LAB.types().contains(TurtleTypes.CHAOS), "no nether, end or top-tier types in any pool of the Overworld");
	}

	/** An item says only what it holds: fresh, none of them has a text under its name. How a thing works belongs in docs/ or REI. */
	private static void noDescriptions(ServerWorld world, java.util.function.BiConsumer<Boolean, String> check) {
		for (net.minecraft.item.Item item : net.minecraft.registry.Registries.ITEM) {
			if (!net.minecraft.registry.Registries.ITEM.getId(item).getNamespace().equals(Cheloniculture.MOD_ID)) continue;
			List<Text> lines = new ArrayList<>();
			item.appendTooltip(new net.minecraft.item.ItemStack(item), net.minecraft.item.Item.TooltipContext.create(world), lines, net.minecraft.item.tooltip.TooltipType.BASIC);
			var lore = item.getComponents().get(net.minecraft.component.DataComponentTypes.LORE);
			if (lore != null) lines.addAll(lore.lines());
			check.accept(lines.isEmpty(), item + " needs no description, got " + lines);
		}
	}

	private static int selftest(CommandContext<ServerCommandSource> c) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		java.util.function.BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		Random r = Random.create(12345);
		ServerWorld world = c.getSource().getServer().getOverworld();

		// 1. wild genomes respect caps; codec roundtrips
		for (TurtleType t : TurtleTypes.all()) {
			Genome g = Genetics.wild(t, r);
			for (Gene gene : Gene.values()) check.accept(g.base(gene) >= t.floor(gene) && g.base(gene) <= t.cap(gene), "wild " + t.id() + " " + gene + " out of caps");
			var json = Genome.CODEC.encodeStart(JsonOps.INSTANCE, g).getOrThrow();
			check.accept(Genome.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(g), "codec roundtrip " + t.id());
			check.accept(g.traitList().isEmpty(), "wild " + t.id() + " has empty gene slots");
		}

		// 2. offspring invariants over many random pairings
		List<TurtleType> all = TurtleTypes.all();
		for (int i = 0; i < 3000; i++) {
			Genome a = Genetics.wild(all.get(r.nextInt(all.size())), r), b = Genetics.wild(all.get(r.nextInt(all.size())), r);
			Genome k = Genetics.breed(a, b, r, 3.0);
			check.accept(TurtleTypes.exists(k.type()), "child type exists");
			check.accept(k.bred(), "child flagged bred");
			check.accept(k.traitList().size() <= Trait.MAX_SLOTS && k.traitList().stream().distinct().count() == k.traitList().size(), "slots <=5 unique");
			for (Gene gene : Gene.values()) check.accept(k.base(gene) >= k.turtleType().floor(gene) && k.base(gene) <= k.turtleType().cap(gene), "child " + gene + " within limits");
		}

		// 3. tree behaves: green x green only yields green and the three colors, each in its own slice; red x yellow -> soft
		Map<String, Integer> gg = new LinkedHashMap<>();
		for (int i = 0; i < 20000; i++) gg.merge(Genetics.breed(Genetics.wild(TurtleTypes.GREEN, r), Genetics.wild(TurtleTypes.GREEN, r), r).type(), 1, Integer::sum);
		check.accept(gg.keySet().stream().allMatch(t -> List.of("green", "red", "yellow", "blue").contains(t)), "green x green only yields green + colors: " + gg);
		for (String color : List.of("red", "yellow", "blue")) check.accept(Math.abs(gg.getOrDefault(color, 0) / 20000.0 - 0.083) < 0.01, "green x green -> " + color + " should be 8.3%: " + gg);
		int soft = 0;
		for (int i = 0; i < 2000; i++) if (Genetics.breed(Genetics.wild(TurtleTypes.RED, r), Genetics.wild(TurtleTypes.YELLOW, r), r).type().equals("soft")) soft++;
		check.accept(soft > 900 && soft < 1100, "red x yellow -> soft should be 50% (" + soft + "/2000)");
		check.accept(new Genome("sandy", List.of(), Map.of(), false).type().equals("green"), "removed types load as green");

		// 3b. the odds shown in the recipe browser agree with what breed() actually rolls, and every type is reachable
		for (TurtleType a : all) for (TurtleType b : all) {
			double sum = Genetics.typeOdds(a, b, 1.0).values().stream().mapToDouble(Double::doubleValue).sum();
			check.accept(Math.abs(sum - 1) < 1e-9, "odds " + a.id() + " x " + b.id() + " sum to " + sum);
		}
		for (TurtleTypes.Route route : TurtleTypes.routes()) {
			TurtleType b = route.b() == null ? route.a() : route.b();
			double expected = Genetics.typeOdds(route.a(), b, 1.0).get(route.result());
			int hits = 0, n = 4000;
			Genome ga = Genetics.wild(route.a(), r), gb = Genetics.wild(b, r);
			for (int i = 0; i < n; i++) if (Genetics.breed(ga, gb, r).type().equals(route.result().id())) hits++;
			check.accept(Math.abs(hits / (double) n - expected) < 0.025, "odds for " + route.result().id() + " expected " + expected + " rolled " + hits / (double) n);
		}
		for (TurtleType t : all) check.accept(t == TurtleTypes.GREEN || TurtleTypes.generation(t) > 0, t.id() + " is reachable in the breeding tree");

		// 3c. tree v2: the diagram's counts, shared pairs never exceed one roll, markers match what is implemented
		check.accept(all.size() == 88 && TurtleTypes.CROSSES.size() == 93, "tree v2 plus farmer, the additions diagram and slime has 88 types and 93 crosses, got " + all.size() + " / " + TurtleTypes.CROSSES.size());
		for (TurtleType a : all) for (TurtleType b : all) {
			double total = TurtleTypes.CROSSES.stream().filter(x -> (x.a() == a && x.b() == b) || (x.a() == b && x.b() == a)).mapToDouble(TurtleTypes.Cross::chance).sum();
			check.accept(total <= 1 + 1e-9, a.id() + " x " + b.id() + " crosses total " + total);
		}
		expect(check, TurtleTypes.BLUE, TurtleTypes.YELLOW, Map.of(TurtleTypes.BRITTLE, 0.5, TurtleTypes.DARK_GREEN, 0.1));
		expect(check, TurtleTypes.BLUE, TurtleTypes.ORANGE, Map.of(TurtleTypes.BLACK, 0.85, TurtleTypes.WHITE, 0.1, TurtleTypes.RAINBOW, 0.05));
		expect(check, TurtleTypes.NEUTRAL, TurtleTypes.MAGIC, Map.of(TurtleTypes.LARGE, 0.1, TurtleTypes.SMALL, 0.1));
		expect(check, TurtleTypes.CHAOS, TurtleTypes.ORDER, Map.of(TurtleTypes.WORLD, 1.0));
		typesTreeTest(world, check);
		for (TurtleType t : all) {
			check.accept(t.has(Marker.PRODUCTION) == t.productive(), t.id() + ": P marker and drop must agree");
			check.accept(t.has(Marker.SIZE) == (t.size() != 1f), t.id() + ": S marker and size must agree");
			check.accept(TurtleHooks.dropItems(t).size() == t.drops().size(), t.id() + ": unknown drop item in " + t.drops());
			for (String asset : List.of("textures/entity/turtle/" + t.id() + ".png", "items/" + t.id() + "_turtle_spawn_egg.json")) {
				check.accept(t == TurtleTypes.GREEN && asset.endsWith(".png") || Cheloniculture.class.getResource("/assets/cheloniculture/" + asset) != null, "missing " + asset);
			}
			TurtleEntity sized = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
			TurtleHooks.setGenome(sized, Genetics.wild(t, r));
			var picked = sized.getPickBlockStack();
			check.accept(picked != null && picked.isOf(ModItems.SPAWN_EGGS.get(t)), t.id() + ": pick block gives " + picked);
			check.accept(Math.abs(sized.getScale() - TurtleHooks.scaleOf(t)) < 1e-4, t.id() + " scale should be " + t.size() + ", is " + sized.getScale());
		}

		// 4. egg -> hatchling path in a real world
		BlockPos surface = world.getTopPosition(Heightmap.Type.WORLD_SURFACE, world.getSpawnPos());
		Genome mom = Genetics.wild(TurtleTypes.DIRT, r), dad = Genetics.wild(TurtleTypes.DIRT, r);
		TurtleHooks.recordClutch(world, surface, mom, dad);
		check.accept(TurtleHooks.findClutch(world, surface) != null, "clutch recorded");
		TurtleEntity baby = EntityType.TURTLE.create(world, SpawnReason.BREEDING);
		baby.setBreedingAge(-24000);
		baby.setHomePos(surface);
		baby.refreshPositionAndAngles(surface.getX() + 0.5, surface.getY(), surface.getZ() + 0.5, 0, 0);
		world.spawnEntity(baby);
		Genome bg = TurtleHooks.genomeOf(baby);
		check.accept(bg != null && bg.bred() && bg.type().equals("dirt"), "hatchling inherits from clutch (got " + (bg == null ? "null" : bg.type()) + ")");
		baby.discard();

		TurtleEntity wild = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
		wild.setHomePos(surface.up(50));
		wild.refreshPositionAndAngles(surface.getX() + 0.5, surface.getY(), surface.getZ() + 0.5, 0, 0);
		world.spawnEntity(wild);
		Genome wg = TurtleHooks.genomeOf(wild);
		check.accept(wg != null && !wg.bred(), "wild turtle gets a non-bred genome");
		wild.discard();

		// 5. productive types drop their resource on growing up; yield gene scales the count; others drop nothing extra
		for (TurtleType t : TurtleTypes.all()) {
			for (float yield : new float[] {0f, 10f}) {
				Map<Gene, Float> vals = new EnumMap<>(Gene.class);
				vals.put(Gene.YIELD, yield);
				TurtleEntity pt = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
				pt.setHomePos(surface.up(50));
				pt.refreshPositionAndAngles(surface.getX() + 0.5, surface.getY() + 2, surface.getZ() + 0.5, 0, 0);
				pt.setAttached(ModAttachments.GENOME, Genome.of(t, List.of(), vals, true));
				world.spawnEntity(pt);
				var box = pt.getBoundingBox().expand(3);
				for (var old : world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, box, e -> true)) old.discard();
				TurtleHooks.onGrowUp(pt);
				var drops = world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, box, e -> true);
				int total = drops.stream().mapToInt(e -> e.getStack().getCount()).sum();
				if (t.drops().isEmpty()) {
					check.accept(drops.isEmpty(), t.id() + " should drop nothing extra, dropped " + total);
				} else {
					boolean rightItem = drops.stream().allMatch(e -> t.drops().contains(net.minecraft.registry.Registries.ITEM.getId(e.getStack().getItem())));
					int expected = Math.max(1, Math.round(Math.max(t.floor(Gene.YIELD), Math.min(yield, t.cap(Gene.YIELD))) / 3f));
					// the climate where it grew up scales that (fraction rolled), see climate/Habitat
					double scaled = expected * org.devines.cheloniculture.climate.Conditions.at(world, pt.getBlockPos()).factor(t);
					check.accept(rightItem && total >= Math.floor(scaled) && total <= Math.ceil(scaled), t.id() + " yield " + yield + " expected " + scaled + " x " + t.drops() + " got " + total);
				}
				drops.forEach(net.minecraft.entity.Entity::discard);
				pt.discard();
			}
		}

		// 6. regression: turning an adult back into a baby (onGrowUp fires on aging DOWN too) must not drop resources
		TurtleEntity young = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
		young.setHomePos(surface.up(50));
		young.refreshPositionAndAngles(surface.getX() + 0.5, surface.getY() + 2, surface.getZ() + 0.5, 0, 0);
		young.setAttached(ModAttachments.GENOME, Genome.of(TurtleTypes.DIRT, List.of(), Map.of(Gene.YIELD, 10f), true));
		world.spawnEntity(young);
		var ybox = young.getBoundingBox().expand(3);
		young.setBreedingAge(-100);
		check.accept(world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, ybox, e -> true).isEmpty(), "de-aging an adult must not drop resources");
		young.discard();

		// 7. tagging side: a turtle facing south (yaw 0) has its left to the east (+X); yaw 90 faces west, left is south (+Z)
		check.accept(TurtleHooks.sideFor(0, 1, 0).equals("left"), "yaw 0: viewer to the east is on the turtle's left");
		check.accept(TurtleHooks.sideFor(0, -1, 0).equals("right"), "yaw 0: viewer to the west is on the turtle's right");
		check.accept(TurtleHooks.sideFor(90, 0, 1).equals("left"), "yaw 90: viewer to the south is on the turtle's left");
		check.accept(TurtleHooks.sideFor(180, 1, 0).equals("right"), "yaw 180: viewer to the east is on the turtle's right");

		// 8. recipes all parsed and registered
		for (String rid : List.of("tagging_pliers", "genome_scanner", "incubator", "small_tube", "large_tube", "turtle_carrier", "tank_controller", "nursery_floor", "nursery_frame", "nursery_controller", "tank_frame", "tank_glass", "tide_gate", "tide_gate_frame",
			"obsidian_from_smelting_raw_obsidian", "obsidian_from_blasting_raw_obsidian")) {
			var key = net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.RECIPE, net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, rid));
			check.accept(c.getSource().getServer().getRecipeManager().get(key).isPresent(), "recipe " + rid + " loaded");
		}

		// 8b. brewing: awkward + fermented spider eye -> catalyst; awkward + amethyst shard -> stabilizer
		var brewing = world.getBrewingRecipeRegistry();
		var awkward = ModPotions.stack(net.minecraft.potion.Potions.AWKWARD);
		check.accept(ModPotions.is(brewing.craft(new net.minecraft.item.ItemStack(net.minecraft.item.Items.FERMENTED_SPIDER_EYE), awkward), ModPotions.GENE_CATALYST), "brewing: awkward + fermented spider eye = gene catalyst");
		check.accept(ModPotions.is(brewing.craft(new net.minecraft.item.ItemStack(net.minecraft.item.Items.AMETHYST_SHARD), awkward), ModPotions.GENETIC_STABILIZER), "brewing: awkward + amethyst shard = genetic stabilizer");

		// 9. incubator: absorbs laid eggs, hatches them (faster when heated), tags + rolls genomes, consumes fuel
		BlockPos ip = surface.up(3);
		world.setBlockState(ip, ModBlocks.INCUBATOR.getDefaultState());
		var inc = world.getBlockEntity(ip) instanceof IncubatorBlockEntity be ? be : null;
		check.accept(inc != null, "incubator block entity exists");
		if (inc != null) {
			inc.setStack(IncubatorBlockEntity.SLOT_TAGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG, 2));
			inc.setStack(IncubatorBlockEntity.SLOT_OLD_MODIFIER, ModPotions.stack(ModPotions.GENE_CATALYST)); // from an older world
			inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 1));
			check.accept(!inc.isValid(IncubatorBlockEntity.SLOT_TAGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIRT)), "tag slot rejects dirt");
			check.accept(inc.isValid(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.CHARCOAL)), "fuel slot accepts charcoal");
			check.accept(java.util.stream.IntStream.range(0, IncubatorBlockEntity.SIZE).noneMatch(i -> inc.isValid(i, ModPotions.stack(ModPotions.GENETIC_STABILIZER))), "no incubator slot takes a modifier potion");
			check.accept(!IncubatorBlockEntity.accepts(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.STICK)), "fuel slot rejects sticks");
			check.accept(world.getBlockState(ip).get(IncubatorBlock.EGGS) == 0, "no egg clusters shown while empty");
			Genome rm = Genetics.wild(TurtleTypes.DIRT, r), rd = Genetics.wild(TurtleTypes.DIRT, r);
			check.accept(IncubatorBlockEntity.tryAbsorb(world, ip.add(3, -1, 2), rm, rd, 3), "eggs laid within reach are absorbed");
			check.accept(world.getBlockState(ip).get(IncubatorBlock.EGGS) == 1, "one egg cluster shown after one clutch");
			check.accept(!IncubatorBlockEntity.tryAbsorb(world, ip.add(30, 0, 0), rm, rd, 1), "eggs laid out of reach are not absorbed");
			check.accept(inc.clutchCount() == 1 && inc.eggCount() == 3, "one clutch of 3 eggs inside");
			IncubatorBlockEntity.tryAbsorb(world, ip, rm, rd, 1); IncubatorBlockEntity.tryAbsorb(world, ip, rm, rd, 1);
			check.accept(world.getBlockState(ip).get(IncubatorBlock.EGGS) == 3, "three egg clusters shown with three clutches");
			check.accept(!IncubatorBlockEntity.tryAbsorb(world, ip, rm, rd, 1), "incubator refuses a 4th clutch");
			var pd = inc.propertyDelegate();
			check.accept(pd.size() == IncubatorBlockEntity.DATA_COUNT && pd.get(2) == 3 && pd.get(4) >= 0 && pd.get(5) >= 0, "GUI data exposes the first clutch (eggs, parent types)");
			check.accept(pd.get(2 + 4 * 3 - 4 + 0) == 1, "GUI data exposes the third clutch");
			check.accept(inc.statusText().getString().length() > 0, "status text renders");
			var box = new net.minecraft.util.math.Box(ip.up()).expand(4);
			for (var old : world.getEntitiesByClass(TurtleEntity.class, box, e -> true)) old.discard();
			int ticks = 0, need = new org.devines.cheloniculture.block.IncubatorClutch(rm, rd, 3, 0).hatchTicks();
			check.accept(pd.get(IncubatorBlockEntity.DATA_HATCH_TICKS) == need, "GUI data exposes the first clutch's hatch time");
			// the climate here (parents' ideal / disliked) scales hatching too: the slowest clutch decides
			double slowest = inc.clutches().stream().mapToDouble(k -> k.hatchTicks() / (2 * IncubatorBlockEntity.hatchFactor(k, inc.conditions()))).max().orElse(need / 2.0);
			// a climate they dislike (a desert at spawn) can outlast the one coal, and then goes on at half the speed
			int burn = IncubatorBlockEntity.fuelTicks(new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL));
			if (slowest > burn) slowest = burn + 2 * (slowest - burn);
			while (inc.clutchCount() > 0 && ticks < Math.max(need, slowest * 1.1) + 10) { IncubatorBlockEntity.tick(world, ip, world.getBlockState(ip), inc); ticks++; }
			check.accept(inc.clutchCount() == 0, "all clutches hatched");
			check.accept(world.getBlockState(ip).get(IncubatorBlock.EGGS) == 0, "egg clusters disappear after hatching");
			check.accept(Math.abs(ticks - slowest) <= slowest * 0.1 + 2, "fuel doubles hatch speed (took " + ticks + " ticks, expected about " + Math.round(slowest) + ")");
			var babies = world.getEntitiesByClass(TurtleEntity.class, box, e -> true);
			check.accept(babies.size() == 5, "5 hatchlings (3+1+1 eggs), got " + babies.size());
			check.accept(babies.stream().allMatch(b -> { Genome bg2 = TurtleHooks.genomeOf(b); return bg2 != null && bg2.bred() && b.isBaby(); }), "hatchlings are bred babies with genomes");
			check.accept(babies.stream().filter(TurtleHooks::isTagged).count() == 5, "every hatchling tagged while a name tag is loaded");
			check.accept(babies.stream().filter(b -> TurtleHooks.isTagged(b)).allMatch(b -> List.of("left", "right").contains(TurtleHooks.tagSide(b))), "tagged hatchlings have a flipper side");
			check.accept(inc.getStack(IncubatorBlockEntity.SLOT_TAGS).getCount() == 2, "name tags are not used up");
			check.accept(inc.getStack(IncubatorBlockEntity.SLOT_FUEL).isEmpty(), "fuel consumed");
			check.accept(ModPotions.isModifier(inc.getStack(IncubatorBlockEntity.SLOT_OLD_MODIFIER)), "an old potion in the incubator is kept, not used");
			babies.forEach(net.minecraft.entity.Entity::discard);
			inc.clear();
		}
		world.removeBlock(ip, false);
		for (var drop : world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, new net.minecraft.util.math.Box(ip).expand(4), e -> true)) drop.discard();

		// 10. regression: turtles from /cheloniculture spawn|pair must have a home near them, or vanilla's laying goal can never start
		TurtleEntity cmdTurtle = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(surface.up(2)), TurtleTypes.RED, false, true);
		check.accept(cmdTurtle != null && TurtleHooks.homePos(cmdTurtle).isWithinDistance(cmdTurtle.getPos(), 9.0), "command-spawned turtle has its home next to it (needed to lay eggs)");
		check.accept(cmdTurtle != null && cmdTurtle.isInLove(), "pair/spawn can start turtles in love");
		if (cmdTurtle != null) cmdTurtle.discard();

		// 10a. our turtles lay on the sand they are at, however far home is; plain wild green ones still need to be home
		BlockPos farSand = surface.add(0, 40, 0);
		for (BlockPos p : BlockPos.iterate(farSand.add(-2, -1, -2), farSand.add(2, -1, 2))) world.setBlockState(p, Blocks.SAND.getDefaultState());
		for (TurtleType type : List.of(TurtleTypes.DIRT, TurtleTypes.GREEN)) {
			TurtleEntity layer = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
			layer.setHomePos(farSand.add(500, 0, 0));
			layer.refreshPositionAndAngles(farSand.getX() + 0.5, farSand.getY(), farSand.getZ() + 0.5, 0, 0);
			TurtleHooks.setGenome(layer, Genetics.wild(type, r));
			world.spawnEntity(layer);
			((TurtleEntityAccessor) layer).chelo$setHasEgg(true);
			var goals = ((MobEntityAccessor) layer).chelo$goalSelector();
			// the goal waits up to 400 ticks before looking for sand, then digs for 200
			for (int i = 0; i < 1500 && layer.hasEgg(); i++) goals.tick();
			if (type == TurtleTypes.GREEN) {
				check.accept(layer.hasEgg() && world.getBlockState(farSand).isAir(), "wild green turtle must not lay away from home");
			} else {
				check.accept(!layer.hasEgg() && world.getBlockState(farSand).isOf(Blocks.TURTLE_EGG), "our turtle lays on sand away from home");
				check.accept(TurtleHooks.findClutch(world, farSand) != null, "clutch laid away from home is recorded at the egg");
			}
			layer.discard();
			world.removeBlock(farSand, false);
		}
		for (BlockPos p : BlockPos.iterate(farSand.add(-2, -1, -2), farSand.add(2, -1, 2))) world.removeBlock(p, false);

		// 10b. every type has a spawn egg that spawns that type
		for (TurtleType t : all) {
			var egg = org.devines.cheloniculture.ModItems.SPAWN_EGGS.get(t);
			BlockPos floor = surface.up(5);
			var ebox = new net.minecraft.util.math.Box(floor.up()).expand(1);
			for (var old : world.getEntitiesByClass(TurtleEntity.class, ebox, e -> true)) old.discard();
			if (egg != null) egg.useOnBlock(new net.minecraft.item.ItemUsageContext(world, null, net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(egg),
				new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(floor), net.minecraft.util.math.Direction.UP, floor, false)));
			var made = world.getEntitiesByClass(TurtleEntity.class, ebox, e -> true);
			check.accept(made.size() == 1 && TurtleHooks.genomeOf(made.get(0)).type().equals(t.id()), "spawn egg for " + t.id());
			made.forEach(net.minecraft.entity.Entity::discard);
		}

		// 11. release rules: only untagged, unnamed ADULT modded turtles (bred or non-green) can swim off
		java.util.function.BiFunction<Genome, Boolean, TurtleEntity> mk = (g2, baby2) -> {
			TurtleEntity t2 = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
			t2.setAttached(ModAttachments.GENOME, g2);
			if (baby2) t2.setBreedingAge(-100);
			return t2;
		};
		Genome greenWild = Genetics.wild(TurtleTypes.GREEN, r), redWild = Genetics.wild(TurtleTypes.RED, r), greenBred = greenWild.withBred(true);
		check.accept(!TurtleHooks.isReleasable(mk.apply(greenWild, false)), "release: plain wild green adults never leave");
		check.accept(TurtleHooks.isReleasable(mk.apply(redWild, false)), "release: untagged modded-type adults can swim off");
		check.accept(TurtleHooks.isReleasable(mk.apply(greenBred, false)), "release: untagged bred adults can swim off");
		check.accept(!TurtleHooks.isReleasable(mk.apply(greenBred, true)), "release: babies never leave");
		check.accept(!TurtleHooks.isReleasable(mk.apply(redWild, true)), "release: modded babies never leave");
		TurtleEntity tagged = mk.apply(redWild, false); tagged.setAttached(ModAttachments.TAG_SIDE, "left");
		check.accept(!TurtleHooks.isReleasable(tagged), "release: tagged turtles stay");
		TurtleEntity named = mk.apply(redWild, false); named.setCustomName(Text.literal("Bamboo"));
		check.accept(!TurtleHooks.isReleasable(named), "release: named turtles stay");

		// 12. modifier potions act on inheritance only: value spread and slot passing differ, mutation odds do not
		Genome pa = Genome.of(TurtleTypes.GREEN, List.of(Trait.FAST), Map.of(Gene.SPEED, 5f), true), pb = pa;
		double[] spread = new double[3], traitKept = new double[3], newType = new double[3], newGene = new double[3];
		Genetics.Inheritance[] modes = {Genetics.Inheritance.STABILIZED, Genetics.Inheritance.NORMAL, Genetics.Inheritance.CATALYZED};
		int rolls = 6000;
		for (int m = 0; m < 3; m++) {
			for (int i = 0; i < rolls; i++) {
				Genome k = Genetics.breed(pa, pb, r, 1.0, modes[m]);
				spread[m] += Math.abs(k.base(Gene.SPEED) - 5f) / rolls;
				if (k.has(Trait.FAST)) traitKept[m] += 1.0 / rolls;
				if (!k.type().equals("green")) newType[m] += 1.0 / rolls;
				if (k.traitList().stream().anyMatch(t -> t != Trait.FAST)) newGene[m] += 1.0 / rolls;
			}
		}
		check.accept(spread[0] < spread[1] && spread[1] < spread[2], "stabilizer narrows and catalyst widens gene values: " + java.util.Arrays.toString(spread));
		check.accept(traitKept[0] > traitKept[1] + 0.15, "stabilizer passes parental genes more reliably: " + java.util.Arrays.toString(traitKept));
		check.accept(Math.abs(newType[0] - newType[1]) < 0.03 && Math.abs(newType[2] - newType[1]) < 0.03, "potions leave type mutation odds alone: " + java.util.Arrays.toString(newType));
		for (int m = 0; m < 3; m++) check.accept(newGene[m] > 0.03 && newGene[m] < 0.065, "a slot mutates about 5% of the time with any potion: " + java.util.Arrays.toString(newGene));

		// 12b. slot genes: inheritance, effects on live and stored turtles, old saves
		slotGeneTest(world, surface.up(24), r, check);

		// 12c. the tank's modifier potions, from breeding to hatching
		potionTest(world, surface.up(24), r, check);

		// 13. automation: data turtles, tank shapes, rewards, the whole chain
		automationTest(world, surface.up(24), r, check);
		climateTest(world, surface.up(24), r, check);
		tideGateTest(world, surface.up(24), check);
		tideAutomationTest(world, surface.up(24), check);
		FloorChecks.run(world, surface.up(24), check);
		noDescriptions(world, check);
		CatalogCommands.check(world, surface.up(24), check);

		// the demo command's setup really works as a chain
		BlockPos demo = surface.up(24);
		buildDemo(world, demo);
		var demoTank = world.getBlockEntity(demo.add(-1, 1, 0)) instanceof TankBlockEntity t ? t : null;
		var demoNursery = world.getBlockEntity(demo.add(-6, 0, 2)) instanceof NurseryBlockEntity n ? n : null;
		var demoGate = world.getBlockEntity(demo.add(2, 0, -2)) instanceof TideGateBlockEntity g ? g : null;
		check.accept(demoTank != null && demoTank.shape() != null && demoTank.turtles().size() == 4 && demoTank.pairs().size() == 2, "demo: stocked tank with two pairs");
		check.accept(demoNursery != null && demoNursery.formed() && demoNursery.babyCount() == 4, "demo: stocked nursery");
		check.accept(demoGate != null && demoGate.inWater(), "demo: tide gate has water");
		List<BlockPos> demoParts = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(demo.add(-7, -1, -4), demo.add(5, 3, 5))) if (world.getBlockEntity(p) != null) demoParts.add(p.toImmutable());
		for (int i = 0; i < 40000 && demoGate != null && demoGate.queued() == 0 && demoGate.count(ModItems.PEARL) == 0; i++) tickMachines(world, demoParts);
		check.accept(demoGate != null && (demoGate.queued() > 0 || demoGate.count(ModItems.PEARL) > 0), "demo: grown turtles reach the tide gate");
		for (BlockPos p : demoParts) if (world.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
		clearBox(world, demo.add(-7, -2, -4), demo.add(5, 3, 5));
		for (var e : world.getEntitiesByClass(net.minecraft.entity.Entity.class, new net.minecraft.util.math.Box(demo).expand(24),
				e -> e instanceof net.minecraft.entity.ItemEntity || e instanceof net.minecraft.entity.ExperienceOrbEntity || e instanceof TurtleEntity)) e.discard();

		// 14. worldgen structures: registered, each layout builds what it promises, nest eggs carry their parents
		try { structuresTest(world, surface.up(60), r, check); }
		catch (RuntimeException e) { Cheloniculture.LOGGER.error("structures selftest threw", e); check.accept(false, "structures selftest threw " + e); }

		String result = failures.isEmpty() ? "CHELO_SELFTEST PASS (" + checks[0] + " checks)" : "CHELO_SELFTEST FAIL: " + String.join("; ", failures.stream().distinct().limit(10).toList());
		Cheloniculture.LOGGER.info(result);
		c.getSource().sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	/**
	 * The tank's modifier potions with the real machines: tank, small tube, incubator, hatchling. The potion is used up when a
	 * pair breeds, and its clutch keeps the effect through the tube, saving, breaking and egg blocks.
	 */
	private static void potionTest(ServerWorld world, BlockPos o, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		var none = Genetics.Inheritance.NORMAL; var catalyzed = Genetics.Inheritance.CATALYZED; var stabilized = Genetics.Inheritance.STABILIZED;
		var registries = world.getRegistryManager();
		var near = new net.minecraft.util.math.Box(o).expand(12);
		Runnable sweep = () -> world.getEntitiesByClass(net.minecraft.entity.Entity.class, near, e -> e instanceof net.minecraft.entity.ItemEntity || e instanceof TurtleEntity).forEach(net.minecraft.entity.Entity::discard);
		java.util.function.Supplier<List<net.minecraft.item.ItemStack>> eggItems = () -> world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, near, e -> e.getStack().isOf(net.minecraft.item.Items.TURTLE_EGG))
			.stream().map(net.minecraft.entity.ItemEntity::getStack).toList();
		clearBox(world, o.add(-5, -1, -2), o.add(6, 4, 6));
		sweep.run();

		// clutches saved before the field existed load as normal ones
		Genome parent = plainGenome(Trait.BOOSTED);
		var clutch = new org.devines.cheloniculture.block.IncubatorClutch(parent, parent, 3, 7);
		var codec = org.devines.cheloniculture.block.IncubatorClutch.CODEC;
		var saved = codec.encodeStart(JsonOps.INSTANCE, clutch).getOrThrow();
		check.accept(!saved.toString().contains("inheritance") && codec.parse(JsonOps.INSTANCE, saved).getOrThrow().equals(clutch), "a clutch without the potion field loads as a normal one");
		check.accept(codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, clutch.withInheritance(stabilized)).getOrThrow()).getOrThrow().inheritance() == stabilized, "a clutch's potion is saved");

		BlockPos ctl = buildTank(world, o, 4, 4), tube = o.add(-2, 0, 2), incPos = o.add(-3, 0, 2);
		world.setBlockState(tube, ModAutomation.SMALL_TUBE.getDefaultState());
		world.setBlockState(incPos, ModBlocks.INCUBATOR.getDefaultState());
		if (world.getBlockEntity(ctl) instanceof TankBlockEntity tank && world.getBlockEntity(incPos) instanceof IncubatorBlockEntity inc) {
			tank.validate();
			for (int i = 0; i < 2; i++) tank.receive(Cargo.of(StoredTurtle.of(parent, false)));
			tank.match(0, 1);
			TankPair pair = tank.pairs().get(0);
			Map<Genetics.Inheritance, net.minecraft.item.ItemStack> potions = Map.of(none, net.minecraft.item.ItemStack.EMPTY,
				catalyzed, ModPotions.stack(ModPotions.GENE_CATALYST), stabilized, ModPotions.stack(ModPotions.GENETIC_STABILIZER));

			tank.setStack(TankBlockEntity.SLOT_MODIFIER, potions.get(catalyzed).copy());
			check.accept(!tank.breed(pair, r) && ModPotions.isModifier(tank.getStack(TankBlockEntity.SLOT_MODIFIER)), "tank: no clutch, no potion used");
			tank.setStack(TankBlockEntity.SLOT_FOOD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 64));
			tank.breed(pair, r);
			tank.breed(pair, r);
			check.accept(tank.getStack(TankBlockEntity.SLOT_MODIFIER).isEmpty(), "tank: breeding uses the potion up");
			for (int i = 0; i < 400 && inc.clutchCount() < 2; i++) tickMachines(world, List.of(ctl, tube));
			check.accept(inc.clutches().stream().map(k -> k.inheritance()).toList().equals(List.of(catalyzed, none)), "one potion, one clutch, and it travels the tube: " + inc.clutches().stream().map(k -> k.inheritance()).toList());
			check.accept(inc.propertyDelegate().get(IncubatorBlockEntity.DATA_INHERITANCE) == catalyzed.ordinal() && inc.propertyDelegate().get(IncubatorBlockEntity.DATA_INHERITANCE + 1) == none.ordinal(), "the incubator GUI knows which clutch had the potion");
			inc.read(inc.createNbt(registries), registries);
			check.accept(inc.clutchCount() == 2 && inc.clutches().get(0).inheritance() == catalyzed, "a clutch's potion survives saving in the incubator");

			// breaking the incubator: the eggs keep parents and potion, as items, as an egg block, and back in an incubator
			world.setBlockState(incPos, Blocks.AIR.getDefaultState());
			var eggs = eggItems.get().stream().filter(s -> org.devines.cheloniculture.world.NestEggs.parentsOf(s) != null && org.devines.cheloniculture.world.NestEggs.parentsOf(s).inheritance() == catalyzed).toList();
			check.accept(eggItems.get().size() == 2 && eggs.size() == 1, "breaking an incubator gives back each clutch's eggs with its potion: " + eggItems.get());
			if (eggs.size() == 1) {
				BlockPos nest = o.add(-3, 0, -1);
				world.setBlockState(nest, Blocks.TURTLE_EGG.getDefaultState());
				TurtleHooks.onEggPlaced(world, nest, eggs.get(0));
				var scooped = org.devines.cheloniculture.item.EggNetItem.scoop(world, nest);
				check.accept(org.devines.cheloniculture.world.NestEggs.parentsOf(eggs.get(0)).equals(org.devines.cheloniculture.world.NestEggs.parentsOf(scooped))
					&& !org.devines.cheloniculture.world.NestEggs.isWild(scooped), "placed and netted again, the eggs still have their potion and named parents");
				world.setBlockState(incPos, ModBlocks.INCUBATOR.getDefaultState());
				((IncubatorBlockEntity) world.getBlockEntity(incPos)).addEggs(1, org.devines.cheloniculture.world.NestEggs.parentsOf(scooped), false, r);
				check.accept(((IncubatorBlockEntity) world.getBlockEntity(incPos)).clutches().get(0).inheritance() == catalyzed, "and bring it into an incubator by hand");
			}
			sweep.run();

			// what hatches really differs: how far the values land from the parents' (all at the same level)
			java.util.function.ToDoubleFunction<List<Genome>> spread = kids -> kids.stream().mapToDouble(k -> java.util.Arrays.stream(Gene.values()).filter(g -> g != Gene.ARMOR)
				.mapToDouble(g -> Math.abs(k.base(g) - parent.base(g))).average().orElse(0)).average().orElse(-1);
			Map<Genetics.Inheritance, Double> hatched = new EnumMap<>(Genetics.Inheritance.class), onSand = new EnumMap<>(Genetics.Inheritance.class);
			int stuck = 0;
			for (var kind : Genetics.Inheritance.values()) {
				world.setBlockState(incPos, Blocks.AIR.getDefaultState());
				world.setBlockState(incPos, ModBlocks.INCUBATOR.getDefaultState());
				sweep.run();
				var hatchery = (IncubatorBlockEntity) world.getBlockEntity(incPos);
				List<Genome> kids = new ArrayList<>();
				for (int round = 0; round < 40; round++) {
					tank.setStack(TankBlockEntity.SLOT_FOOD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 2));
					tank.setStack(TankBlockEntity.SLOT_MODIFIER, potions.get(kind).copy());
					tank.breed(pair, r);
					for (int i = 0; i < 200 && hatchery.clutchCount() == 0; i++) tickMachines(world, List.of(ctl, tube));
					for (int i = 0; i < 20000 && hatchery.clutchCount() > 0; i++) IncubatorBlockEntity.tick(world, incPos, world.getBlockState(incPos), hatchery);
					// the only tube brings eggs in, so they come out on top instead of waiting inside for good
					stuck += hatchery.waitingCount();
					for (TurtleEntity baby : world.getEntitiesByClass(TurtleEntity.class, new net.minecraft.util.math.Box(incPos).expand(2), TurtleEntity::isBaby)) { kids.add(TurtleHooks.genomeOf(baby)); baby.discard(); }
				}
				hatched.put(kind, spread.applyAsDouble(kids));

				// the same clutch as an egg block: hatchlings roll when they enter the world
				BlockPos nest = o.add(-3, 0, -1);
				TurtleHooks.recordClutch(world, nest, new org.devines.cheloniculture.Clutch.Parents(parent, parent, kind), false);
				kids.clear();
				for (int i = 0; i < 100; i++) {
					TurtleEntity baby = EntityType.TURTLE.create(world, SpawnReason.BREEDING);
					baby.setBreedingAge(-24000);
					baby.setHomePos(nest);
					baby.refreshPositionAndAngles(nest, 0, 0);
					world.spawnEntity(baby);
					kids.add(TurtleHooks.genomeOf(baby));
					baby.discard();
				}
				TurtleHooks.forgetClutch(world, nest);
				onSand.put(kind, spread.applyAsDouble(kids));
			}
			check.accept(stuck == 0, "hatchlings leave an incubator whose only tube brings eggs: " + stuck + " stuck");
			Cheloniculture.LOGGER.info("CHELO potions: values land this far from the parents: tank to incubator {}, egg blocks {}", hatched, onSand);
			for (var by : List.of(hatched, onSand))
				check.accept(by.get(stabilized) > 0 && by.get(stabilized) < 0.4 && by.get(none) > 0.4 && by.get(none) < 0.85 && by.get(catalyzed) > 0.85, "tank potions change what hatches: " + hatched + ", egg blocks " + onSand);

			// by hand, on the controller and on any glass; and the same slots in the GUI
			var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
			player.getInventory().clear();
			player.getAbilities().creativeMode = false;
			var hand = net.minecraft.util.Hand.MAIN_HAND;
			for (BlockPos at : List.of(ctl, o.add(1, 2, 1))) {
				tank.clear();
				for (var stack : List.of(potions.get(stabilized), new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 5), potions.get(catalyzed))) {
					player.setStackInHand(hand, stack.copy());
					player.interactionManager.interactBlock(player, world, player.getMainHandStack(), hand,
						new net.minecraft.util.hit.BlockHitResult(at.toCenterPos(), net.minecraft.util.math.Direction.UP, at, false));
					boolean second = stack == potions.get(catalyzed);
					check.accept(player.getMainHandStack().isEmpty() != second, "tank: right-click puts " + stack + (second ? " nowhere while a potion is loaded" : " in"));
				}
				check.accept(ModPotions.is(tank.getStack(TankBlockEntity.SLOT_MODIFIER), ModPotions.GENETIC_STABILIZER) && tank.getStack(TankBlockEntity.SLOT_FOOD).getCount() == 5, "tank: potion and seagrass each have their slot");
			}
			check.accept(tank.status().getString().contains(potions.get(stabilized).getName().getString()), "tank status names the loaded potion: " + tank.status().getString());
			player.getInventory().clear();
			tank.clear();
			var gui = new MachineScreenHandler(ModScreens.TANK, 0, player.getInventory(), MachineScreenHandler.TANK, ctl, tank, new net.minecraft.screen.ArrayPropertyDelegate(3));
			player.getInventory().setStack(9, potions.get(catalyzed).copy());
			player.getInventory().setStack(10, ModPotions.stack(net.minecraft.potion.Potions.AWKWARD));
			gui.quickMove(player, 2);
			gui.quickMove(player, 3);
			check.accept(ModPotions.is(tank.getStack(TankBlockEntity.SLOT_MODIFIER), ModPotions.GENE_CATALYST) && tank.getStack(TankBlockEntity.SLOT_FOOD).isEmpty(), "shift-click loads a modifier potion and no other");
			check.accept(slotsApart(gui), "the tank GUI's slots don't overlap");
			player.getInventory().clear();
			tank.clear();
			tank.clearPending();
			tank.turtles().clear();
		} else check.accept(false, "tank and incubator for the potion test");
		clearBox(world, o.add(-5, -1, -2), o.add(6, 4, 6));
		sweep.run();

		// the tester's rig: one clutch of each kind
		TurtleRigs.tankPotionBred(world, o);
		check.accept(world.getBlockEntity(o.add(-3, 0, 2)) instanceof IncubatorBlockEntity inc && inc.clutches().stream().map(k -> k.inheritance()).toList().equals(List.of(none, catalyzed, stabilized)),
			"rig tankpotion bred: a plain, a catalyst and a stabilizer clutch");
		for (BlockPos p : BlockPos.iterate(o.add(-7, -2, -4), o.add(5, 3, 5))) {
			if (world.getBlockEntity(p) instanceof TankBlockEntity t) { t.turtles().clear(); t.clearPending(); }
			if (world.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
		}
		clearBox(world, o.add(-7, -2, -4), o.add(5, 3, 5));
		sweep.run();

		// an incubator from before the move: its potion goes back to the player, everything else stays in its slot
		TurtleRigs.oldIncubator(world, o);
		if (world.getBlockEntity(o) instanceof IncubatorBlockEntity old) {
			old.read(old.createNbt(registries), registries);
			var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
			player.getInventory().clear();
			IncubatorBlockEntity.tick(world, o, world.getBlockState(o), old);
			player.interactionManager.interactBlock(player, world, net.minecraft.item.ItemStack.EMPTY, net.minecraft.util.Hand.MAIN_HAND,
				new net.minecraft.util.hit.BlockHitResult(o.toCenterPos(), net.minecraft.util.math.Direction.UP, o, false));
			boolean back = false;
			for (int i = 0; i < player.getInventory().size(); i++) back |= ModPotions.is(player.getInventory().getStack(i), ModPotions.GENE_CATALYST);
			check.accept(back && old.getStack(IncubatorBlockEntity.SLOT_OLD_MODIFIER).isEmpty(), "using an old incubator hands its potion back");
			check.accept(old.getStack(0).isOf(net.minecraft.item.Items.NAME_TAG) && old.getStack(2).isOf(net.minecraft.item.Items.COAL)
				&& org.devines.cheloniculture.climate.Climate.isSample(old.getStack(3)) && old.getStack(4).isOf(net.minecraft.item.Items.RED_DYE), "tags, fuel, sample and dye stay in their slots");
			for (boolean climate : new boolean[] {false, true}) {
				var gui = new org.devines.cheloniculture.screen.IncubatorScreenHandler(0, player.getInventory(), old, old.propertyDelegate(), climate);
				check.accept(gui.slots.stream().noneMatch(s -> s.inventory == old && s.getIndex() == IncubatorBlockEntity.SLOT_OLD_MODIFIER) && gui.machineSlots() == (climate ? 4 : 2) && slotsApart(gui),
					"the incubator GUI has no potion slot, and its slots don't overlap");
			}
			player.getInventory().clear();
			old.setStack(IncubatorBlockEntity.SLOT_OLD_MODIFIER, ModPotions.stack(ModPotions.GENE_CATALYST));
			world.setBlockState(o, Blocks.AIR.getDefaultState());
			check.accept(world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, near, e -> ModPotions.isModifier(e.getStack())).size() == 1, "breaking an old incubator drops its potion");
		} else check.accept(false, "old incubator");
		clearBox(world, o.add(-1, -1, -1), o.add(1, 1, 1));
		sweep.run();
	}

	private static boolean slotsApart(net.minecraft.screen.ScreenHandler gui) {
		for (var a : gui.slots) for (var b : gui.slots) if (a != b && Math.abs(a.x - b.x) < 18 && Math.abs(a.y - b.y) < 18) return false;
		return true;
	}

	/** A green turtle with every value at its multiplier-1 level (armor 0) and the given slot genes. */
	private static Genome plainGenome(Trait... genes) {
		Map<Gene, Float> v = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) v.put(g, g == Gene.ARMOR ? 0f : 5f);
		return Genome.of(TurtleTypes.GREEN, List.of(genes), v, true);
	}

	private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-3; }

	private static void slotGeneTest(ServerWorld world, BlockPos at, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		check.accept(Trait.values().length == 18 && Trait.MAX_SLOTS == 5, "18 slot genes, 5 slots");

		// inheritance: a random draw from both parents' slots, no duplicates, empties included
		Genome fiveA = plainGenome(Trait.FAST, Trait.HEALTHY, Trait.ARMORED, Trait.THORNY, Trait.SAFE);
		Genome fiveB = plainGenome(Trait.SLOW, Trait.SICKLY, Trait.LETHAL, Trait.PASSIVE, Trait.BOOSTED);
		Genome none = plainGenome();
		java.util.Set<Trait> seen = new java.util.HashSet<>();
		int mutated = 0, emptied = 0, full = 0, n = 6000;
		for (int i = 0; i < n; i++) {
			Genome k = Genetics.breed(fiveA, fiveB, r);
			check.accept(k.traitList().size() <= Trait.MAX_SLOTS && k.traits().stream().distinct().count() == k.traits().size(), "slots <= 5, no duplicates");
			seen.addAll(k.traitList());
			if (k.traitList().size() == 5) full++;
			else emptied++;
			if (k.traitList().stream().anyMatch(t -> !fiveA.has(t) && !fiveB.has(t))) mutated++;
		}
		check.accept(seen.size() == 18, "every gene can turn up: " + seen.size());
		// from ten different genes a child is always full unless the mutation emptied a slot (5% x 1/9)
		check.accept(full > n * 0.98 && emptied < n * 0.02, "ten parental genes fill all five slots: " + full + "/" + n);
		// 5% mutate, and 8 of the 14 possible new contents are genes neither parent had
		check.accept(mutated > n * 0.02 && mutated < n * 0.04, "mutations bring in genes neither parent had: " + mutated);
		int blank = 0;
		for (int i = 0; i < n; i++) if (Genetics.breed(none, none, r).traitList().isEmpty()) blank++;
		check.accept(blank > n * 0.93 && blank < n * 0.97, "empty parents give empty children but for the mutation: " + blank);
		for (int i = 0; i < 500; i++) {
			Genome k = Genetics.breed(fiveA, fiveA, r, 0.0);
			check.accept(k.traitList().size() == 5 && k.traitList().containsAll(fiveA.traitList()), "identical parents pass all five on");
		}

		// effects
		Genome base = plainGenome();
		check.accept(near(plainGenome(Trait.FAST).speedFactor(), base.speedFactor() * 2), "fast doubles speed");
		check.accept(near(plainGenome(Trait.SLOW).speedFactor(), base.speedFactor() / 2), "slow halves speed");
		check.accept(near(plainGenome(Trait.HEALTHY).healthFactor(), 2) && near(plainGenome(Trait.SICKLY).healthFactor(), 0.5), "healthy and sickly health");
		check.accept(near(plainGenome(Trait.ARMORED).armorPoints(0), 4) && near(base.armorPoints(0), 0), "armored adds 4 armor");
		check.accept(near(base.attackDamage(2), 2) && near(plainGenome(Trait.LETHAL).attackDamage(2), 4), "default 2 damage, lethal doubles");
		check.accept(near(plainGenome(Trait.SAFE, Trait.LETHAL).attackDamage(6), 1), "safe is half a heart, even with lethal");
		check.accept(near(Genetics.wild(TurtleTypes.GREEN, r).attackDamage(2), 2), "wild turtles hit for exactly 2");
		check.accept(base.growTicks() == 24000 && plainGenome(Trait.BOOSTED).growTicks() == 12000 && plainGenome(Trait.SLUGGISH).growTicks() == 48000, "boosted and sluggish growth time");
		check.accept(base.breedCooldownTicks() == 6000 && plainGenome(Trait.FERTILE).breedCooldownTicks() == 3000 && !plainGenome(Trait.INFERTILE).canBreed(), "fertile and infertile");
		check.accept(plainGenome(Trait.PASSIVE).temper() == Genome.Temper.PASSIVE && plainGenome(Trait.NEUTRAL, Trait.FAST).temper() == Genome.Temper.NEUTRAL
			&& plainGenome(Trait.HOSTILE).temper() == Genome.Temper.HOSTILE && base.temper() == Genome.Temper.TYPE, "one temper gene sets the temper");
		for (List<Trait> several : List.of(List.of(Trait.PASSIVE, Trait.HOSTILE), List.of(Trait.PASSIVE, Trait.NEUTRAL), List.of(Trait.HOSTILE, Trait.NEUTRAL), List.of(Trait.HOSTILE, Trait.PASSIVE, Trait.NEUTRAL)))
			check.accept(plainGenome(several.toArray(Trait[]::new)).temper() == Genome.Temper.TYPE, several + " cancel out: the type decides");
		check.accept(TurtleTypes.BRITTLE.cap(Gene.HEALTH) < Gene.MAX_LEVEL && TurtleTypes.OBSIDIAN.cap(Gene.SPEED) < Gene.MAX_LEVEL, "brittle health and obsidian speed are capped");
		for (TurtleType t : TurtleTypes.all()) for (Gene g : Gene.values()) check.accept(t.floor(g) <= t.cap(g), t.id() + " " + g + " limits are ordered");

		clearBox(world, at.add(-6, -1, -6), at.add(6, 4, 6));
		for (BlockPos p : BlockPos.iterate(at.add(-6, -1, -6), at.add(6, -1, 6))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		java.util.function.Function<Genome, TurtleEntity> live = g -> {
			TurtleEntity t = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
			t.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
			t.setHomePos(at);
			TurtleHooks.setGenome(t, g);
			return t;
		};
		TurtleEntity plain = live.apply(base);
		TurtleEntity strong = live.apply(plainGenome(Trait.FAST, Trait.HEALTHY, Trait.ARMORED, Trait.REGENERATIVE));
		check.accept(near(strong.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.MOVEMENT_SPEED), 2 * plain.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.MOVEMENT_SPEED)), "live: fast");
		check.accept(near(strong.getMaxHealth(), 2 * plain.getMaxHealth()) && near(strong.getHealth(), strong.getMaxHealth()), "live: healthy, at full health");
		check.accept(near(strong.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.ARMOR), 4), "live: armored");
		check.accept(strong.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.REGENERATION), "live: regenerative");
		TurtleHooks.setGenome(strong, base);
		check.accept(!strong.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.REGENERATION) && near(strong.getMaxHealth(), plain.getMaxHealth()), "live: effects go when the genes do");

		// grow-up drops: live, and in the nursery
		for (var entry : List.of(Map.entry(Trait.PRODUCTIVE, 2), Map.entry(Trait.UNPRODUCTIVE, 0))) {
			Genome g = Genome.of(TurtleTypes.DIRT, List.of(entry.getKey()), Map.of(Gene.YIELD, 5f), true);
			TurtleEntity t = live.apply(g);
			world.spawnEntity(t);
			var box = t.getBoundingBox().expand(3);
			world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, box, e -> true).forEach(net.minecraft.entity.Entity::discard);
			t.setBreedingAge(-100);
			t.setBreedingAge(0);
			var drops = world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, box, e -> true);
			int scutes = drops.stream().filter(e -> e.getStack().isOf(net.minecraft.item.Items.TURTLE_SCUTE)).mapToInt(e -> e.getStack().getCount()).sum();
			int dirt = drops.stream().filter(e -> e.getStack().isOf(net.minecraft.item.Items.DIRT)).mapToInt(e -> e.getStack().getCount()).sum();
			double liveF = org.devines.cheloniculture.climate.Conditions.at(world, t.getBlockPos()).factor(TurtleTypes.DIRT); // climate, see climate/Habitat
			check.accept(scutes == entry.getValue() && dirt >= Math.floor(2 * entry.getValue() * liveF) && dirt <= Math.ceil(2 * entry.getValue() * liveF), entry.getKey() + " live drops: " + scutes + " scutes, " + dirt + " dirt");
			check.accept(TurtleHooks.dropCount(g) == 2 * entry.getValue(), entry.getKey() + " drop count");
			drops.forEach(net.minecraft.entity.Entity::discard);
			t.discard();

			BlockPos nursery = at.add(2, 0, 2);
			buildNursery(world, nursery);
			if (world.getBlockEntity(nursery) instanceof NurseryBlockEntity be) {
				be.receive(Cargo.of(StoredTurtle.of(g, true).withAge(-1)));
				be.serverTick(world);
				int s = 0, d = 0;
				for (int i = 0; i < NurseryBlockEntity.SLOT_FOOD; i++) {
					if (be.getStack(i).isOf(net.minecraft.item.Items.TURTLE_SCUTE)) s += be.getStack(i).getCount();
					if (be.getStack(i).isOf(net.minecraft.item.Items.DIRT)) d += be.getStack(i).getCount();
				}
				double nf = be.conditions().factor(TurtleTypes.DIRT);
				check.accept(s == entry.getValue() && d >= Math.floor(2 * entry.getValue() * nf) && d <= Math.ceil(2 * entry.getValue() * nf), entry.getKey() + " nursery drops: " + s + " scutes, " + d + " dirt");
				be.clear();
			} else check.accept(false, "nursery for drop test");
			clearBox(world, nursery.add(-1, 0, -1), nursery.add(2, 3, 2));
			world.getEntitiesByClass(net.minecraft.entity.Entity.class, new net.minecraft.util.math.Box(at).expand(8), e -> !(e instanceof net.minecraft.entity.player.PlayerEntity)).forEach(net.minecraft.entity.Entity::discard);
		}

		// stored turtles and clutches
		check.accept(StoredTurtle.of(plainGenome(Trait.BOOSTED), true).age() == -12000, "carrier / tube hatchlings use their growth genes");
		check.accept(new org.devines.cheloniculture.block.IncubatorClutch(plainGenome(Trait.BOOSTED), plainGenome(Trait.BOOSTED), 1, 0).hatchTicks() == IncubatorBlockEntity.BASE_HATCH_TICKS / 2
			&& new org.devines.cheloniculture.block.IncubatorClutch(plainGenome(Trait.SLUGGISH), plainGenome(Trait.SLUGGISH), 1, 0).hatchTicks() == IncubatorBlockEntity.BASE_HATCH_TICKS * 2, "incubator hatch time follows parents");
		BlockPos eggs = at.add(-3, 0, -3);
		TurtleHooks.recordClutch(world, eggs, plainGenome(Trait.BOOSTED), plainGenome(Trait.BOOSTED));
		check.accept(near(TurtleHooks.eggTimeFactor(world, eggs), 0.5) && near(TurtleHooks.eggTimeFactor(world, eggs.up()), 1), "egg blocks hatch at the parents' pace");

		// tank: infertile pairs never breed, fertile pairs breed sooner
		BlockPos controller = buildTank(world, at.add(-1, 1, -1), 4, 4);
		if (world.getBlockEntity(controller) instanceof TankBlockEntity tank) {
			tank.validate();
			for (Genome g : List.of(plainGenome(Trait.INFERTILE), base, plainGenome(Trait.FERTILE), plainGenome(Trait.FERTILE))) tank.receive(Cargo.of(StoredTurtle.of(g, false)));
			tank.match(0, 1);
			tank.match(2, 3);
			tank.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 8));
			check.accept(!tank.breed(tank.pairOf(0), r), "tank: an infertile turtle makes no clutch");
			check.accept(tank.breedTicks(tank.pairOf(2)) == TankBlockEntity.BREED_TICKS / 2, "tank: fertile pair breeds twice as often");
			for (int i = 0; i < TankBlockEntity.BREED_TICKS / 2; i++) tank.serverTick(world);
			check.accept(tank.pendingClutches() == 1 && tank.pairOf(0).progress() == 0, "tank: only the fertile pair progressed");
			tank.turtles().clear();
			tank.clearPending();
			tank.clear();
		} else check.accept(false, "tank for gene test");
		clearBox(world, at.add(-6, -1, -6), at.add(6, 4, 6));

		// live breeding rules
		TurtleEntity mum = live.apply(base), sterile = live.apply(plainGenome(Trait.INFERTILE));
		mum.setLoveTicks(600);
		sterile.setLoveTicks(600);
		check.accept(!mum.canBreedWith(sterile) && !sterile.canBreedWith(mum), "live: nobody mates with an infertile turtle");
		sterile.setLoveTicks(0);
		check.accept(!sterile.canEat(), "live: infertile turtles refuse breeding food");

		// temper and thorns
		TurtleEntity hostile = live.apply(plainGenome(Trait.HOSTILE)), prey = live.apply(base);
		world.spawnEntity(hostile);
		prey.refreshPositionAndAngles(at.getX() + 2.5, at.getY(), at.getZ() + 0.5, 0, 0);
		world.spawnEntity(prey);
		check.accept(TurtleBrain.pickTarget(hostile) == null, "the hostile gene leaves other turtles alone");
		var pig = EntityType.PIG.create(world, SpawnReason.COMMAND);
		pig.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 3.5, 0, 0);
		world.spawnEntity(pig);
		check.accept(TurtleBrain.pickTarget(hostile) == pig, "...but attacks anything else");
		pig.discard();
		TurtleHooks.setGenome(hostile, plainGenome(Trait.NEUTRAL));
		check.accept(TurtleBrain.pickTarget(hostile) == null, "neutral leaves others alone until hit");
		hostile.setAttacker(prey);
		check.accept(TurtleBrain.pickTarget(hostile) == prey, "neutral fights back");
		TurtleHooks.setGenome(hostile, plainGenome(Trait.PASSIVE));
		check.accept(TurtleBrain.pickTarget(hostile) == null, "passive never attacks");
		// several temper genes: back to what the type does, for a Hostile turtle and for one that never fights
		var cow = EntityType.COW.create(world, SpawnReason.COMMAND);
		cow.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 3.5, 0, 0);
		world.spawnEntity(cow);
		for (List<Trait> several : List.of(List.of(Trait.PASSIVE, Trait.HOSTILE), List.of(Trait.PASSIVE, Trait.NEUTRAL), List.of(Trait.HOSTILE, Trait.NEUTRAL), List.of(Trait.HOSTILE, Trait.PASSIVE, Trait.NEUTRAL))) {
			TurtleHooks.setGenome(hostile, Genome.of(TurtleTypes.HOSTILE, several, Map.of(), false));
			check.accept(TurtleBrain.pickTarget(hostile) == cow, "a hostile turtle with " + several + " attacks as usual");
			TurtleHooks.setGenome(hostile, Genome.of(TurtleTypes.RED, several, Map.of(), false));
			check.accept(TurtleBrain.pickTarget(hostile) == null, "a red turtle with " + several + " attacks nobody, not even back");
		}
		cow.discard();
		TurtleHooks.setGenome(hostile, plainGenome(Trait.THORNY));
		float before = prey.getHealth();
		hostile.damage(world, world.getDamageSources().mobAttack(prey), 1f);
		check.accept(prey.getHealth() < before, "thorny hurts whoever strikes it");
		hostile.discard();
		prey.discard();
		clearBox(world, at.add(-6, -1, -6), at.add(6, -1, 6));

		// old saves
		var old = new com.google.gson.Gson().fromJson("{\"type\":\"dirt\",\"traits\":[\"brisk\",\"sluggish\",\"barren\",\"quick_grower\",\"nonsense\"],\"values\":{\"vitality\":7,\"speed\":4,\"fertility\":5,\"growth\":4,\"yield\":4},\"bred\":true}", com.google.gson.JsonElement.class);
		Genome m = Genome.CODEC.parse(JsonOps.INSTANCE, old).result().orElse(null);
		check.accept(m != null && m.traitList().equals(List.of(Trait.FAST, Trait.SLOW, Trait.BOOSTED)), "old traits map to new genes: " + (m == null ? null : m.traits()));
		check.accept(m != null && m.base(Gene.HEALTH) == 7 && m.base(Gene.DAMAGE) == 5 && m.base(Gene.ARMOR) == 0 && m.base(Gene.FERTILITY) == 2 && m.canBreed(),
			"old values: vitality becomes health, new genes default, barren stays a fertility penalty");
		check.accept(m != null && Genome.CODEC.parse(JsonOps.INSTANCE, Genome.CODEC.encodeStart(JsonOps.INSTANCE, m).getOrThrow()).getOrThrow().equals(m), "migrated genome roundtrips");
		Genome slow = plainGenome(Trait.SLUGGISH);
		check.accept(Genome.CODEC.parse(JsonOps.INSTANCE, Genome.CODEC.encodeStart(JsonOps.INSTANCE, slow).getOrThrow()).getOrThrow().equals(slow), "new sluggish is not migrated to slow");
	}

	public static void buildNursery(ServerWorld world, BlockPos origin) { buildNursery(world, origin, NurseryRealm.OVERWORLD); }

	/** A nursery cube whose floors make it an Overworld, Nether or End nursery. */
	public static void buildNursery(ServerWorld world, BlockPos origin, NurseryRealm realm) {
		List<BlockPos> cube = NurseryBlock.cube(origin);
		for (int n = 7; n >= 0; n--) { // the master (corner 0) goes in last
			int i = n;
			var block = i == 2 ? ModAutomation.NURSERY_CONTROLLER : (i & 2) != 0 ? ModAutomation.NURSERY_FRAME : i == 0 || i == 1 ? realm.dry() : realm.wet();
			world.setBlockState(cube.get(i), block.getDefaultState());
		}
	}

	private static void automationTest(ServerWorld world, BlockPos o, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		check.accept(TankShape.capacity(2, 2) == 1 && TankShape.capacity(3, 3) == 1 && TankShape.capacity(4, 4) == 4
			&& TankShape.capacity(10, 4) == 10 && TankShape.capacity(16, 16) == 64, "tank capacity counts whole 2x2 squares");

		// stored turtles survive the codec and a trip through a live entity
		StoredTurtle soft = StoredTurtle.of(Genetics.wild(TurtleTypes.SOFT, r).withBred(true), false);
		StoredTurtle kid = new StoredTurtle(soft.genome(), java.util.Optional.of("left"), java.util.Optional.of("Pip"), -500);
		var json = StoredTurtle.CODEC.encodeStart(JsonOps.INSTANCE, kid).getOrThrow();
		check.accept(StoredTurtle.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(kid), "stored turtle codec roundtrip");
		TurtleEntity live = kid.spawn(world, o.getX(), o.getY() + 12, o.getZ());
		check.accept(live != null && StoredTurtle.from(live).equals(kid), "turtle -> entity -> data keeps genome, tag, name and age");
		if (live != null) live.discard();

		// rewards: bred, tier 2+ gives a pearl
		check.accept(Release.reward(soft.genome()).pearls() == 1, "bred soft turtle is worth a pearl");
		for (TurtleType t : List.of(TurtleTypes.GREEN, TurtleTypes.RED, TurtleTypes.YELLOW, TurtleTypes.BLUE))
			check.accept(Release.reward(Genetics.wild(t, r).withBred(true)).pearls() == 0, t.id() + " gives no pearl");
		check.accept(Release.reward(soft.genome().withBred(false)).equals(new Release(0, 0)), "unbred turtles are worth nothing");

		var area = new net.minecraft.util.math.Box(o).expand(24);
		Runnable sweep = () -> {
			for (var e : world.getEntitiesByClass(net.minecraft.entity.Entity.class, area,
					e -> e instanceof net.minecraft.entity.ItemEntity || e instanceof net.minecraft.entity.ExperienceOrbEntity || e instanceof TurtleEntity)) e.discard();
		};
		sweep.run();
		java.util.function.IntSupplier drops = () -> world.getEntitiesByClass(net.minecraft.entity.Entity.class, area,
			e -> e.isAlive() && (e instanceof net.minecraft.entity.ItemEntity || e instanceof net.minecraft.entity.ExperienceOrbEntity)).size();

		// killing: ours give nothing; plain wild green stays vanilla (lightning always yields a bowl)
		for (var entry : List.of(Map.entry(Genetics.wild(TurtleTypes.GREEN, r).withBred(true), false), Map.entry(soft.genome(), false),
				Map.entry(Genetics.wild(TurtleTypes.RED, r), false), Map.entry(Genetics.wild(TurtleTypes.GREEN, r), true))) {
			TurtleEntity victim = StoredTurtle.of(entry.getKey(), false).spawn(world, o.getX(), o.getY() + 12, o.getZ());
			victim.damage(world, world.getDamageSources().lightningBolt(), 1000f);
			check.accept((drops.getAsInt() > 0) == entry.getValue(), "kill drops for " + entry.getKey().type() + " bred=" + entry.getKey().bred() + ": " + drops.getAsInt());
			sweep.run();
		}

		// hand release: pearl into the inventory, nothing on the ground
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		TurtleEntity pet = soft.spawn(world, o.getX(), o.getY() + 12, o.getZ());
		check.accept(TurtleHooks.handRelease(pet, player) && pet.isRemoved(), "hand release removes the turtle");
		check.accept(player.getInventory().count(ModItems.PEARL) == 1, "hand release puts the pearl in the inventory");
		check.accept(world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true).isEmpty(), "hand release drops no items");
		for (int i = 0; i < player.getInventory().main.size(); i++) player.getInventory().main.set(i, new net.minecraft.item.ItemStack(net.minecraft.item.Items.STICK, 64));
		TurtleEntity kept = soft.spawn(world, o.getX(), o.getY() + 12, o.getZ());
		check.accept(!TurtleHooks.handRelease(kept, player) && !kept.isRemoved(), "full inventory keeps the turtle");
		player.getInventory().clear();
		sweep.run();

		// tank shape: rectangles are fine, walls must be glass
		BlockPos c = buildTank(world, o, 10, 4);
		TankShape shape = TankShape.find(world, c).shape();
		check.accept(shape != null && shape.width() == 10 && shape.depth() == 4 && shape.capacity() == 10, "10x4 tank is valid and holds 10");
		world.setBlockState(o.add(4, 2, 2), Blocks.AIR.getDefaultState());
		check.accept(TankShape.find(world, c).shape() == null, "tank with a hole in the roof is invalid");
		BlockPos pane = o.add(4, 2, 2), edge = o.add(4, 2, -1);
		world.setBlockState(pane, Blocks.GLASS.getDefaultState());
		check.accept(TankShape.find(world, c).shape() == null, "plain glass is not a tank wall");
		world.setBlockState(pane, ModAutomation.TANK_GLASS.getDefaultState());
		world.setBlockState(edge, ModAutomation.TANK_GLASS.getDefaultState());
		check.accept(TankShape.find(world, c).shape() == null, "tank edges must be frames");
		world.setBlockState(edge, ModAutomation.TANK_FRAME.getDefaultState());
		if (world.getBlockEntity(c) instanceof TankBlockEntity t) {
			t.validate();
			check.accept(world.getBlockState(pane).get(TankParts.FORMED) && world.getBlockState(edge).get(TankParts.SHAPE) == 0
				&& world.getBlockState(o.add(-1, -1, -1)).get(TankParts.SHAPE) == 3, "formed tank switches its blocks over");
			check.accept(world.getBlockState(c).get(net.minecraft.state.property.Properties.HORIZONTAL_FACING) == net.minecraft.util.math.Direction.WEST
				&& !TankParts.isSolidPart(world.getBlockState(c)), "the controller is a pane whose panel faces out of the tank");
			check.accept(TankParts.controllerFor(world, pane) == t && TankParts.controllerFor(world, o.add(10, 2, 4)) == t, "any part of the tank finds its controller");
			world.setBlockState(pane, Blocks.AIR.getDefaultState());
			t.validate();
			check.accept(!world.getBlockState(edge).get(TankParts.FORMED), "a broken tank loosens its blocks");
		}
		clearBox(world, o.add(-1, -1, -1), o.add(10, 2, 4));
		tankRealms(world, o, check);

		// creative players get a throwaway item copy on entity use: the carrier must still keep the turtle
		var keeper = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		keeper.getInventory().clear();
		keeper.getAbilities().creativeMode = true;
		keeper.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER));
		TurtleEntity scooped = soft.spawn(world, o.getX(), o.getY() + 12, o.getZ());
		keeper.interact(scooped, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(scooped.isRemoved() && TurtleCarrierItem.turtle(keeper.getMainHandStack()) != null, "creative carrier keeps the scooped turtle");
		keeper.getAbilities().creativeMode = false;
		keeper.getInventory().clear();

		// the chain: tank -> small tube -> incubator -> small tube -> nursery -> large tube -> tank, else tide gate
		BlockPos ctl = buildTank(world, o, 4, 4);
		BlockPos incPos = o.add(-3, 0, 2), nurPos = o.add(-6, 0, 2), gatePos = o.add(2, 0, -2);
		world.setBlockState(o.add(-2, 0, 2), ModAutomation.SMALL_TUBE.getDefaultState());
		world.setBlockState(incPos, ModBlocks.INCUBATOR.getDefaultState());
		world.setBlockState(o.add(-4, 0, 2), ModAutomation.SMALL_TUBE.getDefaultState());
		// without its controller (four plain frames on top) the cube stays loose
		List<BlockPos> nurCube = NurseryBlock.cube(nurPos);
		for (int i = 7; i >= 0; i--) world.setBlockState(nurCube.get(i), ((i & 2) != 0 ? ModAutomation.NURSERY_FRAME : i < 2 ? ModAutomation.NURSERY_DRY : ModAutomation.NURSERY_WET).getDefaultState());
		check.accept(!world.getBlockState(nurPos).get(NurseryBlock.FORMED), "a nursery without a controller does not form");
		clearBox(world, nurPos, nurPos.add(1, 1, 1));
		buildNursery(world, nurPos);
		check.accept(NurseryBlock.cube(nurPos).stream().allMatch(p -> world.getBlockState(p).get(NurseryBlock.FORMED)), "floors, frames and a controller form a nursery");
		check.accept(world.getBlockEntity(nurPos) instanceof NurseryBlockEntity last && last.isMaster(), "the last-placed block knows it is formed");
		for (int z = -2; z <= 1; z++) world.setBlockState(o.add(-5, 0, z), ModAutomation.LARGE_TUBE.getDefaultState());
		for (int x = -4; x <= 1; x++) world.setBlockState(o.add(x, 0, -2), ModAutomation.LARGE_TUBE.getDefaultState());
		world.setBlockState(gatePos, ModAutomation.TIDE_GATE.getDefaultState());
		List<BlockPos> chain = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(o.add(-6, -1, -5), o.add(5, 2, 5))) if (world.getBlockEntity(p) != null) chain.add(p.toImmutable());

		if (world.getBlockEntity(ctl) instanceof TankBlockEntity tank && world.getBlockEntity(incPos) instanceof IncubatorBlockEntity inc
				&& world.getBlockEntity(nurPos) instanceof NurseryBlockEntity nursery && world.getBlockEntity(gatePos) instanceof TideGateBlockEntity gate) {
			tank.validate();
			check.accept(tank.shape() != null, "tank is valid: " + tank.status().getString());
			check.accept(world.getBlockState(o.add(-2, 0, 2)).get(TubeBlock.SIDES.get(net.minecraft.util.math.Direction.EAST)) == TubeBlock.Link.FLANGE, "a tube joins the tank's glass");
			check.accept(tank.priority(Cargo.of(kid)) == 0, "tank refuses babies");
			StoredTurtle parent = StoredTurtle.of(soft.genome(), false);
			tank.receive(Cargo.of(parent));
			tank.match(0, 1);
			check.accept(tank.pairs().isEmpty(), "one turtle cannot be matched");
			tank.receive(Cargo.of(parent));
			tank.match(0, 1);
			check.accept(tank.pairs().size() == 1 && !tank.breed(tank.pairs().get(0), r), "no seagrass, no breeding");
			tank.match(1, 1);
			check.accept(tank.pairs().isEmpty(), "clicking a matched turtle breaks up the pair");
			var keeper2 = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
			var gui = new MachineScreenHandler(ModScreens.TANK, 0, keeper2.getInventory(), MachineScreenHandler.TANK, ctl, tank, new net.minecraft.screen.ArrayPropertyDelegate(3));
			gui.onButtonClick(keeper2, MachineScreenHandler.pairButton(0, 1));
			check.accept(tank.pairs().size() == 1, "the GUI matches pairs");
			tank.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 2));
			// the timed path, not just the helper: a fed pair breeds on its own after BREED_TICKS
			for (int i = 0, n = tank.breedTicks(tank.pairs().get(0)); i < n; i++) tank.serverTick(world);
			check.accept(tank.getStack(0).isEmpty(), "a fed pair breeds on the timer");
			tank.clearPending();
			tank.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 2));
			check.accept(tank.breed(tank.pairs().get(0), r) && tank.getStack(0).isEmpty(), "a fed pair breeds and eats 2 seagrass");

			for (int i = 0; i < 200 && inc.clutchCount() == 0; i++) tickMachines(world, chain);
			check.accept(inc.clutchCount() == 1 && tank.pendingClutches() == 0, "clutch travels tank -> incubator");
			int eggs = inc.eggCount();
			for (int i = 0; i < IncubatorBlockEntity.BASE_HATCH_TICKS * 5 && nursery.babyCount() < eggs; i++) tickMachines(world, chain);
			check.accept(nursery.babyCount() == eggs, "hatchlings travel incubator -> nursery: " + nursery.babyCount() + "/" + eggs);
			check.accept(world.getEntitiesByClass(TurtleEntity.class, area, e -> true).isEmpty(), "piped turtles never become entities");
			nursery.setStack(NurseryBlockEntity.SLOT_FOOD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 64));
			NurseryBlockEntity head = nursery;
			int total = nursery.occupants().stream().mapToInt(StoredTurtle::age).sum();
			check.accept(head.feed(world) && nursery.occupants().stream().mapToInt(StoredTurtle::age).sum() > total + 1000, "a seagrass visibly pushes a hatchling along");
			// the real right-click, on a block that is not the master
			var feeder = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
			feeder.getInventory().clear();
			nursery.setStack(NurseryBlockEntity.SLOT_FOOD, net.minecraft.item.ItemStack.EMPTY);
			feeder.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 5));
			BlockPos clicked = nurPos.add(1, 1, 1);
			feeder.interactionManager.interactBlock(feeder, world, feeder.getMainHandStack(), net.minecraft.util.Hand.MAIN_HAND,
				new net.minecraft.util.hit.BlockHitResult(clicked.toCenterPos(), net.minecraft.util.math.Direction.UP, clicked, false));
			check.accept(nursery.getStack(NurseryBlockEntity.SLOT_FOOD).getCount() == 5, "right-click puts seagrass in the nursery");
			feeder.getInventory().clear();
			int room = tank.shape().capacity() - tank.turtles().size();
			int scutes = nursery.occupants().stream().mapToInt(t -> t.genome().dropMultiplier()).sum(); // a slot gene may have mutated
			for (int i = 0; i < 60000 && (nursery.babyCount() + nursery.grownCount() > 0 || i % 100 != 0); i++) tickMachines(world, chain);
			for (int i = 0; i < 200; i++) tickMachines(world, chain);
			check.accept(tank.turtles().size() == 2 + Math.min(room, eggs), "grown turtles go back to the tank while it has room: " + tank.turtles().size() + " eggs " + eggs);
			check.accept(nursery.count(net.minecraft.item.Items.TURTLE_SCUTE) == scutes, "scutes are kept in the nursery");
			check.accept(drops.getAsInt() == 0, "the chain drops nothing on the ground");

			// full tank -> the next adult goes to the gate
			while (tank.turtles().size() < tank.shape().capacity()) tank.receive(Cargo.of(parent));
			int before = gate.queued();
			nursery.receive(Cargo.of(parent.withAge(-2)));
			for (int i = 0; i < 300 && gate.queued() == before; i++) tickMachines(world, chain);
			check.accept(gate.queued() == before + 1, "with the tank full, adults go to the tide gate");

			check.accept(!gate.inWater(), "gate starts dry");
			for (int i = 0; i < TideGateBlockEntity.RELEASE_TICKS + 5; i++) gate.serverTick(world);
			check.accept(gate.queued() > 0, "a dry gate releases nothing");
			world.setBlockState(gatePos.north(), Blocks.WATER.getDefaultState());
			int queued = gate.queued(), pearls = gate.count(ModItems.PEARL), xp = gate.storedXp();
			for (int i = 0; i < TideGateBlockEntity.RELEASE_TICKS; i++) gate.serverTick(world);
			check.accept(gate.queued() == queued - 1 && gate.count(ModItems.PEARL) == pearls + 1 && gate.storedXp() == xp + 4,
				"one release per interval, pearl kept inside, XP stored");
			check.accept(drops.getAsInt() == 0, "gate drops nothing");
			check.accept(gate.priority(Cargo.of(kid.withAge(0))) == 0, "gate refuses tagged turtles");

			var full = new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER);
			TurtleCarrierItem.set(full, parent);
			check.accept(gate.canInsert(0, full, net.minecraft.util.math.Direction.UP) && !gate.canExtract(0, full, net.minecraft.util.math.Direction.DOWN), "hoppers feed full carriers in");
			check.accept(!gate.canInsert(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIRT), net.minecraft.util.math.Direction.UP), "gate takes no other items");
			queued = gate.queued();
			gate.setStack(0, full);
			gate.serverTick(world);
			check.accept(gate.queued() == queued + 1 && gate.getStack(0).isEmpty() && gate.getStack(2).isOf(ModItems.TURTLE_CARRIER) && gate.canExtract(2, gate.getStack(2), net.minecraft.util.math.Direction.DOWN), "gate empties a fed carrier");

			var loader = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
			loader.getInventory().clear();
			int had = inc.clutchCount();
			loader.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TURTLE_EGG, 6));
			loader.interactionManager.interactBlock(loader, world, loader.getMainHandStack(), net.minecraft.util.Hand.MAIN_HAND,
				new net.minecraft.util.hit.BlockHitResult(incPos.toCenterPos(), net.minecraft.util.math.Direction.UP, incPos, false));
			check.accept(inc.clutchCount() == had + 1 && loader.getMainHandStack().getCount() == 2, "turtle eggs go into the incubator by hand");
			loader.getInventory().clear();

			// furnace-style output: taking pearls pays the stored XP
			var taker = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
			taker.getInventory().clear();
			var handler = new MachineScreenHandler(ModScreens.TIDE_GATE, 0, taker.getInventory(), MachineScreenHandler.GATE, gatePos, gate, new net.minecraft.screen.ArrayPropertyDelegate(3));
			handler.quickMove(taker, TideGateBlockEntity.SLOT_PEARLS);
			check.accept(taker.getInventory().count(ModItems.PEARL) > 0 && gate.storedXp() == 0, "taking pearls from the gate collects its XP");
			taker.getInventory().clear();

			var nbt = tank.createNbt(world.getRegistryManager());
			TankBlockEntity copy = new TankBlockEntity(ctl, world.getBlockState(ctl));
			copy.read(nbt, world.getRegistryManager());
			check.accept(copy.turtles().equals(tank.turtles()), "tank contents save and load");

			tank.turtles().clear();
			gate.onBroken(world);
			nursery.receive(Cargo.of(kid));
			int loose = world.getEntitiesByClass(TurtleEntity.class, area, e -> true).size();
			world.setBlockState(nurPos.add(1, 1, 1), Blocks.AIR.getDefaultState());
			check.accept(!world.getBlockState(nurPos).get(NurseryBlock.FORMED) && world.getEntitiesByClass(TurtleEntity.class, area, e -> true).size() == loose + 1,
				"breaking one nursery block frees its turtles and loosens the rest");
			for (BlockPos p : chain) if (world.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
		} else {
			check.accept(false, "chain block entities exist");
		}
		clearBox(world, o.add(-6, -1, -5), o.add(5, 2, 5));
		sweep.run();

		// a hatchling with nowhere to go yet waits on the nursery side, never in the tube that brings eggs from the tank
		BlockPos flow = o.add(0, 8, 0);
		buildTank(world, flow, 4, 4);
		if (world.getBlockEntity(flow.add(-1, 1, 0)) instanceof TankBlockEntity t) t.validate();
		BlockPos eggTube = flow.add(-2, 0, 2), flowInc = flow.add(-3, 0, 2), babyTube = flow.add(-4, 0, 2);
		world.setBlockState(eggTube, ModAutomation.SMALL_TUBE.getDefaultState());
		world.setBlockState(flowInc, ModBlocks.INCUBATOR.getDefaultState());
		world.setBlockState(babyTube, ModAutomation.SMALL_TUBE.getDefaultState());
		buildNursery(world, flow.add(-6, 0, 2));
		if (world.getBlockEntity(flow.add(-6, 0, 2)) instanceof NurseryBlockEntity full
				&& world.getBlockEntity(eggTube) instanceof TubeBlockEntity eggs && world.getBlockEntity(babyTube) instanceof TubeBlockEntity babies) {
			StoredTurtle hatchling = StoredTurtle.of(Genetics.wild(TurtleTypes.RED, r), true);
			for (int i = 0; i < NurseryBlockEntity.CAPACITY; i++) full.receive(Cargo.of(hatchling));
			check.accept(Tubes.send(world, flowInc, Cargo.of(hatchling)) && babies.cargo() != null, "a hatchling waits in the tube to a full nursery");
			check.accept(!Tubes.send(world, flowInc, Cargo.of(hatchling)) && eggs.cargo() == null, "a hatchling never backs into the egg tube toward the tank");
			full.clear();
		} else {
			check.accept(false, "flow test machines exist");
		}
		clearBox(world, flow.add(-6, -1, -1), flow.add(4, 2, 4));
		sweep.run();

		saddleTest(world, o.add(0, 12, 0), r, check);
		behaviorTest(world, o.add(0, 12, 0), r, check);
		MinerCommands.selftest(world, o.add(0, 12, 0), check);
		FarmerCommands.selftest(world, o.add(0, 12, 0), check);
		CombatSelftest.run(world, o.add(0, 12, 0), check);
		packTest(world, o.add(0, 12, 0), check);
		storageTest(world, o.add(0, 12, 0), check);
		BarrelSelftest.run(world, o.add(0, 12, 0), check);
		duelTest(world, o.add(0, 12, 0), check);
		tamingToolsTest(world, o.add(0, 12, 0), Random.create(777), check); // own random: leaves the shared sequence (and the layouts the structure checks roll) as it was

		// grown turtles leave a nursery at once: on top without a tube, otherwise out of the open end of the tube
		BlockPos lone = o.add(6, 6, 6);
		buildNursery(world, lone);
		java.util.function.Supplier<List<TurtleEntity>> out = () -> world.getEntitiesByClass(TurtleEntity.class, area.expand(16), e -> e.isAlive());
		out.get().forEach(TurtleEntity::discard); // wild turtles near the beach would be counted as having come out
		if (world.getBlockEntity(lone) instanceof NurseryBlockEntity nursery) {
			StoredTurtle nearly = StoredTurtle.of(soft.genome(), false).withAge(-1);
			nursery.receive(Cargo.of(nearly));
			nursery.serverTick(world);
			check.accept(nursery.occupants().isEmpty() && out.get().size() == 1, "with no tube, a grown turtle pops out immediately");
			sweep.run();
			for (int i = 0; i < 8; i++) {
				nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.RAINBOW, r), false).withAge(-1)));
				nursery.serverTick(world);
			}
			long dyes = TurtleHooks.dropItems(TurtleTypes.RAINBOW).stream().filter(d -> nursery.count(d) > 0).count();
			check.accept(dyes > 1, "a nursery collects varied dyes from rainbow turtles, got " + dyes + " kind(s)");
			sweep.run();
			for (int i = 1; i <= 3; i++) world.setBlockState(lone.add(-i, 0, 0), ModAutomation.LARGE_TUBE.getDefaultState());
			world.setBlockState(lone.add(0, 0, -1), ModAutomation.LARGE_TUBE.getDefaultState());
			nursery.receive(Cargo.of(nearly));
			nursery.serverTick(world);
			var shortTube = (TubeBlockEntity) world.getBlockEntity(lone.add(0, 0, -1));
			check.accept(nursery.occupants().isEmpty() && shortTube.cargo() != null && out.get().isEmpty(), "with tubes, it takes the shortest one");
			for (int i = 0; i < TubeBlockEntity.TICKS_PER_BLOCK; i++) TubeBlockEntity.tick(world, shortTube.getPos(), shortTube.getCachedState(), shortTube);
			check.accept(out.get().size() == 1 && out.get().get(0).getBlockZ() == lone.getZ() - 2, "and comes out of the open end");
			sweep.run();
		} else {
			check.accept(false, "lone nursery exists");
		}
		clearBox(world, lone.add(-3, 0, -1), lone.add(1, 1, 1));
		sweep.run();
	}

	/** The climate tier: biome samples, lamp dye, in-place upgrades, and that none of it changes the world. */
	private static void climateTest(ServerWorld world, BlockPos o, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		var area = new net.minecraft.util.math.Box(o).expand(12);
		Runnable sweep = () -> {
			for (var e : world.getEntitiesByClass(net.minecraft.entity.Entity.class, area,
					e -> e instanceof net.minecraft.entity.ItemEntity || e instanceof TurtleEntity)) e.discard();
		};
		java.util.function.Function<net.minecraft.item.Item, Integer> dropped = item -> world
			.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> e.getStack().isOf(item))
			.stream().mapToInt(e -> e.getStack().getCount()).sum();
		sweep.run();

		for (String id : List.of("incubator_climate_kit", "nursery_climate_kit", "biome_sample")) {
			var key = net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.RECIPE, net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, id));
			check.accept(world.getServer().getRecipeManager().get(key).isPresent(), "recipe loads: " + id);
		}
		var unlock = world.getServer().getAdvancementLoader().get(net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, "unlock_recipes"));
		check.accept(unlock != null && unlock.value().rewards().recipes().stream().map(k -> k.getValue().getPath()).toList()
			.containsAll(List.of("incubator_climate_kit", "nursery_climate_kit", "biome_sample")), "climate recipes unlock");

		for (var e : Map.of("desert", ClimateFamily.SAND, "snowy_plains", ClimateFamily.SNOW, "nether_wastes", ClimateFamily.NETHER,
				"the_end", ClimateFamily.END, "plains", ClimateFamily.GRASS, "badlands", ClimateFamily.RED_SAND).entrySet()) {
			check.accept(Climate.family(world, net.minecraft.util.Identifier.ofVanilla(e.getKey())) == e.getValue(), "climate family of " + e.getKey());
		}
		check.accept(Climate.family(world, net.minecraft.util.Identifier.of("gone", "biome")) == ClimateFamily.NONE
			&& Climate.family(world, null) == ClimateFamily.NONE, "an unknown or missing biome looks basic");
		HabitatChecks.run(world, o.add(0, 20, 0), r, check);

		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		player.setSneaking(false);
		player.refreshPositionAndAngles(o.getX() + 0.5, o.getY() + 2, o.getZ() + 0.5, 0, 0);
		var hand = net.minecraft.util.Hand.MAIN_HAND;
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(ModItems.BIOME_SAMPLE, 3));
		player.getMainHandStack().use(world, player, hand);
		var here = world.getBiome(player.getBlockPos()).getKey().orElseThrow().getValue();
		var recorded = java.util.stream.IntStream.range(0, player.getInventory().size()).mapToObj(player.getInventory()::getStack)
			.filter(Climate::isSample).findFirst().orElse(net.minecraft.item.ItemStack.EMPTY);
		check.accept(here.equals(Climate.biomeOf(recorded)) && recorded.getCount() == 1
			&& player.getInventory().count(ModItems.BIOME_SAMPLE) == 3, "using one empty sample records the biome stood in");

		var desert = new net.minecraft.item.ItemStack(ModItems.BIOME_SAMPLE);
		desert.set(ModComponents.BIOME, net.minecraft.util.Identifier.ofVanilla("desert"));
		var nether = new net.minecraft.item.ItemStack(ModItems.BIOME_SAMPLE);
		nether.set(ModComponents.BIOME, net.minecraft.util.Identifier.ofVanilla("nether_wastes"));
		java.util.function.BiConsumer<BlockPos, net.minecraft.item.ItemStack> useOn = (pos, stack) -> {
			player.setStackInHand(hand, stack);
			player.interactionManager.interactBlock(player, world, player.getMainHandStack(), hand,
				new net.minecraft.util.hit.BlockHitResult(pos.toCenterPos(), net.minecraft.util.math.Direction.UP, pos, false));
		};
		var realBiome = world.getBiome(o).getKey();

		// incubator: upgrade in place, contents kept
		world.setBlockState(o, ModBlocks.INCUBATOR.getDefaultState());
		if (world.getBlockEntity(o) instanceof IncubatorBlockEntity inc) {
			inc.setStack(IncubatorBlockEntity.SLOT_TAGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG, 2));
			inc.addEggs(3, null, r);
			check.accept(!inc.isValid(IncubatorBlockEntity.SLOT_BIOME, desert) && inc.biome() == null, "a basic incubator takes no sample");
			player.getInventory().clear();
			useOn.accept(o, new net.minecraft.item.ItemStack(ModItems.INCUBATOR_CLIMATE_KIT, 2));
			check.accept(inc.isClimate() && world.getBlockEntity(o) == inc && inc.eggCount() == 3
				&& inc.getStack(IncubatorBlockEntity.SLOT_TAGS).getCount() == 2 && player.getMainHandStack().getCount() == 1, "the kit upgrades an incubator in place");
			useOn.accept(o, player.getMainHandStack());
			check.accept(player.getMainHandStack().getCount() == 1, "a second kit is not used up");
			player.getInventory().clear();
			useOn.accept(o, desert.copy());
			useOn.accept(o, new net.minecraft.item.ItemStack(net.minecraft.item.Items.RED_DYE));
			var look = world.getBlockState(o);
			check.accept(net.minecraft.util.Identifier.ofVanilla("desert").equals(inc.biome()) && look.get(Climate.SUBSTRATE) == ClimateFamily.SAND
				&& look.get(Climate.LIGHT) == 1 + net.minecraft.util.DyeColor.RED.getId() && look.get(IncubatorBlock.EGGS) == 1, "sample and dye change the incubator's inside");
			player.getInventory().clear();
			useOn.accept(o, nether.copy());
			check.accept(player.getInventory().count(ModItems.BIOME_SAMPLE) == 1 && world.getBlockState(o).get(Climate.SUBSTRATE) == ClimateFamily.NETHER,
				"a new sample swaps the old one back out");
			inc.setStack(IncubatorBlockEntity.SLOT_LAMP, net.minecraft.item.ItemStack.EMPTY);
			IncubatorBlockEntity.tick(world, o, world.getBlockState(o), inc);
			check.accept(world.getBlockState(o).get(Climate.LIGHT) == 0, "an empty lamp slot is warm white");
			check.accept(java.util.Arrays.stream(net.minecraft.util.math.Direction.values()).noneMatch(d -> inc.canExtract(IncubatorBlockEntity.SLOT_BIOME, nether, d)), "hoppers leave the sample alone");
			inc.setStack(IncubatorBlockEntity.SLOT_LAMP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.BLUE_DYE));
			var gui = new org.devines.cheloniculture.screen.IncubatorScreenHandler(0, player.getInventory(), inc, inc.propertyDelegate(), true);
			player.getInventory().clear();
			inc.setStack(IncubatorBlockEntity.SLOT_BIOME, net.minecraft.item.ItemStack.EMPTY);
			player.getInventory().setStack(9, desert.copy());
			gui.quickMove(player, gui.machineSlots());
			check.accept(Climate.isSample(inc.getStack(IncubatorBlockEntity.SLOT_BIOME)), "shift-click puts a sample in its slot");
			check.accept(world.getBiome(o).getKey().equals(realBiome), "the world's biome is never changed");
			sweep.run();
			world.setBlockState(o, Blocks.AIR.getDefaultState());
			check.accept(dropped.apply(ModItems.INCUBATOR_CLIMATE_KIT) == 1 && dropped.apply(ModItems.BIOME_SAMPLE) == 1
				&& dropped.apply(net.minecraft.item.Items.BLUE_DYE) == 1, "breaking a climate incubator returns kit, sample and dye");
		} else {
			check.accept(false, "climate incubator exists");
		}
		sweep.run();

		// nursery: one upgrade, sample and lamp for the whole cube, babies kept
		BlockPos n = o.add(4, 0, 0), corner = n.add(1, 1, 1);
		var nurseryBiome = world.getBiome(n).getKey(); // its own spot: o may sit across a biome border
		world.setBlockState(n, ModAutomation.NURSERY_DRY.getDefaultState());
		player.getInventory().clear();
		useOn.accept(n, new net.minecraft.item.ItemStack(ModItems.NURSERY_CLIMATE_KIT));
		check.accept(player.getMainHandStack().getCount() == 1 && !world.getBlockState(n).get(Climate.CLIMATE), "a loose nursery block cannot be upgraded");
		world.setBlockState(n, Blocks.AIR.getDefaultState());
		buildNursery(world, n);
		if (world.getBlockEntity(n) instanceof NurseryBlockEntity nursery) {
			StoredTurtle baby = StoredTurtle.of(Genetics.wild(TurtleTypes.RED, r), true);
			nursery.receive(Cargo.of(baby));
			check.accept(!nursery.isValid(NurseryBlockEntity.SLOT_BIOME, desert), "a basic nursery takes no sample");
			player.getInventory().clear();
			useOn.accept(corner, new net.minecraft.item.ItemStack(ModItems.NURSERY_CLIMATE_KIT));
			check.accept(NurseryBlock.cube(n).stream().allMatch(p -> world.getBlockState(p).get(Climate.CLIMATE) && world.getBlockState(p).get(NurseryBlock.FORMED))
				&& nursery.babyCount() == 1 && player.getMainHandStack().isEmpty(), "the kit upgrades the whole cube and keeps its babies");
			player.getInventory().clear();
			useOn.accept(corner, nether.copy());
			useOn.accept(corner, new net.minecraft.item.ItemStack(net.minecraft.item.Items.LIME_DYE));
			check.accept(NurseryBlock.cube(n).stream().allMatch(p -> world.getBlockState(p).get(Climate.SUBSTRATE) == ClimateFamily.NETHER
				&& world.getBlockState(p).get(Climate.LIGHT) == 1 + net.minecraft.util.DyeColor.LIME.getId()), "all eight blocks share the sample and lamp");
			check.accept(net.minecraft.util.Identifier.ofVanilla("nether_wastes").equals(((NurseryBlockEntity) world.getBlockEntity(corner)).master().biome()), "the cube has one biome");
			check.accept(!nursery.canExtract(NurseryBlockEntity.SLOT_BIOME, nether, net.minecraft.util.math.Direction.DOWN)
				&& !nursery.canExtract(NurseryBlockEntity.SLOT_LAMP, nether, net.minecraft.util.math.Direction.DOWN), "hoppers cannot take the sample or dye");
			int age = nursery.occupants().get(0).age();
			nursery.serverTick(world);
			check.accept(nursery.occupants().get(0).age() > age, "babies still grow in a climate nursery");
			var saved = net.minecraft.util.collection.DefaultedList.ofSize(NurseryBlockEntity.SIZE, net.minecraft.item.ItemStack.EMPTY);
			net.minecraft.inventory.Inventories.readNbt(nursery.createNbt(world.getRegistryManager()), saved, world.getRegistryManager());
			check.accept(net.minecraft.util.Identifier.ofVanilla("nether_wastes").equals(Climate.biomeOf(saved.get(NurseryBlockEntity.SLOT_BIOME))),
				"the sample saves with the nursery");
			check.accept(world.getBiome(n).getKey().equals(nurseryBiome), "the nursery leaves the world's biome alone");
			sweep.run();
			world.setBlockState(corner, Blocks.AIR.getDefaultState());
			check.accept(dropped.apply(ModItems.NURSERY_CLIMATE_KIT) == 1 && dropped.apply(ModItems.BIOME_SAMPLE) == 1
				&& dropped.apply(net.minecraft.item.Items.LIME_DYE) == 1, "breaking a climate nursery returns one kit, sample and dye");
			check.accept(NurseryBlock.cube(n).stream().allMatch(p -> !world.getBlockState(p).contains(Climate.CLIMATE) || !world.getBlockState(p).get(Climate.CLIMATE)),
				"loose blocks are basic again");
		} else {
			check.accept(false, "climate nursery exists");
		}
		player.getInventory().clear();
		clearBox(world, o.add(-1, -1, -1), o.add(7, 3, 3));
		sweep.run();
	}

	private static void saddleTest(ServerWorld world, BlockPos at, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		var here = net.minecraft.util.math.Vec3d.ofBottomCenter(at);
		player.refreshPositionAndAngles(here.x + 1, here.y, here.z, 0, 0);
		TurtleEntity mount = spawnTurtle(world, here, TurtleTypes.MOUNT, false, false);
		TurtleEntity plain = spawnTurtle(world, here, TurtleTypes.LARGE, false, false);
		TurtleEntity young = spawnTurtle(world, here, TurtleTypes.MOUNT, true, false);
		check.accept(mount.getControllingPassenger() == null && !((Saddleable) mount).isSaddled(), "a mount turtle starts bare");
		check.accept(!((Saddleable) plain).canBeSaddled() && !((Saddleable) young).canBeSaddled(), "only adult mount turtles take a saddle");

		check.accept(!((Saddleable) mount).canBeSaddled(), "an untamed mount takes no saddle");
		// riding it breaks it in: temper climbs with every throw until it gives in
		for (int i = 0; i < 40 && Loyalty.owner(mount) == null; i++) Loyalty.breakIn(mount, player);
		check.accept(player.getUuid().equals(Loyalty.owner(mount)), "breaking in tames a mount turtle");
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SADDLE));
		player.interact(plain, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(!Saddles.isSaddled(plain) && player.getMainHandStack().getCount() == 1, "other turtles refuse the saddle");
		player.interact(mount, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(Saddles.isSaddled(mount) && player.getMainHandStack().isEmpty(), "clicking with a saddle saddles a mount turtle");
		// a fake player cannot actually mount, so riding and steering are playtested; here the click must be taken
		check.accept(player.interact(mount, net.minecraft.util.Hand.MAIN_HAND).isAccepted(), "clicking a saddled mount turtle gets on");
		check.accept(!player.interact(plain, net.minecraft.util.Hand.MAIN_HAND).isAccepted(), "an empty-handed click on another turtle does nothing");
		check.accept(!TurtleHooks.isReleasable(mount), "a saddled turtle does not swim off");

		var screen = new SaddleScreenHandler(0, player.getInventory(), mount);
		check.accept(screen.getSlot(0).getStack().isOf(net.minecraft.item.Items.SADDLE), "the saddle screen shows the saddle");
		screen.quickMove(player, 0);
		check.accept(!Saddles.isSaddled(mount) && player.getInventory().count(net.minecraft.item.Items.SADDLE) == 1, "taking it from the screen unsaddles");

		var area = new net.minecraft.util.math.Box(at).expand(4);
		for (var e : world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true)) e.discard();
		Saddles.set(mount, true);
		mount.damage(world, world.getDamageSources().lightningBolt(), 1000f);
		var dropped = world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true);
		check.accept(dropped.size() == 1 && dropped.get(0).getStack().isOf(net.minecraft.item.Items.SADDLE), "a killed mount turtle returns only the saddle");
		dropped.forEach(net.minecraft.entity.Entity::discard);
		player.getInventory().clear();
		mount.discard();
		plain.discard();
		young.discard();
	}

	private static void packTest(ServerWorld world, BlockPos at, java.util.function.BiConsumer<Boolean, String> check) {
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		var here = net.minecraft.util.math.Vec3d.ofBottomCenter(at);
		player.refreshPositionAndAngles(here.x + 1, here.y, here.z, 0, 0);
		var area = new net.minecraft.util.math.Box(at).expand(4);
		Runnable sweep = () -> world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true).forEach(net.minecraft.entity.Entity::discard);
		java.util.function.Function<net.minecraft.item.Item, Integer> dropped = item -> world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area,
			e -> e.getStack().isOf(item)).stream().mapToInt(e -> e.getStack().getCount()).sum();
		var hand = net.minecraft.util.Hand.MAIN_HAND;
		sweep.run();

		TurtleEntity dog = spawnTurtle(world, here, TurtleTypes.MOUNT, false, false);
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(net.minecraft.item.Items.CHEST, 2));
		player.interact(dog, hand);
		check.accept(!Pack.has(dog) && player.getMainHandStack().getCount() == 2, "an untamed turtle takes no chest");
		Loyalty.tame(dog, player.getUuid());
		player.interact(dog, hand);
		player.interact(dog, hand);
		check.accept(Pack.has(dog) && player.getMainHandStack().getCount() == 1, "a tamed turtle takes exactly one chest");
		check.accept(!TurtleHooks.isReleasable(dog), "a chested turtle never swims off");
		var inv = Pack.view(dog);
		inv.setStack(3, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND, 7));
		check.accept(inv.canPlayerUse(player), "the owner can use the chest");

		// saved and loaded again, the contents come back
		var nbt = new net.minecraft.nbt.NbtCompound();
		dog.saveSelfNbt(nbt);
		dog.discard();
		check.accept(!inv.canPlayerUse(player), "an open chest closes when its turtle goes");
		TurtleEntity loaded = (TurtleEntity) EntityType.loadEntityWithPassengers(nbt, world, SpawnReason.LOAD, e -> e);
		world.spawnEntity(loaded);
		check.accept(Pack.has(loaded) && Pack.view(loaded).getStack(3).getCount() == 7
			&& Boolean.TRUE.equals(loaded.getAttached(ModAttachments.CHESTED)), "chest contents survive saving");

		// shears give back the chest and the contents, once
		var open = Pack.view(loaded);
		player.setSneaking(true);
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SHEARS));
		player.interact(loaded, hand);
		check.accept(!Pack.has(loaded) && !open.canPlayerUse(player) && open.isEmpty()
			&& dropped.apply(net.minecraft.item.Items.CHEST) == 1 && dropped.apply(net.minecraft.item.Items.DIAMOND) == 7, "shears spill the chest and its contents");
		player.setSneaking(false);
		sweep.run();

		// scooped into a carrier: everything stays behind, nothing rides along
		Pack.equip(loaded);
		Pack.view(loaded).setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND, 5));
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER));
		player.interact(loaded, hand);
		check.accept(loaded.isRemoved() && dropped.apply(net.minecraft.item.Items.CHEST) == 1 && dropped.apply(net.minecraft.item.Items.DIAMOND) == 5,
			"packing a chested turtle drops chest and contents once");
		sweep.run();

		TurtleEntity doomed = spawnTurtle(world, here, TurtleTypes.MOUNT, false, false);
		Loyalty.tame(doomed, player.getUuid());
		Pack.equip(doomed);
		Pack.view(doomed).setStack(26, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND, 3));
		doomed.damage(world, world.getDamageSources().lightningBolt(), 1000f);
		check.accept(dropped.apply(net.minecraft.item.Items.CHEST) == 1 && dropped.apply(net.minecraft.item.Items.DIAMOND) == 3
			&& world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true).size() == 2, "a killed turtle returns its chest and contents only");
		doomed.discard();
		sweep.run();

		TurtleEntity fighter = spawnTurtle(world, here, TurtleTypes.BARBARIAN, false, false);
		Loyalty.tame(fighter, player.getUuid());
		check.accept(!Pack.canEquip(fighter), "a fighting turtle takes no chest");
		fighter.discard();

		TurtleEntity missile = spawnTurtle(world, here, TurtleTypes.MISSILE, false, false);
		Loyalty.tame(missile, player.getUuid());
		check.accept(!Pack.canEquip(missile), "a missile turtle takes no chest");
		missile.discard();
		player.getInventory().clear();
	}

	/** Playtest notes on types: new recipes, sizes, multicolor drops. */
	private static void typesTreeTest(ServerWorld world, java.util.function.BiConsumer<Boolean, String> check) {
		Random r = Random.create(4242); // its own, so the shared one stays in step for later tests
		// Blu's recipes: chaos from missile x ancient, order from employed x resourceful
		expect(check, TurtleTypes.MISSILE, TurtleTypes.ANCIENT, Map.of(TurtleTypes.CHAOS, 0.5));
		expect(check, TurtleTypes.EMPLOYED, TurtleTypes.RESOURCEFUL, Map.of(TurtleTypes.ORDER, 0.5));
		// the additions diagram, and slime (dark_green is the diagram's Green Turtle)
		expect(check, TurtleTypes.WATER, TurtleTypes.DIRT, Map.of(TurtleTypes.CLAY, 0.25));
		expect(check, TurtleTypes.CLAY, TurtleTypes.HARD, Map.of(TurtleTypes.TERRACOTTA, 0.25));
		expect(check, TurtleTypes.TERRACOTTA, TurtleTypes.RAINBOW, Map.of(TurtleTypes.STAINED_TERRACOTTA, 0.05));
		expect(check, TurtleTypes.SAND, TurtleTypes.FIRE, Map.of(TurtleTypes.GLASS, 0.25));
		expect(check, TurtleTypes.GLASS, TurtleTypes.RAINBOW, Map.of(TurtleTypes.STAINED_GLASS, 0.05));
		expect(check, TurtleTypes.FUR, TurtleTypes.RAINBOW, Map.of(TurtleTypes.WOOL, 0.05));
		expect(check, TurtleTypes.MONSTER, TurtleTypes.FUR, Map.of(TurtleTypes.ARTHROPOD, 0.05));
		expect(check, TurtleTypes.MONSTER, TurtleTypes.DARK_GREEN, Map.of(TurtleTypes.SLIME, 0.05));
		expect(check, TurtleTypes.NEUTRAL, TurtleTypes.WOODEN, Map.of(TurtleTypes.STORAGE, 0.2));
		expect(check, TurtleTypes.STORAGE, TurtleTypes.INDUSTRIAL, Map.of(TurtleTypes.BARREL, 0.2));
		expect(check, TurtleTypes.STORAGE, TurtleTypes.LARGE, Map.of(TurtleTypes.LARGE_STORAGE, 0.1));
		expect(check, TurtleTypes.LARGE_STORAGE, TurtleTypes.LARGE, Map.of(TurtleTypes.WAREHOUSE, 0.01));
		expect(check, TurtleTypes.DIRT, TurtleTypes.FIRE, Map.of()); // terracotta's old pair
		for (var e : Map.of(TurtleTypes.CLAY, List.of("clay_ball"), TurtleTypes.TERRACOTTA, List.of("terracotta"), TurtleTypes.GLASS, List.of("glass"),
				TurtleTypes.ARTHROPOD, List.of("string", "spider_eye"), TurtleTypes.SLIME, List.of("slime_ball")).entrySet())
			check.accept(e.getKey().drops().equals(e.getValue().stream().map(net.minecraft.util.Identifier::ofVanilla).toList()), e.getKey().id() + " drops " + e.getKey().drops());
		expect(check, TurtleTypes.SMALL, TurtleTypes.NATURE, Map.of(TurtleTypes.FARMER, 0.05));
		for (TurtleType t : List.of(TurtleTypes.CHAOS, TurtleTypes.ORDER))
			check.accept(TurtleTypes.routes().stream().filter(x -> x.result() == t).count() == 1, t.id() + " has exactly one recipe");

		// sizes: employed and order smaller than a regular turtle, the world turtle gigantic
		check.accept(TurtleTypes.EMPLOYED.size() < 1 && TurtleTypes.ORDER.size() < 1, "employed and order turtles are smaller than a regular one");
		check.accept(TurtleTypes.WORLD.size() >= 5 && TurtleTypes.WORLD.size() > TurtleTypes.ANCIENT.size(), "the world turtle is the biggest");
		for (TurtleType t : List.of(TurtleTypes.EMPLOYED, TurtleTypes.ORDER, TurtleTypes.WORLD)) {
			TurtleEntity e = EntityType.TURTLE.create(world, SpawnReason.COMMAND);
			TurtleHooks.setGenome(e, Genetics.wild(t, r));
			e.calculateDimensions(); // a live turtle does this when its scale attribute changes
			check.accept(Math.abs(e.getWidth() - EntityType.TURTLE.getWidth() * t.size()) < 1e-3, t.id() + " hitbox scales with it: " + e.getWidth());
			e.discard();
		}

		// multicolor drops: like the rainbow's dyes, one turtle that drops any of the 16 colors (colored light narrows it on the climate side)
		for (TurtleType t : List.of(TurtleTypes.WOOL, TurtleTypes.STAINED_TERRACOTTA, TurtleTypes.STAINED_GLASS, TurtleTypes.RAINBOW)) {
			java.util.Set<net.minecraft.item.Item> seen = new java.util.HashSet<>();
			for (int i = 0; i < 400; i++) seen.add(TurtleHooks.dropItem(t, r));
			check.accept(TurtleHooks.dropItems(t).size() == 16 && seen.size() == 16, t.id() + " drops all 16 colors at random: " + seen.size());
			String suffix = t == TurtleTypes.RAINBOW ? "_dye" : t == TurtleTypes.STAINED_TERRACOTTA ? "_terracotta" : "_" + t.id();
			for (net.minecraft.util.DyeColor color : net.minecraft.util.DyeColor.values())
				check.accept(t.drops().contains(net.minecraft.util.Identifier.ofVanilla(color.asString() + suffix))
					&& org.devines.cheloniculture.climate.Production.options(t, org.devines.cheloniculture.climate.Conditions.of(null, color))
						.equals(List.of(net.minecraft.util.Identifier.ofVanilla(color.asString() + suffix))), t.id() + " can drop " + color.asString() + suffix + ", and does under that light");
		}
		// several things from one animal: any of them, whatever the light
		var white = org.devines.cheloniculture.climate.Conditions.of(null, net.minecraft.util.DyeColor.WHITE);
		for (var e : Map.of(TurtleTypes.FUR, List.of("leather", "white_wool", "rabbit_hide", "string", "phantom_membrane"),
				TurtleTypes.MEAT, List.of("beef", "porkchop", "mutton", "chicken", "rabbit", "cod", "salmon")).entrySet()) {
			for (String item : e.getValue()) check.accept(org.devines.cheloniculture.climate.Production.options(e.getKey(), white)
				.contains(net.minecraft.util.Identifier.ofVanilla(item)), e.getKey().id() + " can drop " + item);
		}
		check.accept(TurtleTypes.WORLD.size() >= 30 && TurtleHooks.scaleOf(TurtleTypes.WORLD) == TurtleTypes.WORLD.size(), "the world turtle is 30 times a turtle");
	}

	/** The storage turtle's 54-slot chest: sneak + empty hand, kept while full, spills on death and into a carrier. */
	private static void storageTest(ServerWorld world, BlockPos at, java.util.function.BiConsumer<Boolean, String> check) {
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		var here = net.minecraft.util.math.Vec3d.ofBottomCenter(at);
		player.refreshPositionAndAngles(here.x + 1, here.y, here.z, 0, 0);
		var area = new net.minecraft.util.math.Box(at).expand(4);
		Runnable sweep = () -> world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true).forEach(net.minecraft.entity.Entity::discard);
		java.util.function.Function<net.minecraft.item.Item, Integer> dropped = item -> world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area,
			e -> e.getStack().isOf(item)).stream().mapToInt(e -> e.getStack().getCount()).sum();
		var hand = net.minecraft.util.Hand.MAIN_HAND;
		sweep.run();

		TurtleEntity box = spawnTurtle(world, here, TurtleTypes.STORAGE, false, false);
		check.accept(org.devines.cheloniculture.behavior.Storage.view(box).size() == 54,
			"a storage turtle holds a double chest (54 slots)");
		player.setStackInHand(hand, net.minecraft.item.ItemStack.EMPTY);
		check.accept(!player.interact(box, hand).isAccepted(), "a plain click does not open the storage turtle");
		player.setSneaking(true);
		check.accept(player.interact(box, hand).isAccepted(), "sneak + empty hand opens the storage turtle");
		player.setSneaking(false);
		TurtleEntity other = spawnTurtle(world, here, TurtleTypes.WOODEN, false, false);
		player.setSneaking(true);
		check.accept(!player.interact(other, hand).isAccepted(), "other turtles have no built-in chest");
		player.setSneaking(false);
		other.discard();

		var inv = org.devines.cheloniculture.behavior.Storage.view(box);
		check.accept(TurtleHooks.isReleasable(box), "an empty storage turtle can be released");
		inv.setStack(53, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND, 4));
		check.accept(!TurtleHooks.isReleasable(box), "a storage turtle with items never swims off");

		var nbt = new net.minecraft.nbt.NbtCompound();
		box.saveSelfNbt(nbt);
		box.discard();
		check.accept(!inv.canPlayerUse(player), "an open storage chest closes when its turtle goes");
		TurtleEntity loaded = (TurtleEntity) EntityType.loadEntityWithPassengers(nbt, world, SpawnReason.LOAD, e -> e);
		world.spawnEntity(loaded);
		check.accept(org.devines.cheloniculture.behavior.Storage.view(loaded).getStack(53).getCount() == 4, "storage contents survive saving");

		loaded.damage(world, world.getDamageSources().lightningBolt(), 1000f);
		check.accept(dropped.apply(net.minecraft.item.Items.DIAMOND) == 4, "a killed storage turtle spills its contents");
		loaded.discard();
		sweep.run();

		// the bigger family: sizes, the last slot survives saving, spills on death, and pages in the screen
		for (var e : Map.of(TurtleTypes.LARGE_STORAGE, 2, TurtleTypes.WAREHOUSE, 6).entrySet()) {
			String name = e.getKey().id();
			int pages = e.getValue(), last = pages * 54 - 1;
			TurtleEntity big = spawnTurtle(world, here, e.getKey(), false, false);
			player.setSneaking(true);
			check.accept(player.interact(big, hand).isAccepted(), "sneak + empty hand opens the " + name + " turtle");
			player.setSneaking(false);
			var chest = org.devines.cheloniculture.behavior.Storage.view(big);
			check.accept(chest.size() == pages * 54, name + " holds " + pages * 54 + " slots, got " + chest.size());
			chest.setStack(last, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND, 7));
			if (pages > 1) {
				var screen = new org.devines.cheloniculture.screen.StorageScreenHandler(1, player.getInventory(), chest, pages);
				check.accept(Boolean.TRUE.equals(big.getAttached(ModAttachments.STORAGE_OPEN)), name + " lid opens");
				check.accept(!screen.getSlot(53).hasStack(), name + " opens on its first page");
				check.accept(!screen.onButtonClick(player, pages) && !screen.onButtonClick(player, -1) && screen.page() == 0, name + " has no page past its last");
				check.accept(screen.onButtonClick(player, pages - 1) && screen.getSlot(53).getStack().getCount() == 7, name + " last page shows its last slot");
				player.getInventory().setStack(9, new net.minecraft.item.ItemStack(net.minecraft.item.Items.EMERALD, 5));
				screen.quickMove(player, 54); // the player's first inventory slot
				check.accept(player.getInventory().getStack(9).isEmpty() && chest.getStack(last - 53).getCount() == 5, name + " shift-click stores on the page showing");
				screen.quickMove(player, 0);
				check.accept(chest.getStack(last - 53).isEmpty() && player.getInventory().count(net.minecraft.item.Items.EMERALD) == 5, name + " shift-click takes back out");
				screen.onClosed(player);
				check.accept(big.getAttached(ModAttachments.STORAGE_OPEN) == null, name + " lid shuts");
				player.getInventory().clear();
			}
			var saved = new net.minecraft.nbt.NbtCompound();
			big.saveSelfNbt(saved);
			big.discard();
			TurtleEntity back = (TurtleEntity) EntityType.loadEntityWithPassengers(saved, world, SpawnReason.LOAD, x -> x);
			world.spawnEntity(back);
			check.accept(org.devines.cheloniculture.behavior.Storage.view(back).getStack(last).getCount() == 7, name + " contents survive saving");
			check.accept(!TurtleHooks.isReleasable(back), name + " with items never swims off");
			back.damage(world, world.getDamageSources().lightningBolt(), 1000f);
			check.accept(dropped.apply(net.minecraft.item.Items.DIAMOND) == 7, "a killed " + name + " turtle spills its contents");
			back.discard();
			sweep.run();
		}

		TurtleEntity packed = spawnTurtle(world, here, TurtleTypes.STORAGE, false, false);
		org.devines.cheloniculture.behavior.Storage.view(packed).setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.EMERALD, 9));
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER));
		player.interact(packed, hand);
		check.accept(packed.isRemoved() && dropped.apply(net.minecraft.item.Items.EMERALD) == 9, "packing a storage turtle into a carrier spills its contents once");
		sweep.run();
		player.getInventory().clear();
	}

	private static void duelTest(ServerWorld world, BlockPos at, java.util.function.BiConsumer<Boolean, String> check) {
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		var hand = net.minecraft.util.Hand.MAIN_HAND;
		BlockPos arena = at.up(40);
		for (BlockPos p : BlockPos.iterate(arena.add(-6, -1, -6), arena.add(6, -1, 6))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		var here = net.minecraft.util.math.Vec3d.ofBottomCenter(arena);
		player.refreshPositionAndAngles(here.x, here.y, here.z + 2, 0, 0);
		TurtleEntity strong = spawnTurtle(world, here.add(-1.5, 0, 0), TurtleTypes.KNIGHT, false, false);
		TurtleEntity weak = spawnTurtle(world, here.add(1.5, 0, 0), TurtleTypes.DIRT, false, false);
		TurtleEntity tagged = spawnTurtle(world, here.add(0, 0, -2), TurtleTypes.DIRT, false, false);
		TurtleHooks.applyTag(tagged, "left", new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG));
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(ModItems.GOADING_ROD));

		player.interact(strong, hand);
		player.interact(tagged, hand);
		check.accept(!Duel.dueling(strong) && !Duel.dueling(tagged) && "tagged".equals(Duel.refusal(tagged, player)), "a tagged turtle cannot be goaded");
		check.accept(TurtleBrain.pickTarget(weak) == null, "one click starts nothing");
		player.interact(weak, hand);
		check.accept(TurtleBrain.pickTarget(strong) == weak && TurtleBrain.pickTarget(weak) == strong, "two clicks set two turtles on each other");
		check.accept(!tagged.damage(world, world.getDamageSources().mobAttack(strong), 4) && tagged.getHealth() == tagged.getMaxHealth(),
			"a fighter cannot hurt a bystander turtle");

		player.setSneaking(true);
		player.interact(weak, hand);
		check.accept(!Duel.dueling(strong) && !Duel.dueling(weak) && TurtleBrain.pickTarget(strong) == null, "sneak-clicking breaks up the fight");
		player.setSneaking(false);

		Duel.start(strong, weak);
		TurtleHooks.applyTag(weak, "right", new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG));
		check.accept(TurtleBrain.pickTarget(strong) == null && !Duel.dueling(weak), "tagging ends the fight");
		weak.removeAttached(ModAttachments.TAG_SIDE);

		// in blocks next to each other, but at the far sides of them: just out of reach
		TurtleEntity near = spawnTurtle(world, here.add(2.47, 0, 4.78), TurtleTypes.KNIGHT, false, false), still = spawnTurtle(world, here.add(0.5, 0, 5.31), TurtleTypes.DIRT, false, false);
		still.setAiDisabled(true);
		Duel.start(near, still);
		for (int i = 0; i < 100 && still.getHealth() == still.getMaxHealth(); i++) { near.age++; near.tick(); }
		check.accept(still.getHealth() < still.getMaxHealth(), "a turtle walks up to a rival that stands still just out of reach: " + near.getPos() + ", " + still.getPos());
		near.discard();
		still.discard();

		var area = new net.minecraft.util.math.Box(arena).expand(8);
		world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true).forEach(net.minecraft.entity.Entity::discard);
		Duel.start(strong, weak);
		for (int i = 0; i < 1200 && strong.isAlive() && weak.isAlive(); i++) {
			for (TurtleEntity t : List.of(strong, weak)) if (t.isAlive()) {
				t.age++;
				t.tick();
			}
		}
		check.accept(strong.isAlive() && !weak.isAlive(), "the stronger turtle wins to the death: " + strong.getHealth() + " vs " + weak.getHealth());
		check.accept(TurtleBrain.pickTarget(strong) == null && !Duel.dueling(strong), "the winner calms down");
		check.accept(world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> true).isEmpty(), "the loser drops nothing");

		strong.discard();
		weak.discard();
		tagged.discard();

		// every type can be goaded
		for (TurtleType type : TurtleTypes.all()) {
			TurtleEntity any = spawnTurtle(world, here, type, false, false);
			String refusal = Duel.refusal(any, player);
			check.accept(refusal == null, "a " + type.id() + " turtle can be goaded, not refused as " + refusal);
			any.discard();
		}
		// a passive turtle is a target that never hits back
		TurtleEntity calm = spawnTurtle(world, here.add(1.5, 0, 0), TurtleTypes.DIRT, false, false), calm2 = spawnTurtle(world, here.add(0, 0, -2), TurtleTypes.DIRT, false, false);
		TurtleEntity brute = spawnTurtle(world, here.add(-1.5, 0, 0), TurtleTypes.KNIGHT, false, false);
		TurtleHooks.setGenome(calm, plainGenome(Trait.PASSIVE));
		TurtleHooks.setGenome(calm2, plainGenome(Trait.PASSIVE));
		TurtleHooks.setGenome(brute, Genetics.wild(TurtleTypes.KNIGHT, world.getRandom()));
		player.interact(brute, hand);
		player.interact(calm, hand);
		check.accept(TurtleBrain.pickTarget(brute) == calm && TurtleBrain.pickTarget(calm) == null, "a goaded passive turtle is attacked but does not attack");
		Duel.stop(brute);
		player.interact(calm, hand);
		player.interact(calm2, hand);
		check.accept(!Duel.dueling(calm) && !Duel.dueling(calm2), "two passive turtles make no fight");
		player.setSneaking(true);
		player.interact(calm, hand); // forget the pick
		player.setSneaking(false);
		// a missile blows up its rival, not the turtle next to it
		TurtleEntity missile = spawnTurtle(world, here.add(-3, 0, 0), TurtleTypes.MISSILE, false, false);
		player.interact(missile, hand);
		player.interact(calm, hand);
		check.accept(TurtleBrain.pickTarget(missile) == calm, "a goaded missile turtle goes for its rival");
		boolean griefing = world.getGameRules().getBoolean(net.minecraft.world.GameRules.DO_MOB_GRIEFING);
		world.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_GRIEFING).set(false, world.getServer());
		calm2.refreshPositionAndAngles(calm.getX(), calm.getY(), calm.getZ() - 1.5, 0, 0);
		brute.discard();
		for (int i = 0; i < 200 && missile.isAlive(); i++) {
			missile.age++;
			missile.tick();
		}
		check.accept(!missile.isAlive() && calm.getHealth() < calm.getMaxHealth(), "it explodes and hurts its rival: " + calm.getHealth());
		check.accept(calm2.getHealth() == calm2.getMaxHealth(), "a duel's blast spares other turtles");
		calm.discard();
		calm2.discard();
		missile.discard();
		// the World turtle's middle is 18 blocks from its edge
		TurtleEntity giant = spawnTurtle(world, here, TurtleTypes.WORLD, false, false);
		giant.setNoGravity(true);
		giant.calculateDimensions();
		TurtleEntity david = spawnTurtle(world, here.add(22, 0, 0), TurtleTypes.KNIGHT, false, false);
		david.setNoGravity(true);
		player.interact(giant, hand);
		player.interact(david, hand);
		check.accept(TurtleBrain.pickTarget(giant) == david && TurtleBrain.pickTarget(david) == giant, "the World turtle can be goaded from beside it: gap " + org.devines.cheloniculture.behavior.Combat.gap(giant, david));
		giant.discard();
		david.refreshPositionAndAngles(here.x, here.y, here.z, 0, 0);
		TurtleEntity bomb = spawnTurtle(world, here.add(-20, 0, 0), TurtleTypes.MISSILE, false, false);
		giant = spawnTurtle(world, here, TurtleTypes.WORLD, false, false);
		giant.calculateDimensions();
		Duel.start(bomb, giant);
		for (int i = 0; i < 300 && bomb.isAlive(); i++) {
			bomb.age++;
			bomb.tick();
		}
		check.accept(!bomb.isAlive() && giant.getHealth() < giant.getMaxHealth(), "a missile turtle's blast reaches a World turtle: " + giant.getHealth() + "/" + giant.getMaxHealth());
		check.accept(giant.getMaxHealth() >= 300, "the World turtle is very hard to kill: " + giant.getMaxHealth());
		world.getGameRules().get(net.minecraft.world.GameRules.DO_MOB_GRIEFING).set(griefing, world.getServer());
		giant.discard();
		bomb.discard();
		david.discard();
		clearBox(world, arena.add(-6, -1, -6), arena.add(6, 3, 6));
		player.getInventory().clear();
	}

	/** Leads on every type, the egg net, the gene editor, the plain vanilla baseline, and turtle types in death messages. */
	private static void tamingToolsTest(ServerWorld world, BlockPos at, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		var here = net.minecraft.util.math.Vec3d.ofBottomCenter(at);
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		player.refreshPositionAndAngles(here.x + 1, here.y, here.z, 0, 0);

		// every type takes a lead, the plain vanilla turtle included
		for (TurtleType type : TurtleTypes.all()) {
			TurtleEntity t = spawnTurtle(world, here, type, false, false);
			if (t == null) { check.accept(false, "spawn " + type.id()); continue; }
			if (org.devines.cheloniculture.behavior.Miner.isWorker(t)) { // a switched-on miner or farmer refuses a lead; switched off it takes one
				check.accept(!t.canLeashAttachTo(), "a switched-on " + type.id() + " turtle takes no lead");
				org.devines.cheloniculture.behavior.Miner.state(t).on = false;
			}
			boolean could = t.canLeashAttachTo();
			t.attachLeash(player, true);
			check.accept(could && t.isLeashed() && t.getLeashHolder() == player, "a lead goes on a " + type.id() + " turtle");
			t.detachLeashWithoutDrop();
			t.discard();
		}

		// the baseline type is the plain vanilla turtle: named "Turtle", spawned from vanilla's spawn egg
		check.accept(ModItems.SPAWN_EGGS.get(TurtleTypes.GREEN) == net.minecraft.item.Items.TURTLE_SPAWN_EGG, "green's spawn egg is the vanilla turtle spawn egg");
		net.minecraft.item.Item legacyEgg = net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, "green_turtle_spawn_egg"));
		player.getInventory().setStack(0, new net.minecraft.item.ItemStack(legacyEgg, 3));
		player.getInventory().getStack(0).inventoryTick(world, player, 0, false);
		check.accept(player.getInventory().getStack(0).isOf(net.minecraft.item.Items.TURTLE_SPAWN_EGG) && player.getInventory().getStack(0).getCount() == 3,
			"an old green spawn egg turns into the vanilla one");
		player.getInventory().clear();

		// death messages name the turtle's type
		TurtleEntity creeper = spawnTurtle(world, here, TurtleTypes.CREEPER, false, false), knight = spawnTurtle(world, here, TurtleTypes.KNIGHT, false, false);
		String blown = world.getDamageSources().explosion(creeper, creeper).getDeathMessage(player).getString();
		check.accept(blown.contains("blown up") && blown.contains(Text.translatable(TurtleTypes.CREEPER.langKey()).getString()), "death message names a creeper turtle: " + blown);
		String slain = world.getDamageSources().mobAttack(knight).getDeathMessage(player).getString();
		check.accept(slain.contains(Text.translatable(TurtleTypes.KNIGHT.langKey()).getString()), "death message names a knight turtle: " + slain);
		TurtleEntity plainOne = spawnTurtle(world, here, TurtleTypes.GREEN, false, false);
		check.accept(plainOne.getName().getContent() instanceof net.minecraft.text.TranslatableTextContent tc && tc.getKey().equals(TurtleTypes.GREEN.langKey()),
			"a plain turtle is called by the baseline type");
		creeper.setCustomName(Text.literal("Boom"));
		check.accept(creeper.getName().getString().equals("Boom"), "a named turtle keeps its name");
		for (TurtleEntity t : List.of(creeper, knight, plainOne)) t.discard();

		// the egg net scoops a laid clutch up whole, genomes intact, and a plain egg as plain eggs
		BlockPos nest = at.up(2);
		world.setBlockState(nest.down(), Blocks.SAND.getDefaultState());
		world.setBlockState(nest, Blocks.TURTLE_EGG.getDefaultState().with(net.minecraft.block.TurtleEggBlock.EGGS, 3));
		Genome mom = Genetics.wild(TurtleTypes.RED, r), dad = Genetics.wild(TurtleTypes.BLUE, r);
		TurtleHooks.recordClutch(world, nest, mom, dad);
		net.minecraft.item.ItemStack eggNet = new net.minecraft.item.ItemStack(ModItems.EGG_NET);
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, eggNet);
		var hit = new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(nest), net.minecraft.util.math.Direction.UP, nest, false);
		eggNet.useOnBlock(new net.minecraft.item.ItemUsageContext(player, net.minecraft.util.Hand.MAIN_HAND, hit));
		net.minecraft.item.ItemStack got = net.minecraft.item.ItemStack.EMPTY;
		for (int i = 0; i < player.getInventory().size(); i++) if (player.getInventory().getStack(i).isOf(net.minecraft.item.Items.TURTLE_EGG)) got = player.getInventory().getStack(i);
		var parents = org.devines.cheloniculture.world.NestEggs.parentsOf(got);
		check.accept(world.getBlockState(nest).isAir() && got.getCount() == 3, "the egg net picks up all 3 eggs unbroken");
		check.accept(parents != null && parents.mother().equals(mom) && parents.father().equals(dad), "netted eggs keep their parents' genomes");
		check.accept(TurtleHooks.findClutch(world, nest) == null, "the netted clutch leaves no record behind");
		check.accept(eggNet.getDamage() == 1 && eggNet.isDamageable(), "the egg net wears by one per scoop");
		// placed back down it is the same clutch again
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, got.copyWithCount(1));
		player.getMainHandStack().useOnBlock(new net.minecraft.item.ItemUsageContext(player, net.minecraft.util.Hand.MAIN_HAND,
			new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(nest.down()), net.minecraft.util.math.Direction.UP, nest.down(), false)));
		var back = TurtleHooks.findClutch(world, nest);
		check.accept(world.getBlockState(nest).isOf(Blocks.TURTLE_EGG) && back != null && back.mother().equals(mom), "a netted egg placed again hatches the same clutch");
		player.getInventory().clear();
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(ModItems.EGG_NET));
		world.setBlockState(nest, Blocks.TURTLE_EGG.getDefaultState());
		TurtleHooks.forgetClutch(world, nest);
		player.getMainHandStack().useOnBlock(new net.minecraft.item.ItemUsageContext(player, net.minecraft.util.Hand.MAIN_HAND, hit));
		net.minecraft.item.ItemStack plainEgg = net.minecraft.item.ItemStack.EMPTY;
		for (int i = 0; i < player.getInventory().size(); i++) if (player.getInventory().getStack(i).isOf(net.minecraft.item.Items.TURTLE_EGG)) plainEgg = player.getInventory().getStack(i);
		check.accept(plainEgg.getCount() == 1 && org.devines.cheloniculture.world.NestEggs.parentsOf(plainEgg) == null, "a plain wild egg nets as a plain egg");
		world.setBlockState(nest.down(), Blocks.AIR.getDefaultState());
		player.getInventory().clear();

		// the gene editor: only creative ops get edits applied, and an edit stays within the rules
		check.accept(!org.devines.cheloniculture.item.GeneEdit.allowed(player), "a survival non-op cannot use the gene editor");
		TurtleEntity subject = spawnTurtle(world, here, TurtleTypes.RED, false, false);
		Genome before = TurtleHooks.genomeOf(subject);
		Map<String, Float> wild = new java.util.LinkedHashMap<>(before.values());
		wild.put(Gene.SPEED.id(), 99f);
		wild.put(Gene.HEALTH.id(), 7f);
		Genome asked = new Genome(TurtleTypes.WORLD.id(), java.util.Arrays.stream(Trait.values()).map(Trait::id).toList(), wild, !before.bred());
		Genome edited = org.devines.cheloniculture.item.GeneEdit.set(subject, asked);
		check.accept(TurtleHooks.genomeOf(subject) == edited && edited.base(Gene.HEALTH) == 7f && edited.base(Gene.SPEED) == Gene.MAX_LEVEL,
			"the gene editor sets values, clamped to 0..10");
		check.accept(edited.traits().size() == Trait.MAX_SLOTS && edited.type().equals("red") && edited.bred() == before.bred(),
			"the gene editor fills at most 5 slots and leaves type and origin alone");
		check.accept(org.devines.cheloniculture.item.GeneEdit.set(subject, edited.withTraits(List.of())).traits().isEmpty(), "the gene editor clears slots");
		check.accept(world.getServer().getRecipeManager().get(net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.RECIPE,
			net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, "egg_net"))).isPresent(), "the egg net has a recipe");
		subject.discard();
	}

	private static void behaviorTest(ServerWorld world, BlockPos at, Random r, java.util.function.BiConsumer<Boolean, String> check) {
		for (String recipe : List.of("lava_bucket", "water_bucket", "wither_skeleton_skull", "blaze_rod", "ender_pearl")) {
			var key = net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.RECIPE, net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, recipe));
			check.accept(world.getServer().getRecipeManager().get(key).isPresent(), "recipe " + recipe + " loads");
		}
		for (TurtleType t : List.of(TurtleTypes.HOSTILE, TurtleTypes.MONSTER, TurtleTypes.UNDEAD, TurtleTypes.GUARDIAN, TurtleTypes.WITHER,
				TurtleTypes.BLAZING, TurtleTypes.CRYING, TurtleTypes.CREEPER, TurtleTypes.ARTHROPOD)) check.accept(Roles.hostile(t) && !Roles.tameable(t), t.id() + " is hostile");
		check.accept(!Roles.hostile(TurtleTypes.ENDER) && !Roles.hostile(TurtleTypes.GREEN), "other turtles are not hostile");
		for (String frame : List.of("lava", "fire", "water")) for (int i = 0; i < 8; i++) {
			check.accept(Cheloniculture.class.getResource("/assets/cheloniculture/textures/entity/turtle/" + frame + "_f" + i + ".png") != null, "frame " + frame + i);
		}

		var here = net.minecraft.util.math.Vec3d.ofBottomCenter(at);
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		player.refreshPositionAndAngles(here.x + 1, here.y, here.z, 0, 0);

		// kelp tames a fighter (1 in KELP_TO_TAME each), never a plain turtle
		TurtleEntity dog = spawnTurtle(world, here, TurtleTypes.BARBARIAN, false, false), plain = spawnTurtle(world, here, TurtleTypes.DIRT, false, false);
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.KELP, 64));
		player.interact(plain, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(Loyalty.owner(plain) == null && player.getMainHandStack().getCount() == 64, "plain turtles ignore kelp");
		// on average it takes KELP_TO_TAME kelp (low odds, kelp is cheap), but not a fixed count
		int fedTotal = 0, rounds = 1000, fewest = Integer.MAX_VALUE, most = 0;
		for (int round = 0; round < rounds; round++) {
			dog.removeAttached(org.devines.cheloniculture.ModAttachments.OWNER);
			int fed = 0;
			while (Loyalty.owner(dog) == null && fed < 1000) {
				player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.KELP, 64));
				player.interact(dog, net.minecraft.util.Hand.MAIN_HAND);
				fed++;
			}
			fedTotal += fed;
			fewest = Math.min(fewest, fed);
			most = Math.max(most, fed);
		}
		double mean = fedTotal / (double) rounds;
		check.accept(mean > Loyalty.KELP_TO_TAME * 0.7 && mean < Loyalty.KELP_TO_TAME * 1.3 && Loyalty.KELP_TO_TAME >= 8,
			"taming takes about " + Loyalty.KELP_TO_TAME + " kelp on average: " + mean);
		check.accept(fewest < most, "taming is a roll, not a fixed count: " + fewest + ".." + most);
		check.accept(player.getMainHandStack().getCount() == 63, "each try eats one kelp");
		check.accept(player.getUuid().equals(Loyalty.owner(dog)) && !TurtleHooks.isReleasable(dog), "kelp tames a barbarian, and it stays");
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, net.minecraft.item.ItemStack.EMPTY);
		player.interact(dog, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(Loyalty.sitting(dog), "an empty hand tells a tamed turtle to stay");
		check.accept(TurtleBrain.pickTarget(plain) == null && TurtleBrain.pickTarget(dog) == null, "nothing picks a fight unprovoked");

		TurtleEntity ender = spawnTurtle(world, here, TurtleTypes.ENDER, false, false);
		var pig = EntityType.PIG.create(world, SpawnReason.COMMAND);
		pig.refreshPositionAndAngles(here.x + 1, here.y, here.z, 0, 0);
		world.spawnEntity(pig);
		check.accept(TurtleBrain.pickTarget(ender) == null, "an ender turtle starts harmless");
		// on a real floor: hit it, then let it tick; it must teleport and still come back to fight (not just panic)
		BlockPos arena = at.up(40);
		for (BlockPos p : BlockPos.iterate(arena.add(-9, -5, -9), arena.add(9, -1, 9))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		ender.refreshPositionAndAngles(arena.getX() + 0.5, arena.getY(), arena.getZ() + 0.5, 0, 0);
		pig.refreshPositionAndAngles(arena.getX() + 2.5, arena.getY(), arena.getZ() + 0.5, 0, 0);
		var was = ender.getPos();
		ender.damage(world, world.getDamageSources().mobAttack(pig), 1);
		check.accept(ender.getPos().squaredDistanceTo(was) > 0.01, "a hit ender turtle teleports");
		check.accept(TurtleBrain.pickTarget(ender) == pig, "a hit ender turtle turns on its attacker");
		for (int i = 0; i < 200 && pig.getHealth() == pig.getMaxHealth(); i++) {
			ender.age++;
			ender.tick();
		}
		check.accept(pig.getHealth() < pig.getMaxHealth(), "it reaches its attacker and bites back, ending " + ender.distanceTo(pig) + " away");
		// shot at, it is gone before the arrow lands
		ender.setHealth(ender.getMaxHealth());
		ender.timeUntilRegen = 0;
		was = ender.getPos();
		var arrow = new net.minecraft.entity.projectile.ArrowEntity(EntityType.ARROW, world);
		check.accept(!ender.damage(world, world.getDamageSources().arrow(arrow, pig), 5) && ender.getHealth() == ender.getMaxHealth(), "arrows never hurt an ender turtle");
		check.accept(ender.getPos().squaredDistanceTo(was) > 0.01, "it teleports away from an arrow");
		clearBox(world, arena.add(-9, -5, -9), arena.add(9, 3, 9));
		ender.discard();
		pig.discard();

		TurtleEntity pegasus = spawnTurtle(world, here, TurtleTypes.PEGASUS, false, false);
		Loyalty.tame(pegasus, player.getUuid());
		check.accept(((Saddleable) pegasus).canBeSaddled(), "a tamed pegasus takes a saddle");
		dog.discard();
		plain.discard();
		pegasus.discard();

		int slower = Integer.MAX_VALUE;
		for (var pickaxe : List.of(net.minecraft.item.Items.WOODEN_PICKAXE, net.minecraft.item.Items.STONE_PICKAXE, net.minecraft.item.Items.IRON_PICKAXE,
				net.minecraft.item.Items.DIAMOND_PICKAXE, net.minecraft.item.Items.NETHERITE_PICKAXE, net.minecraft.item.Items.GOLDEN_PICKAXE)) {
			int ticks = Miner.digTicks(world, new net.minecraft.item.ItemStack(pickaxe), 1.5f);
			check.accept(ticks < slower, "each better pickaxe digs faster: " + pickaxe + " " + ticks);
			slower = ticks;
		}
		check.accept(Cheloniculture.class.getResource("/assets/cheloniculture/textures/gui/sprites/container/slot/chest.png") != null, "chest slot outline");

		// the snake path only ever moves one block at a time
		for (int[] size : new int[][] {{1, 1, 3}, {3, 4, 3}, {4, 3, 2}, {2, 2, 4}}) {
			for (int i = 1; i < size[0] * size[1] * size[2]; i++) {
				var a = Miner.cell(i - 1, size[0], size[1]);
				var b = Miner.cell(i, size[0], size[1]);
				check.accept(Math.abs(a.getX() - b.getX()) + Math.abs(a.getY() - b.getY()) + Math.abs(a.getZ() - b.getZ()) == 1, "quarry path step " + i);
			}
		}

		// a quarry in the sky: dig a 3x3x2 box of stone into a chest behind the turtle
		BlockPos home = at.up(20);
		clearBox(world, home.add(-3, -4, -3), home.add(3, 2, 5));
		for (BlockPos p : BlockPos.iterate(home.add(-2, -1, 0), home.add(0, 0, 2))) world.setBlockState(p, p.equals(home) ? Blocks.AIR.getDefaultState() : Blocks.STONE.getDefaultState());
		world.setBlockState(home.north(), Blocks.CHEST.getDefaultState());
		TurtleEntity miner = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(home), TurtleTypes.MINING, false, false);
		miner.refreshPositionAndAngles(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0); // facing +z
		Miner.press(miner, Miner.START);
		var state = Miner.state(miner);
		state.items.set(MinerState.FUEL_SLOT, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DRIED_KELP_BLOCK, 64));
		check.accept(state.status == Miner.NO_PICKAXE, "no quarrying without a pickaxe");
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_PICKAXE));
		player.interact(miner, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(Miner.equipped(miner) && player.getMainHandStack().isEmpty(), "clicking with a pickaxe equips it");
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.CHEST, 2));
		player.interact(miner, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(Miner.state(miner).chested() && player.getMainHandStack().getCount() == 1, "clicking with a chest loads one onto it");
		Miner.state(miner).items.set(MinerState.CHEST_SLOT, net.minecraft.item.ItemStack.EMPTY);
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, net.minecraft.item.ItemStack.EMPTY);
		check.accept(state.depth == 0, "quarry depth is unlimited by default");
		state.depth = 2;
		Miner.press(miner, Miner.START);
		int turns = 0, wrong = 0;
		for (int i = 0; i < 2000 && state.phase != MinerState.IDLE; i++) {
			BlockPos before = miner.getBlockPos();
			Miner.work(miner, world, state, 4);
			BlockPos moved = miner.getBlockPos().subtract(before);
			// the last step home also resets the facing, so it is checked separately
			if ((moved.getX() != 0 || moved.getZ() != 0) && state.phase != MinerState.IDLE) {
				turns++;
				var way = net.minecraft.util.math.Direction.getFacing(moved.getX(), 0, moved.getZ());
				if (Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(miner.getYaw() - way.getPositiveHorizontalDegrees())) > 0.01) wrong++;
			}
		}
		check.accept(turns > 0 && wrong == 0, "a quarrying turtle faces the way it moves: " + wrong + " of " + turns + " wrong");
		check.accept(Miner.heading(state).getHorizontalQuarterTurns() == state.facing, "and faces its starting way once home");
		check.accept(state.status == Miner.DONE && miner.getBlockPos().equals(home), "quarry finishes back where it started: " + state.status + " " + miner.getBlockPos());
		int left = 0;
		for (BlockPos p : BlockPos.iterate(home.add(-2, -1, 0), home.add(0, 0, 2))) if (!world.getBlockState(p).isAir()) left++;
		int got = world.getBlockEntity(home.north()) instanceof net.minecraft.block.entity.ChestBlockEntity chest ? chest.count(net.minecraft.item.Items.COBBLESTONE) : -1;
		check.accept(left == 0 && got == 17, "quarry clears its box into the chest: " + left + " left, " + got + " cobblestone");
		miner.setYaw(137);
		Miner.tick(miner, world);
		check.accept(Math.abs(miner.getYaw() - Miner.heading(state).getPositiveHorizontalDegrees()) < 0.01 && miner.isAiDisabled(), "a mining turtle holds its facing");
		Miner.press(miner, Miner.UP);
		check.accept(miner.getBlockPos().equals(home.up()), "the screen buttons move it a block");
		// it goes around what it will not break
		for (BlockPos p : BlockPos.iterate(home.add(-2, -1, 0), home.add(0, 0, 2))) world.setBlockState(p, p.equals(home) ? Blocks.AIR.getDefaultState() : Blocks.STONE.getDefaultState());
		BlockPos bedrock = home.add(0, 0, 2), barrel = home.add(-1, -1, 2);
		world.setBlockState(bedrock, Blocks.BEDROCK.getDefaultState());
		world.setBlockState(barrel, Blocks.BARREL.getDefaultState());
		miner.refreshPositionAndAngles(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
		state.items.set(MinerState.CHEST_SLOT, new net.minecraft.item.ItemStack(net.minecraft.item.Items.CHEST));
		Miner.press(miner, Miner.START);
		for (int i = 0; i < 2000 && state.phase != MinerState.IDLE; i++) Miner.work(miner, world, state, 4);
		check.accept(state.status == Miner.SKIPPED && miner.getBlockPos().equals(home) && state.emptied() && state.chested(),
			"a quarry with obstacles finishes, comes home and unloads: " + state.status + " " + miner.getBlockPos());
		int remaining = 0;
		for (BlockPos p : BlockPos.iterate(home.add(-2, -1, 0), home.add(0, 0, 2))) if (!world.getBlockState(p).isAir()) remaining++;
		check.accept(remaining == 2 && world.getBlockState(bedrock).isOf(Blocks.BEDROCK) && world.getBlockState(barrel).isOf(Blocks.BARREL),
			"only the bedrock and the barrel are left: " + remaining);
		// ore beyond the pickaxe's tier is just another obstacle: left alone, with the rest dug around it
		for (BlockPos p : BlockPos.iterate(home.add(-2, -1, 0), home.add(0, 0, 2))) world.setBlockState(p, p.equals(home) ? Blocks.AIR.getDefaultState() : Blocks.STONE.getDefaultState());
		BlockPos diamond = home.add(0, 0, 2), obsidian = home.add(-1, 0, 2);
		world.setBlockState(diamond, Blocks.DIAMOND_ORE.getDefaultState());
		world.setBlockState(obsidian, Blocks.OBSIDIAN.getDefaultState());
		miner.refreshPositionAndAngles(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
		state.items.set(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.STONE_PICKAXE));
		Miner.press(miner, Miner.START);
		for (int i = 0; i < 4000 && state.phase != MinerState.IDLE; i++) Miner.work(miner, world, state, 20);
		int kept = 0;
		for (BlockPos p : BlockPos.iterate(home.add(-2, -1, 0), home.add(0, 0, 2))) if (!world.getBlockState(p).isAir()) kept++;
		check.accept(state.status == Miner.SKIPPED && miner.getBlockPos().equals(home) && kept == 2
				&& world.getBlockState(diamond).isOf(Blocks.DIAMOND_ORE) && world.getBlockState(obsidian).isOf(Blocks.OBSIDIAN),
			"a stone pickaxe goes around diamond ore and obsidian: " + state.status + ", " + kept + " left");
		state.items.set(MinerState.CHEST_SLOT, net.minecraft.item.ItemStack.EMPTY);
		check.accept(state.hasRoom() && !state.cargo(MinerState.BASE_SLOTS), "extra slots only exist with a chest");

		// the breaker task: sits still and breaks whatever turns up in front of it, into a chest behind it
		clearBox(world, home.add(-3, -4, -3), home.add(3, 2, 5));
		BlockPos front = home.south(), back = home.north();
		world.setBlockState(back, Blocks.CHEST.getDefaultState());
		miner.refreshPositionAndAngles(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0, 0);
		state.heading = net.minecraft.util.math.Direction.SOUTH.getHorizontalQuarterTurns();
		state.items.set(0, net.minecraft.item.ItemStack.EMPTY);
		check.accept(state.task() == org.devines.cheloniculture.behavior.MinerTask.QUARRY, "a mining turtle starts on the quarry task");
		Miner.press(miner, Miner.TASK + org.devines.cheloniculture.behavior.MinerTask.BREAKER.ordinal());
		check.accept(state.task() == org.devines.cheloniculture.behavior.MinerTask.BREAKER, "the task tabs switch to the breaker");
		check.accept(MinerState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, MinerState.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, state).getOrThrow()).getOrThrow().task()
			== org.devines.cheloniculture.behavior.MinerTask.BREAKER, "the chosen task is saved");
		world.setBlockState(front, Blocks.STONE.getDefaultState());
		Miner.press(miner, Miner.START);
		for (int i = 0; i < 40; i++) Miner.tick(miner, world);
		check.accept(state.phase == MinerState.IDLE && state.status == Miner.NO_PICKAXE && world.getBlockState(front).isOf(Blocks.STONE), "no breaking without a pickaxe");
		state.items.set(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_PICKAXE));
		Miner.press(miner, Miner.START);
		check.accept(state.phase == MinerState.BREAK, "the breaker starts with a pickaxe");
		Miner.press(miner, Miner.TASK + org.devines.cheloniculture.behavior.MinerTask.QUARRY.ordinal());
		check.accept(state.task() == org.devines.cheloniculture.behavior.MinerTask.BREAKER, "the task cannot change while it runs");
		for (int i = 0; i < 40 && !world.getBlockState(front).isAir(); i++) Miner.tick(miner, world);
		java.util.function.IntSupplier inChest = () -> world.getBlockEntity(back) instanceof net.minecraft.block.entity.ChestBlockEntity chest ? chest.count(net.minecraft.item.Items.COBBLESTONE) : -1;
		check.accept(world.getBlockState(front).isAir() && inChest.getAsInt() == 1, "a breaker mines the block in front into the chest behind it: " + inChest.getAsInt());
		check.accept(miner.getBlockPos().equals(home) && Miner.heading(state) == net.minecraft.util.math.Direction.SOUTH, "and stays put, facing the same way");
		int wear = state.items.get(0).getDamage();
		for (int i = 0; i < 10; i++) Miner.tick(miner, world);
		check.accept(state.phase == MinerState.BREAK && state.status == Miner.WATCHING, "then waits for the next block: " + state.status);
		world.setBlockState(front, Blocks.COBBLESTONE.getDefaultState()); // as a generator or a piston would
		for (int i = 0; i < 40 && !world.getBlockState(front).isAir(); i++) Miner.tick(miner, world);
		check.accept(world.getBlockState(front).isAir() && inChest.getAsInt() == 2 && state.items.get(0).getDamage() == wear + 1,
			"a block appearing later is broken too, wearing the pickaxe: " + inChest.getAsInt());
		world.setBlockState(front, Blocks.BARREL.getDefaultState());
		for (int i = 0; i < 40; i++) Miner.tick(miner, world);
		check.accept(world.getBlockState(front).isOf(Blocks.BARREL) && state.status == Miner.BLOCKED, "a breaker leaves containers alone");
		if (world.getBlockEntity(back) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
		world.setBlockState(back, Blocks.AIR.getDefaultState());
		world.setBlockState(front, Blocks.STONE.getDefaultState());
		for (int i = 0; i < 40 && !world.getBlockState(front).isAir(); i++) Miner.tick(miner, world);
		check.accept(state.items.stream().anyMatch(i -> i.isOf(net.minecraft.item.Items.COBBLESTONE)), "with no chest behind, drops go to its own slots");
		world.setBlockState(back, Blocks.CHEST.getDefaultState());
		for (int i = 0; i < 5; i++) Miner.tick(miner, world);
		check.accept(state.emptied() && inChest.getAsInt() == 1, "a chest put behind it later takes what it collected");
		Miner.press(miner, Miner.START);
		world.setBlockState(front, Blocks.STONE.getDefaultState());
		for (int i = 0; i < 40; i++) Miner.tick(miner, world);
		check.accept(state.phase == MinerState.IDLE && world.getBlockState(front).isOf(Blocks.STONE), "a stopped breaker breaks nothing");
		if (world.getBlockEntity(back) instanceof net.minecraft.inventory.Inventory inv2) inv2.clear();
		miner.calculateDimensions(); // a ticking turtle picks up its new scale by itself
		check.accept(Math.abs(miner.getWidth() - 1) < 0.01, "a mining turtle is one block wide: " + miner.getWidth());
		miner.discard();
		clearBox(world, home.add(-3, -4, -3), home.add(3, 2, 5));
		player.getInventory().clear();
	}

	/** The player-built tide gate: pearls and water open it, turtles walk through for pearls, water never spills. */
	private static void tideGateTest(ServerWorld world, BlockPos at, java.util.function.BiConsumer<Boolean, String> check) {
		clearBox(world, at.add(-9, -2, -4), at.add(10, 5, 14));
		net.minecraft.util.math.Box area = new net.minecraft.util.math.Box(at).expand(10);
		net.minecraft.util.math.Direction.Axis X = net.minecraft.util.math.Direction.Axis.X, Z = net.minecraft.util.math.Direction.Axis.Z;
		TidePortal.Gate g = buildTideGate(world, at, X, 0, false);
		List<BlockPos> frames = g.frames();
		check.accept(frames.stream().allMatch(f -> g.equals(TidePortal.find(world, f, false, false))), "a tide gate ring is found from each of its eight blocks");
		check.accept(TidePortal.find(world, frames.get(0), true, false) == null, "an empty ring is not ready");
		check.accept(world.getBlockState(frames.get(0)).get(TideFrameBlock.AXIS) == Z, "the sockets face out of the gate");
		check.accept(g.corners().size() == 4 && g.corners().stream().allMatch(p -> world.getBlockState(p).equals(TidePortal.CORNER))
			&& g.corners().stream().noneMatch(frames::contains) && g.corners().contains(at.add(-1, -1, 0)) && g.corners().contains(at.add(2, 2, 0)),
			"a built gate has prismarine in all four corners, outside the ring");
		check.accept(TidePortal.CORNER.getHardness(world, g.corners().get(0)) >= 0 && TidePortal.CORNER.isToolRequired(),
			"the corners break with a pickaxe like the frames");
		world.setBlockState(g.corners().get(1), Blocks.AIR.getDefaultState());
		check.accept(g.equals(TidePortal.find(world, frames.get(0), false, false)), "a ring is still a ring without its corners");
		world.setBlockState(g.corners().get(1), TidePortal.CORNER);
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		player.getAbilities().creativeMode = false;
		var pearls = new net.minecraft.item.ItemStack(ModItems.PEARL, 8);
		for (int i = 0; i < 7; i++) TideFrameBlock.insertPearl(world, frames.get(i), pearls, player);
		TideFrameBlock.insertPearl(world, frames.get(0), pearls, player);
		check.accept(pearls.getCount() == 1, "each socket takes one pearl, once: " + pearls.getCount());
		boolean dryOpen = TideFrameBlock.insertPearl(world, frames.get(7), pearls, player);
		check.accept(!dryOpen && pearls.isEmpty() && g.inside().stream().allMatch(world::isAir), "eight pearls do not open a dry gate");
		for (BlockPos p : g.inside()) world.setBlockState(p, Blocks.WATER.getDefaultState());
		for (BlockPos f : frames) world.getBlockState(f).scheduledTick(world, f, world.getRandom()); // the frames' tick after water arrives
		check.accept(g.inside().stream().allMatch(p -> world.getBlockState(p).isOf(ModAutomation.TIDE_PORTAL)), "filling a pearled ring with water opens it");
		BlockPos low = g.inside().get(0);
		// even a fluid tick left over from the water poured in cannot spread it: the gate is a full cube to flowing water
		for (BlockPos p : g.inside()) world.getFluidState(p).onScheduledTick(world, p, world.getBlockState(p));
		check.accept(g.inside().stream().allMatch(p -> world.getFluidState(p).isStill() && world.getFluidState(p).isIn(net.minecraft.registry.tag.FluidTags.WATER)
			&& world.isAir(p.north()) && world.isAir(p.south())), "the opening is standing water that never flows out");
		net.minecraft.block.BlockState portal = world.getBlockState(low);
		check.accept(portal.getCollisionShape(world, low).equals(net.minecraft.util.shape.VoxelShapes.fullCube()), "outside water can neither flow into nor feed off the gate");
		check.accept(TidePortal.nearest(world, at.add(3, 0, 10)) != null, "turtles can find an open gate from 10 blocks");
		check.accept(portal.getCollisionShape(world, low, net.minecraft.block.ShapeContext.of(player)).isEmpty(), "players can step into the gate");
		player.removeStatusEffect(net.minecraft.entity.effect.StatusEffects.NAUSEA);
		portal.onEntityCollision(world, low, player);
		check.accept(player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.NAUSEA) && player.getWorld() == world, "a player in the gate gets nausea and stays put");
		player.clearStatusEffects();

		// a releasable turtle goes through and the reward comes out on its side; keepers and wild greens stay
		BlockPos front = low.south(2);
		TurtleEntity bred = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(front), TurtleTypes.SOFT, false, false);
		TurtleHooks.setGenome(bred, TurtleHooks.genomeOf(bred).withBred(true));
		check.accept(portal.getCollisionShape(world, low, net.minecraft.block.ShapeContext.of(bred)).isEmpty(), "turtles pass into the gate");
		check.accept(TidePortal.enter(world, bred, low) && bred.isRemoved(), "a releasable turtle goes through the gate");
		var dropped = world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, area, e -> e.getStack().isOf(ModItems.PEARL));
		check.accept(dropped.size() == 1 && dropped.get(0).getZ() > low.getZ() + 0.5, "its pearl comes out on the side it came from");
		check.accept(!world.getEntitiesByClass(net.minecraft.entity.ExperienceOrbEntity.class, area, e -> true).isEmpty(), "and its XP");
		TurtleEntity tagged = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(front), TurtleTypes.SOFT, false, false);
		TurtleHooks.setGenome(tagged, TurtleHooks.genomeOf(tagged).withBred(true));
		TurtleHooks.applyTag(tagged, "left", new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG));
		TurtleEntity green = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(front), TurtleTypes.GREEN, false, false);
		check.accept(!TidePortal.enter(world, tagged, low) && !TidePortal.enter(world, green, low) && tagged.isAlive() && green.isAlive(), "tagged and wild green turtles stay");
		tagged.age = Math.floorMod(-tagged.getId(), 20);
		check.accept(!new SeekTidePortalGoal(tagged).canStart(), "tagged turtles ignore the gate");
		tagged.discard();
		green.discard();

		// for real, ticking turtles: from ten blocks out on grass, straight and at an angle, they walk in. The gate's bottom
		// row stands on the ground (as /cheloniculture tidegate builds it), so they step up a whole block, without slabs
		for (BlockPos p : BlockPos.iterate(at.add(-8, -2, -1), at.add(9, -2, 13))) world.setBlockState(p, Blocks.GRASS_BLOCK.getDefaultState());
		check.accept(frames.subList(0, 2).stream().allMatch(f -> f.getY() == at.getY() - 1 && world.getBlockState(f.down()).isOf(Blocks.GRASS_BLOCK)),
			"the bottom row stands on the ground, one block up");
		for (BlockPos start : List.of(at.add(1, -1, 11), at.add(7, -1, 10), at.add(-6, -1, 9))) {
			TurtleEntity walker = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(start), TurtleTypes.SOFT, false, false);
			TurtleHooks.setGenome(walker, TurtleHooks.genomeOf(walker).withBred(true));
			int walked = 0;
			for (; walked < 1600 && !walker.isRemoved(); walked++) world.tickEntity(walker);
			check.accept(walker.isRemoved(), "a turtle from " + start.subtract(at).toShortString() + " walks into the gate within 80 s; stuck at " + walker.getPos() + " (gate " + low.toShortString() + ")");
			Cheloniculture.LOGGER.info("tide gate walk from {} took {} ticks", start.subtract(at).toShortString(), walked);
			walker.discard();
		}
		// as `tidegate open` then `tidegate turtles` 10 blocks back: three side by side, 15 blocks out, bumping into each other
		List<TurtleEntity> trio = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			TurtleEntity w = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(at.add(1, -1, 13)).add(i - 1, 0, 0), i == 1 ? TurtleTypes.NATURE : TurtleTypes.SOFT, false, false);
			TurtleHooks.setGenome(w, TurtleHooks.genomeOf(w).withBred(true));
			trio.add(w);
		}
		int together = 0;
		for (; together < 2400 && trio.stream().anyMatch(w -> !w.isRemoved()); together++) for (TurtleEntity w : trio) if (!w.isRemoved()) world.tickEntity(w);
		check.accept(trio.stream().allMatch(TurtleEntity::isRemoved), "three turtles from 13 blocks out all go through within 2 minutes; stuck at "
			+ trio.stream().filter(w -> !w.isRemoved()).map(w -> w.getPos().subtract(net.minecraft.util.math.Vec3d.of(at)).toString()).toList());
		Cheloniculture.LOGGER.info("tide gate trio took {} ticks", together);
		trio.forEach(TurtleEntity::discard);
		// no slabs needed: turtles step up a whole block on their own
		TurtleEntity idle = spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(at.add(1, -1, 11)), TurtleTypes.SOFT, false, false);
		check.accept(idle.getStepHeight() >= 1, "turtles step up onto the gate's bottom row: step height " + idle.getStepHeight());
		idle.discard();

		// breaking the ring drains the gate; the pearl in a broken frame is lost
		var drops = net.minecraft.block.Block.getDroppedStacks(world.getBlockState(frames.get(2)), world, frames.get(2), null);
		check.accept(drops.stream().noneMatch(st -> st.isOf(ModItems.PEARL)) && drops.stream().anyMatch(st -> st.isOf(ModAutomation.TIDE_FRAME.asItem())), "a broken frame drops itself but not its pearl");
		world.setBlockState(frames.get(2), Blocks.AIR.getDefaultState());
		for (int pass = 0; pass < 4; pass++) for (BlockPos p : g.inside()) { // the drain runs on scheduled ticks
			if (world.getBlockState(p).isOf(ModAutomation.TIDE_PORTAL)) world.getBlockState(p).scheduledTick(world, p, world.getRandom());
		}
		check.accept(g.inside().stream().allMatch(p -> world.getBlockState(p).isAir()), "breaking the ring drains the gate: " + world.getBlockState(low));
		check.accept(TidePortal.nearest(world, at) == null, "a drained gate is no longer a target");

		// the other axis, and an opening that is blocked
		clearBox(world, at.add(-9, -2, -4), at.add(10, 5, 14));
		TidePortal.Gate z = buildTideGate(world, at, Z, 8, true);
		world.setBlockState(z.inside().get(3), Blocks.STONE.getDefaultState());
		check.accept(!TidePortal.tryOpen(world, z.frames().get(0)), "a blocked opening does not open");
		world.setBlockState(z.inside().get(3), Blocks.WATER.getDefaultState());
		BlockPos spill = z.inside().get(0).east(); // water that ran out of the opening before it opened
		world.setBlockState(spill, Blocks.WATER.getDefaultState().with(net.minecraft.block.FluidBlock.LEVEL, 1), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
		check.accept(TidePortal.tryOpen(world, z.frames().get(0)) && world.getBlockState(z.inside().get(3)).get(TidePortalBlock.AXIS) == Z
			&& world.getBlockState(z.frames().get(0)).get(TideFrameBlock.AXIS) == X, "a gate along z opens, its sockets facing along x");
		check.accept(world.getFluidTickScheduler().isQueued(spill, net.minecraft.fluid.Fluids.FLOWING_WATER), "opening the gate wakes the water spilled outside");
		world.getFluidState(spill).onScheduledTick(world, spill, world.getBlockState(spill));
		check.accept(world.isAir(spill), "and it dries up: " + world.getBlockState(spill));
		check.accept(world.getBlockState(z.inside().get(0)).get(TidePortalBlock.QUADRANT) == 0 && world.getBlockState(z.inside().get(3)).get(TidePortalBlock.QUADRANT) == 3,
			"each opening block knows its quarter of the swirl");
		clearBox(world, at.add(-9, -2, -4), at.add(10, 5, 14));
		for (var e : world.getEntitiesByClass(net.minecraft.entity.Entity.class, area,
				e -> e instanceof net.minecraft.entity.ItemEntity || e instanceof net.minecraft.entity.ExperienceOrbEntity || e instanceof TurtleEntity)) e.discard();
		player.getInventory().clear();
	}

	/** Tide gate notes round 4: water buckets fill the opening, hoppers per face on every machine, the Nether nursery's lava. */
	private static void tideAutomationTest(ServerWorld world, BlockPos at, java.util.function.BiConsumer<Boolean, String> check) {
		var X = net.minecraft.util.math.Direction.Axis.X;
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.getInventory().clear();
		player.getAbilities().creativeMode = false;
		var hand = net.minecraft.util.Hand.MAIN_HAND;
		clearBox(world, at.add(-4, -2, -4), at.add(6, 5, 4));

		// a water bucket on any frame fills the whole opening (never waterlogs the frame), and a pearled ring opens
		TidePortal.Gate g = buildTideGate(world, at, X, 8, false);
		BlockPos top = g.frames().get(2);
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(net.minecraft.item.Items.WATER_BUCKET));
		var hit = new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(top), net.minecraft.util.math.Direction.SOUTH, top, false);
		var used = world.getBlockState(top).onUseWithItem(player.getMainHandStack(), world, player, hand, hit);
		check.accept(used.isAccepted() && player.getMainHandStack().isOf(net.minecraft.item.Items.BUCKET), "a water bucket empties onto a frame: " + used);
		check.accept(!world.getBlockState(top).get(TideFrameBlock.WATERLOGGED), "the frame is not waterlogged");
		check.accept(g.inside().stream().allMatch(p -> world.getBlockState(p).isOf(Blocks.WATER) || world.getBlockState(p).isOf(ModAutomation.TIDE_PORTAL)),
			"one bucket fills the whole opening");
		for (BlockPos f : g.frames()) world.getBlockState(f).scheduledTick(world, f, world.getRandom());
		check.accept(g.inside().stream().allMatch(p -> world.getBlockState(p).isOf(ModAutomation.TIDE_PORTAL)), "and the pearled gate opens");
		check.accept(!((TideFrameBlock) ModAutomation.TIDE_FRAME).canFillWithFluid(player, world, top, world.getBlockState(top), net.minecraft.fluid.Fluids.WATER),
			"dispensers and buckets cannot waterlog a frame");
		clearBox(world, at.add(-4, -2, -4), at.add(6, 5, 4));
		// a frame on its own: the water goes in front of the clicked face
		BlockPos lone = at.up(2);
		world.setBlockState(lone, ModAutomation.TIDE_FRAME.getDefaultState());
		player.setStackInHand(hand, new net.minecraft.item.ItemStack(net.minecraft.item.Items.WATER_BUCKET));
		world.getBlockState(lone).onUseWithItem(player.getMainHandStack(), world, player, hand,
			new net.minecraft.util.hit.BlockHitResult(net.minecraft.util.math.Vec3d.ofCenter(lone), net.minecraft.util.math.Direction.EAST, lone, false));
		check.accept(world.getBlockState(lone.east()).isOf(Blocks.WATER) && !world.getBlockState(lone).get(TideFrameBlock.WATERLOGGED),
			"a bucket on a lone frame puts the water in front of it");
		clearBox(world, at.add(-4, -2, -4), at.add(6, 5, 4));
		player.getInventory().clear();

		// hoppers: what goes in and comes out on which face
		var UP = net.minecraft.util.math.Direction.UP; var DOWN = net.minecraft.util.math.Direction.DOWN; var NORTH = net.minecraft.util.math.Direction.NORTH;
		BlockPos inc = at;
		world.setBlockState(inc, ModBlocks.INCUBATOR.getDefaultState());
		check.accept(hopperIn(world, inc, UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG, 4)) == 4
			&& hopperIn(world, inc, NORTH, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG, 4)) == 0, "incubator: name tags go in from the top only");
		check.accept(hopperIn(world, inc, NORTH, new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 8)) == 8
			&& hopperIn(world, inc, UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 8)) == 0, "incubator: fuel goes in from the sides only");
		check.accept(hopperIn(world, inc, UP, ModPotions.stack(ModPotions.GENE_CATALYST)) == 0 && hopperIn(world, inc, NORTH, ModPotions.stack(ModPotions.GENE_CATALYST)) == 0,
			"incubator: modifier potions stay out");
		check.accept(hopperIn(world, inc, UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIRT)) == 0, "incubator: junk stays out");
		check.accept(hopperOut(world, inc, DOWN) == 0 && hopperOut(world, inc, NORTH) == 0 && hopperOut(world, inc, UP) == 0, "incubator: nothing is pulled out of it");
		world.setBlockState(inc.down(), Blocks.HOPPER.getDefaultState());
		if (world.getBlockEntity(inc.down()) instanceof net.minecraft.block.entity.HopperBlockEntity hopper)
			check.accept(!net.minecraft.block.entity.HopperBlockEntity.extract(world, hopper) && hopper.isEmpty(), "a vanilla hopper under an incubator leaves its fuel alone");
		var incBe = world.getBlockEntity(inc) instanceof IncubatorBlockEntity ib ? ib : null;
		check.accept(incBe != null && incBe.getStack(IncubatorBlockEntity.SLOT_FUEL).getCount() == 8 && incBe.getStack(IncubatorBlockEntity.SLOT_TAGS).getCount() == 4,
			"the incubator kept its fuel and tags");
		if (incBe != null) incBe.clear();
		clearBox(world, inc.down(), inc);

		BlockPos gate = at;
		world.setBlockState(gate, ModAutomation.TIDE_GATE.getDefaultState());
		var full = new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER);
		TurtleCarrierItem.set(full, StoredTurtle.of(Genetics.wild(TurtleTypes.SOFT, world.getRandom()).withBred(true), false));
		check.accept(hopperIn(world, gate, NORTH, full.copy()) == 1 && hopperIn(world, gate, DOWN, full.copy()) == 0, "tide gate: full carriers go in from the top and sides");
		if (world.getBlockEntity(gate) instanceof TideGateBlockEntity tg) {
			tg.setStack(TideGateBlockEntity.SLOT_INPUT, net.minecraft.item.ItemStack.EMPTY);
			tg.setStack(TideGateBlockEntity.SLOT_PEARLS, new net.minecraft.item.ItemStack(ModItems.PEARL, 3));
			tg.setStack(TideGateBlockEntity.SLOT_SPENT, new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER));
			check.accept(hopperIn(world, gate, UP, new net.minecraft.item.ItemStack(ModItems.PEARL)) == 0, "tide gate: pearls cannot be pushed in");
			check.accept(hopperOut(world, gate, NORTH) == 0 && hopperOut(world, gate, DOWN) == 4, "tide gate: pearls and empty carriers come out of the bottom only");
			tg.clear();
		} else check.accept(false, "tide gate placed for hopper test");
		clearBox(world, gate, gate);

		BlockPos tank = at;
		world.setBlockState(tank, ModAutomation.TANK.getDefaultState());
		check.accept(hopperIn(world, tank, NORTH, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 5)) == 5
			&& hopperIn(world, tank, UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 5)) == 5
			&& hopperIn(world, tank, UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.KELP)) == 0, "tank: seagrass from any face, nothing else");
		check.accept(hopperOut(world, tank, DOWN) == 0, "tank: its seagrass stays in");
		if (world.getBlockEntity(tank) instanceof net.minecraft.inventory.Inventory ti) ti.clear();
		clearBox(world, tank, tank);

		// a formed tank takes hoppers on any of its blocks, not just the controller
		BlockPos tmin = at.up(8);
		clearBox(world, tmin.add(-2, -2, -2), tmin.add(5, 3, 5));
		BlockPos tctl = buildTank(world, tmin, 4, 4);
		if (world.getBlockEntity(tctl) instanceof TankBlockEntity formed) {
			formed.validate();
			check.accept(formed.shape() != null, "tank for the hopper test is formed");
			check.accept(hopperIn(world, tmin.add(1, 2, 1), UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 3)) == 3
				&& hopperIn(world, tmin.add(-1, 0, 2), net.minecraft.util.math.Direction.WEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 3)) == 3
				&& hopperIn(world, tmin.add(-1, -1, 3), net.minecraft.util.math.Direction.WEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 3)) == 3
				&& formed.getStack(0).getCount() == 9, "tank: hoppers feed it through its top glass, side glass and frames: " + formed.getStack(0));
			check.accept(hopperIn(world, tmin.add(1, 2, 1), UP, ModPotions.stack(ModPotions.GENE_CATALYST)) == 1 && hopperIn(world, tmin.add(-1, 0, 2), net.minecraft.util.math.Direction.WEST, ModPotions.stack(ModPotions.GENE_CATALYST)) == 0
				&& ModPotions.isModifier(formed.getStack(TankBlockEntity.SLOT_MODIFIER)), "tank: one potion goes in through its glass, a second waits");
			formed.setStack(TankBlockEntity.SLOT_MODIFIER, net.minecraft.item.ItemStack.EMPTY);
			check.accept(hopperIn(world, tmin.add(-1, -1, 3), net.minecraft.util.math.Direction.WEST, ModPotions.stack(ModPotions.GENETIC_STABILIZER)) == 1, "tank: a potion goes in through a frame");
			check.accept(hopperOut(world, tmin.add(1, -1, 1), DOWN) == 0 && hopperIn(world, tmin.add(1, 2, 1), UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.KELP)) == 0,
				"tank: nothing comes out through its glass, and no other item goes in");
			// a vanilla hopper full of potions and one stack of seagrass: neither blocks the other
			BlockPos above = tmin.add(1, 3, 1);
			formed.clear();
			hopper(world, above, DOWN, List.of(ModPotions.stack(ModPotions.GENE_CATALYST), ModPotions.stack(ModPotions.GENE_CATALYST), new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 3)));
			if (world.getBlockEntity(above) instanceof net.minecraft.block.entity.HopperBlockEntity h) {
				for (int i = 0; i < 100; i++) net.minecraft.block.entity.HopperBlockEntity.serverTick(world, above, world.getBlockState(above), h);
				check.accept(formed.getStack(TankBlockEntity.SLOT_FOOD).getCount() == 3 && ModPotions.isModifier(formed.getStack(TankBlockEntity.SLOT_MODIFIER)) && h.count(net.minecraft.item.Items.POTION) == 1,
					"tank: a waiting potion does not hold up the seagrass behind it: " + formed.getStack(0) + ", " + h.count(net.minecraft.item.Items.POTION) + " potions left");
				formed.clear();
				formed.setStack(TankBlockEntity.SLOT_FOOD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 64));
				h.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 64));
				for (int i = 0; i < 100; i++) net.minecraft.block.entity.HopperBlockEntity.serverTick(world, above, world.getBlockState(above), h);
				check.accept(ModPotions.isModifier(formed.getStack(TankBlockEntity.SLOT_MODIFIER)), "tank: waiting seagrass does not hold up a potion");
				h.clear();
			} else check.accept(false, "hopper above the tank");
			world.removeBlock(above, false);
			formed.clear();
		} else check.accept(false, "tank built for the hopper test");
		clearBox(world, tmin.add(-2, -2, -2), tmin.add(5, 3, 5));

		buildNursery(world, at);
		BlockPos frame = at.add(1, 1, 1); // a top block that is not the master: hoppers reach the shared inventory through it
		if (world.getBlockEntity(at) instanceof NurseryBlockEntity nur) {
			check.accept(hopperIn(world, frame, UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 6)) == 6
				&& hopperIn(world, at.add(1, 0, 1), NORTH, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 6)) == 6
				&& nur.getStack(NurseryBlockEntity.SLOT_FOOD).getCount() == 12, "nursery: seagrass from the top and sides of any block");
			check.accept(hopperIn(world, frame, UP, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TURTLE_SCUTE)) == 0, "nursery: its drop slots take nothing in");
			nur.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.TURTLE_SCUTE, 2));
			check.accept(hopperOut(world, at.add(1, 0, 0), NORTH) == 0 && hopperOut(world, at.add(1, 0, 0), DOWN) == 2
				&& nur.getStack(NurseryBlockEntity.SLOT_FOOD).getCount() == 12, "nursery: drops come out of the bottom, the seagrass stays");
			nur.clear();
		} else check.accept(false, "nursery formed for hopper test");
		check.accept(world.getBlockEntity(at) instanceof NurseryBlockEntity n && n.fluid() == net.minecraft.fluid.Fluids.WATER && n.realm() == NurseryRealm.OVERWORLD,
			"sand and water floors make an Overworld nursery that holds water");
		// a climate nursery with a Nether sample still holds water: only the floors decide
		if (world.getBlockEntity(at) instanceof NurseryBlockEntity cn && cn.upgrade()) {
			var sample = new net.minecraft.item.ItemStack(ModItems.BIOME_SAMPLE);
			sample.set(org.devines.cheloniculture.ModComponents.BIOME, net.minecraft.util.Identifier.ofVanilla("nether_wastes"));
			check.accept(hopperIn(world, at.add(1, 1, 0), UP, sample) == 1 && hopperIn(world, at.add(1, 1, 0), UP, sample.copy()) == 0,
				"climate nursery: one sample goes in from the top, not two");
			for (int i = 0; i < 22; i++) cn.serverTick(world);
			check.accept(cn.fluid() == net.minecraft.fluid.Fluids.WATER && cn.realm() == NurseryRealm.OVERWORLD, "a Nether sample does not turn the pool to lava");
			cn.clear();
		} else check.accept(false, "climate nursery for the sample test");
		clearBox(world, at.add(-1, -1, -1), at.add(2, 2, 2));

		// the ground does not matter: sand and water floors in the Nether still make an Overworld nursery
		ServerWorld nether = world.getServer().getWorld(net.minecraft.world.World.NETHER);
		if (nether != null) {
			BlockPos np = new BlockPos(at.getX(), 100, at.getZ());
			nether.getChunk(np);
			clearBox(nether, np.add(-1, -1, -1), np.add(2, 2, 2));
			buildNursery(nether, np);
			if (nether.getBlockEntity(np) instanceof NurseryBlockEntity nn) {
				nn.serverTick(nether);
				check.accept(nn.fluid() == net.minecraft.fluid.Fluids.WATER && nn.realm() == NurseryRealm.OVERWORLD, "water floors hold water even in the Nether");
			} else check.accept(false, "nursery formed in the Nether");
			clearBox(nether, np.add(-1, -1, -1), np.add(2, 2, 2));
		} else check.accept(false, "the Nether is loaded for the nursery test");

		// soul sand and lava floors make a Nether nursery anywhere; four end stone floors an End one
		buildNursery(world, at, NurseryRealm.NETHER);
		check.accept(world.getBlockEntity(at) instanceof NurseryBlockEntity n && n.formed() && n.realm() == NurseryRealm.NETHER && n.fluid() == net.minecraft.fluid.Fluids.LAVA
			&& world.getBlockState(at.add(0, 0, 1)).isOf(ModAutomation.NURSERY_LAVA) && world.getBlockState(at.add(0, 0, 1)).getLuminance() > 0,
			"soul sand and lava floors make a Nether nursery: lava pool, glowing");
		TurtleType netherType = realmType(NurseryRealm.NETHER), endType = realmType(NurseryRealm.END);
		check.accept(NurseryRealm.home(netherType) == NurseryRealm.NETHER && NurseryRealm.home(endType) == NurseryRealm.END, "there are Nether and End types: " + netherType.id() + " " + endType.id());
		if (world.getBlockEntity(at) instanceof NurseryBlockEntity n) {
			n.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.SOFT, world.getRandom()).withBred(true), true)));
			n.receive(Cargo.of(StoredTurtle.of(Genetics.wild(netherType, world.getRandom()).withBred(true), true)));
			List<StoredTurtle> before = n.occupants();
			for (int i = 0; i < 40; i++) n.serverTick(world);
			List<StoredTurtle> after = n.occupants();
			int soft = after.get(0).age() - before.get(0).age(), home = after.get(1).age() - before.get(1).age();
			check.accept(home > 0 && soft > 0 && soft < home, "in a Nether nursery a Nether turtle grows normally and an Overworld one is stunted: " + home + " vs " + soft);
			n.clear();
		}
		clearBox(world, at.add(-1, -1, -1), at.add(2, 2, 2));
		buildNursery(world, at, NurseryRealm.END);
		check.accept(world.getBlockEntity(at) instanceof NurseryBlockEntity n && n.formed() && n.realm() == NurseryRealm.END && n.fluid() == net.minecraft.fluid.Fluids.EMPTY,
			"four end stone floors make an End nursery with no pool");
		clearBox(world, at.add(-1, -1, -1), at.add(2, 2, 2));
		buildNursery(world, at);
		if (world.getBlockEntity(at) instanceof NurseryBlockEntity n) {
			n.receive(Cargo.of(StoredTurtle.of(Genetics.wild(endType, world.getRandom()).withBred(true), true)));
			int age = n.occupants().get(0).age();
			n.setStack(NurseryBlockEntity.SLOT_FOOD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 4));
			for (int i = 0; i < 40; i++) n.serverTick(world);
			check.accept(n.occupants().get(0).age() == age && n.getStack(NurseryBlockEntity.SLOT_FOOD).getCount() == 4,
				"an End turtle does not grow in an Overworld nursery, and is not fed");
			check.accept(NurseryRealm.OVERWORLD.growth(TurtleTypes.SOFT) == 1 && NurseryRealm.NETHER.growth(TurtleTypes.SOFT) == NurseryRealm.STUNTED
				&& NurseryRealm.END.growth(netherType) == 0, "realm growth: home 1, Overworld turtles away stunted, Nether and End turtles away frozen");
			n.clear();
		}
		clearBox(world, at.add(-1, -1, -1), at.add(2, 2, 2));
		// floors from two realms do not form
		List<BlockPos> mixed = NurseryBlock.cube(at);
		for (int i = 7; i >= 0; i--) world.setBlockState(mixed.get(i), (i == 2 ? ModAutomation.NURSERY_CONTROLLER : (i & 2) != 0 ? ModAutomation.NURSERY_FRAME
			: i < 2 ? ModAutomation.NURSERY_SOUL : ModAutomation.NURSERY_WET).getDefaultState());
		check.accept(!world.getBlockState(at).get(NurseryBlock.FORMED), "soul sand with water floors does not form a nursery");
		clearBox(world, at.add(-1, -1, -1), at.add(2, 2, 2));
		for (var e : world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, new net.minecraft.util.math.Box(at).expand(6), e -> true)) e.discard();
	}

	/** How many of {@code stack} a hopper-like pipe (Fabric's transfer API, which goes through the SidedInventory) puts in on {@code side}. */
	private static long hopperIn(ServerWorld world, BlockPos pos, net.minecraft.util.math.Direction side, net.minecraft.item.ItemStack stack) {
		var storage = net.fabricmc.fabric.api.transfer.v1.item.ItemStorage.SIDED.find(world, pos, side);
		if (storage == null) return -1;
		try (var t = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
			long n = storage.insert(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant.of(stack), stack.getCount(), t);
			t.commit();
			return n;
		}
	}

	/** How many items in all a pipe pulls out of {@code side}. */
	private static long hopperOut(ServerWorld world, BlockPos pos, net.minecraft.util.math.Direction side) {
		var storage = net.fabricmc.fabric.api.transfer.v1.item.ItemStorage.SIDED.find(world, pos, side);
		if (storage == null) return -1;
		long n = 0;
		try (var t = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
			for (var view : storage.nonEmptyViews()) n += view.extract(view.getResource(), view.getAmount(), t);
			t.commit();
		}
		return n;
	}

	public static void clearBox(ServerWorld world, BlockPos a, BlockPos b) {
		for (BlockPos p : BlockPos.iterate(a, b)) world.setBlockState(p, Blocks.AIR.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
	}

	/** The pair's crosses are exactly these children at these chances; the parents share whatever is left. */
	private static void expect(java.util.function.BiConsumer<Boolean, String> check, TurtleType a, TurtleType b, Map<TurtleType, Double> children) {
		var odds = Genetics.typeOdds(a, b, 1.0);
		double left = 1 - children.values().stream().mapToDouble(Double::doubleValue).sum();
		children.forEach((t, p) -> check.accept(Math.abs(odds.getOrDefault(t, 0.0) - p) < 1e-9, a.id() + " x " + b.id() + " -> " + t.id() + " should be " + p + ": " + odds.get(t)));
		check.accept(Math.abs(odds.getOrDefault(a, 0.0) - left / 2) < 1e-9, a.id() + " x " + b.id() + " parent share");
	}

	private ChelonicultureCommand() {}
}
