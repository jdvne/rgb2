package org.devines.cheloniculture.command;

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
import org.devines.cheloniculture.automation.*;
import org.devines.cheloniculture.item.TurtleCarrierItem;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.block.IncubatorBlock;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** /cheloniculture spawn|info|simulate|selftest  (op only; meant for balancing and automated checks). */
public final class ChelonicultureCommand {
	private static final SuggestionProvider<ServerCommandSource> TYPES = (ctx, b) -> CommandSource.suggestMatching(TurtleTypes.ids(), b);

	public static void register(CommandDispatcher<ServerCommandSource> d) {
		d.register(CommandManager.literal("cheloniculture").requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.literal("spawn").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> spawn(c, StringArgumentType.getString(c, "type"), false))
				.then(CommandManager.literal("baby").executes(c -> spawn(c, StringArgumentType.getString(c, "type"), true)))))
			.then(CommandManager.literal("pair").then(CommandManager.argument("a", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> pair(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "a")))
				.then(CommandManager.argument("b", StringArgumentType.word()).suggests(TYPES)
					.executes(c -> pair(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"))))))
			.then(CommandManager.literal("lay").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> lay(c, StringArgumentType.getString(c, "type"), 2))
				.then(CommandManager.argument("eggs", IntegerArgumentType.integer(1, 4))
					.executes(c -> lay(c, StringArgumentType.getString(c, "type"), IntegerArgumentType.getInteger(c, "eggs"))))))
			.then(CommandManager.literal("incubate").then(CommandManager.argument("ticks", IntegerArgumentType.integer(1, 100000))
				.executes(c -> incubate(c, IntegerArgumentType.getInteger(c, "ticks")))))
			.then(CommandManager.literal("carrier").then(CommandManager.argument("type", StringArgumentType.word()).suggests(TYPES)
				.executes(c -> carrier(c, StringArgumentType.getString(c, "type"), false))
				.then(CommandManager.literal("baby").executes(c -> carrier(c, StringArgumentType.getString(c, "type"), true)))))
			.then(CommandManager.literal("tank").then(CommandManager.argument("width", IntegerArgumentType.integer(2, 16))
				.then(CommandManager.argument("depth", IntegerArgumentType.integer(2, 16))
					.executes(c -> tank(c, IntegerArgumentType.getInteger(c, "width"), IntegerArgumentType.getInteger(c, "depth"))))))
			.then(CommandManager.literal("machines").then(CommandManager.argument("ticks", IntegerArgumentType.integer(1, 24000))
				.executes(c -> machines(c, IntegerArgumentType.getInteger(c, "ticks")))))
			.then(CommandManager.literal("info").executes(ChelonicultureCommand::info))
			.then(CommandManager.literal("simulate")
				.then(CommandManager.argument("a", StringArgumentType.word()).suggests(TYPES)
					.then(CommandManager.argument("b", StringArgumentType.word()).suggests(TYPES)
						.then(CommandManager.argument("n", IntegerArgumentType.integer(1, 200000))
							.executes(c -> simulate(c, StringArgumentType.getString(c, "a"), StringArgumentType.getString(c, "b"), IntegerArgumentType.getInteger(c, "n")))))))
			.then(CommandManager.literal("selftest").executes(ChelonicultureCommand::selftest)));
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

	private static int spawn(CommandContext<ServerCommandSource> c, String typeId, boolean baby) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		if (spawnTurtle(src.getWorld(), src.getPosition(), TurtleTypes.byId(typeId), baby, false) == null) return 0;
		src.sendFeedback(() -> Text.literal("Spawned a " + (baby ? "baby " : "") + typeId + " turtle" + (baby ? " (grows up in 5s)" : "")), true);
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

	/** Test helper: a carrier holding a bred turtle (spawn eggs only make wild ones, which are worth no pearls). */
	private static int carrier(CommandContext<ServerCommandSource> c, String typeId, boolean baby) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		var stack = new net.minecraft.item.ItemStack(ModItems.TURTLE_CARRIER);
		TurtleCarrierItem.set(stack, StoredTurtle.of(Genetics.wild(TurtleTypes.byId(typeId), src.getWorld().getRandom()).withBred(true), baby));
		src.getPlayerOrThrow().getInventory().offerOrDrop(stack);
		return 1;
	}

	/** Build a valid tank with the given inside size: floor at {@code min.down()}, controller in the middle of nowhere on the west wall. */
	public static BlockPos buildTank(ServerWorld world, BlockPos min, int width, int depth) {
		for (int x = -1; x <= width; x++) for (int z = -1; z <= depth; z++) for (int y = -1; y <= 2; y++) {
			boolean shell = x == -1 || x == width || z == -1 || z == depth || y == -1 || y == 2;
			int edges = (x == -1 || x == width ? 1 : 0) + (z == -1 || z == depth ? 1 : 0) + (y == -1 || y == 2 ? 1 : 0);
			var state = edges >= 2 ? ModAutomation.TANK_FRAME.getDefaultState()
				: shell ? ModAutomation.TANK_GLASS.getDefaultState()
				: y == 1 ? Blocks.AIR.getDefaultState()
				: (z * width + x < width * depth / 2 ? Blocks.SAND : Blocks.WATER).getDefaultState();
			world.setBlockState(min.add(x, y, z), state);
		}
		BlockPos controller = min.add(-1, 1, 0);
		world.setBlockState(controller, ModAutomation.TANK.getDefaultState());
		return controller;
	}

	private static int tank(CommandContext<ServerCommandSource> c, int width, int depth) {
		ServerCommandSource src = c.getSource();
		BlockPos min = BlockPos.ofFloored(src.getPosition()).add(3, 1, 0);
		buildTank(src.getWorld(), min, width, depth);
		src.sendFeedback(() -> Text.literal("Built a " + width + "x" + depth + " tank (holds " + TankShape.capacity(width, depth) + ") to your east; controller on its west wall"), false);
		return 1;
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

	private static void tickMachines(ServerWorld world, List<BlockPos> positions) {
		for (BlockPos p : positions) {
			var be = world.getBlockEntity(p);
			if (be instanceof TubeBlockEntity t) TubeBlockEntity.tick(world, p, world.getBlockState(p), t);
			else if (be instanceof IncubatorBlockEntity i) IncubatorBlockEntity.tick(world, p, world.getBlockState(p), i);
			else if (be instanceof MachineBlockEntity m) m.serverTick(world);
		}
	}

	private static int info(CommandContext<ServerCommandSource> c) {
		ServerCommandSource src = c.getSource();
		TurtleEntity best = null;
		double bd = 64;
		for (TurtleEntity t : src.getWorld().getEntitiesByClass(TurtleEntity.class, new net.minecraft.util.math.Box(src.getPosition(), src.getPosition()).expand(8), e -> true)) {
			double dist = t.squaredDistanceTo(src.getPosition());
			if (dist < bd) { bd = dist; best = t; }
		}
		if (best == null) { src.sendError(Text.literal("No turtle within 8 blocks")); return 0; }
		Genome g = TurtleHooks.ensureGenome(best);
		String line = describe(g) + (TurtleHooks.isTagged(best) ? " [tagged]" : " [untagged]");
		src.sendFeedback(() -> Text.literal(line), false);
		return 1;
	}

	static String describe(Genome g) {
		StringBuilder sb = new StringBuilder(g.type()).append(g.bred() ? " (bred)" : " (wild)").append(" | ");
		for (Gene gene : Gene.values()) sb.append(gene.id()).append('=').append(String.format("%.1f", g.level(gene))).append('/').append(String.format("%.0f", g.turtleType().cap(gene))).append(' ');
		sb.append("| traits=").append(g.traits());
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
	// Self test: prints "CHELO_SELFTEST PASS" / "CHELO_SELFTEST FAIL" (./dev smoke greps for it).
	// ------------------------------------------------------------------------------------------------------------

	private static int selftest(CommandContext<ServerCommandSource> c) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		java.util.function.BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		Random r = Random.create(12345);
		ServerWorld world = c.getSource().getServer().getOverworld();

		// 1. wild genomes respect caps; codec roundtrips
		for (TurtleType t : TurtleTypes.all()) {
			Genome g = Genetics.wild(t, r);
			for (Gene gene : Gene.values()) check.accept(g.base(gene) >= 0 && g.base(gene) <= t.cap(gene), "wild " + t.id() + " " + gene + " out of caps");
			var json = Genome.CODEC.encodeStart(JsonOps.INSTANCE, g).getOrThrow();
			check.accept(Genome.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(g), "codec roundtrip " + t.id());
		}

		// 2. offspring invariants over many random pairings
		List<TurtleType> all = TurtleTypes.all();
		for (int i = 0; i < 3000; i++) {
			Genome a = Genetics.wild(all.get(r.nextInt(all.size())), r), b = Genetics.wild(all.get(r.nextInt(all.size())), r);
			Genome k = Genetics.breed(a, b, r, 3.0);
			check.accept(TurtleTypes.exists(k.type()), "child type exists");
			check.accept(k.bred(), "child flagged bred");
			check.accept(k.traitList().size() <= Trait.MAX_SLOTS && k.traitList().stream().distinct().count() == k.traitList().size(), "slots <=5 unique");
			for (Gene gene : Gene.values()) check.accept(k.base(gene) >= 0 && k.base(gene) <= k.turtleType().cap(gene) && k.level(gene) <= k.turtleType().cap(gene), "child " + gene + " within caps");
		}

		// 3. tree behaves: green x green only yields green and the three colours, each in its own slice; red x yellow -> soft
		Map<String, Integer> gg = new LinkedHashMap<>();
		for (int i = 0; i < 20000; i++) gg.merge(Genetics.breed(Genetics.wild(TurtleTypes.GREEN, r), Genetics.wild(TurtleTypes.GREEN, r), r).type(), 1, Integer::sum);
		check.accept(gg.keySet().stream().allMatch(t -> List.of("green", "red", "yellow", "blue").contains(t)), "green x green only yields green + colours: " + gg);
		for (String colour : List.of("red", "yellow", "blue")) check.accept(Math.abs(gg.getOrDefault(colour, 0) / 20000.0 - 0.083) < 0.01, "green x green -> " + colour + " should be 8.3%: " + gg);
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
				if (t.drop() == null) {
					check.accept(drops.isEmpty(), t.id() + " should drop nothing extra, dropped " + total);
				} else {
					boolean rightItem = drops.stream().allMatch(e -> net.minecraft.registry.Registries.ITEM.getId(e.getStack().getItem()).equals(t.drop()));
					int expected = Math.max(1, Math.round(Math.min(yield, t.cap(Gene.YIELD)) / 3f));
					check.accept(!drops.isEmpty() && rightItem && total == expected, t.id() + " yield " + yield + " expected " + expected + " x " + t.drop() + " got " + total);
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
		for (String rid : List.of("tagging_pliers", "genome_scanner", "incubator", "small_tube", "large_tube", "turtle_carrier", "tank_controller", "nursery_dry_floor", "nursery_wet_floor", "nursery_frame", "tank_frame", "tank_glass", "tide_gate",
			"ruby_from_smelting_raw_ruby", "ruby_from_blasting_raw_ruby", "obsidian_from_smelting_raw_obsidian", "obsidian_from_blasting_raw_obsidian")) {
			var key = net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.RECIPE, net.minecraft.util.Identifier.of(Cheloniculture.MOD_ID, rid));
			check.accept(c.getSource().getServer().getRecipeManager().get(key).isPresent(), "recipe " + rid + " loaded");
		}

		// 8b. brewing: awkward + fermented spider eye -> catalyst; awkward + amethyst shard -> stabilizer
		var brewing = world.getBrewingRecipeRegistry();
		var awkward = ModPotions.stack(net.minecraft.potion.Potions.AWKWARD);
		check.accept(ModPotions.is(brewing.craft(new net.minecraft.item.ItemStack(net.minecraft.item.Items.FERMENTED_SPIDER_EYE), awkward), ModPotions.GENE_CATALYST), "brewing: awkward + fermented spider eye = gene catalyst");
		check.accept(ModPotions.is(brewing.craft(new net.minecraft.item.ItemStack(net.minecraft.item.Items.AMETHYST_SHARD), awkward), ModPotions.GENETIC_STABILIZER), "brewing: awkward + amethyst shard = genetic stabilizer");

		// 9. incubator: absorbs laid eggs, hatches them (faster when heated), tags + rolls genomes, consumes modifier/fuel/tags
		BlockPos ip = surface.up(3);
		world.setBlockState(ip, ModBlocks.INCUBATOR.getDefaultState());
		var inc = world.getBlockEntity(ip) instanceof IncubatorBlockEntity be ? be : null;
		check.accept(inc != null, "incubator block entity exists");
		if (inc != null) {
			inc.setStack(IncubatorBlockEntity.SLOT_TAGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG, 2));
			inc.setStack(IncubatorBlockEntity.SLOT_MODIFIER, ModPotions.stack(ModPotions.GENE_CATALYST));
			inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.COAL, 1));
			check.accept(!inc.isValid(IncubatorBlockEntity.SLOT_TAGS, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIRT)), "tag slot rejects dirt");
			check.accept(inc.isValid(IncubatorBlockEntity.SLOT_FUEL, new net.minecraft.item.ItemStack(net.minecraft.item.Items.CHARCOAL)), "fuel slot accepts charcoal");
			check.accept(IncubatorBlockEntity.accepts(IncubatorBlockEntity.SLOT_MODIFIER, ModPotions.stack(ModPotions.GENETIC_STABILIZER)), "modifier slot accepts a stabilizer potion");
			check.accept(!IncubatorBlockEntity.accepts(IncubatorBlockEntity.SLOT_MODIFIER, ModPotions.stack(net.minecraft.potion.Potions.AWKWARD)), "modifier slot rejects other potions");
			check.accept(!IncubatorBlockEntity.accepts(IncubatorBlockEntity.SLOT_MODIFIER, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NAME_TAG)), "modifier slot rejects name tags");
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
			int ticks = 0;
			while (inc.clutchCount() > 0 && ticks < IncubatorBlockEntity.BASE_HATCH_TICKS + 10) { IncubatorBlockEntity.tick(world, ip, world.getBlockState(ip), inc); ticks++; }
			check.accept(inc.clutchCount() == 0, "all clutches hatched");
			check.accept(world.getBlockState(ip).get(IncubatorBlock.EGGS) == 0, "egg clusters disappear after hatching");
			check.accept(ticks >= IncubatorBlockEntity.BASE_HATCH_TICKS / 2 - 2 && ticks <= IncubatorBlockEntity.BASE_HATCH_TICKS / 2 + 2, "fuel doubles hatch speed (took " + ticks + " ticks)");
			var babies = world.getEntitiesByClass(TurtleEntity.class, box, e -> true);
			check.accept(babies.size() == 5, "5 hatchlings (3+1+1 eggs), got " + babies.size());
			check.accept(babies.stream().allMatch(b -> { Genome bg2 = TurtleHooks.genomeOf(b); return bg2 != null && bg2.bred() && b.isBaby(); }), "hatchlings are bred babies with genomes");
			check.accept(babies.stream().filter(TurtleHooks::isTagged).count() == 2, "exactly 2 hatchlings tagged (2 name tags loaded)");
			check.accept(babies.stream().filter(b -> TurtleHooks.isTagged(b)).allMatch(b -> List.of("left", "right").contains(TurtleHooks.tagSide(b))), "tagged hatchlings have a flipper side");
			check.accept(inc.getStack(IncubatorBlockEntity.SLOT_TAGS).isEmpty(), "name tags consumed");
			check.accept(inc.getStack(IncubatorBlockEntity.SLOT_FUEL).isEmpty(), "fuel consumed");
			check.accept(inc.getStack(IncubatorBlockEntity.SLOT_MODIFIER).isEmpty(), "catalyst consumed by the first hatching clutch");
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

		// 12. modifier potions act on gene inheritance only: spread/trait passing differ, type mutation odds do not
		Genome pa = Genome.of(TurtleTypes.GREEN, List.of(Trait.BRISK), Map.of(Gene.SPEED, 5f), true), pb = pa;
		double[] spread = new double[3], traitKept = new double[3], newType = new double[3];
		Genetics.Inheritance[] modes = {Genetics.Inheritance.STABILIZED, Genetics.Inheritance.NORMAL, Genetics.Inheritance.CATALYZED};
		int rolls = 6000;
		for (int m = 0; m < 3; m++) {
			for (int i = 0; i < rolls; i++) {
				Genome k = Genetics.breed(pa, pb, r, 1.0, modes[m]);
				spread[m] += Math.abs(k.base(Gene.SPEED) - 5f) / rolls;
				if (k.traitList().contains(Trait.BRISK)) traitKept[m] += 1.0 / rolls;
				if (!k.type().equals("green")) newType[m] += 1.0 / rolls;
			}
		}
		check.accept(spread[0] < spread[1] && spread[1] < spread[2], "stabilizer narrows and catalyst widens gene values: " + java.util.Arrays.toString(spread));
		check.accept(traitKept[0] > traitKept[1] + 0.2, "stabilizer passes parental traits more reliably: " + java.util.Arrays.toString(traitKept));
		check.accept(Math.abs(newType[0] - newType[1]) < 0.03 && Math.abs(newType[2] - newType[1]) < 0.03, "potions leave type mutation odds alone: " + java.util.Arrays.toString(newType));

		// 13. automation: data turtles, tank shapes, rewards, the whole chain
		automationTest(world, surface.up(24), r, check);

		String result = failures.isEmpty() ? "CHELO_SELFTEST PASS (" + checks[0] + " checks)" : "CHELO_SELFTEST FAIL: " + String.join("; ", failures.stream().distinct().limit(10).toList());
		Cheloniculture.LOGGER.info(result);
		c.getSource().sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	private static void buildNursery(ServerWorld world, BlockPos origin) {
		List<BlockPos> cube = NurseryBlock.cube(origin);
		for (int n = 7; n >= 0; n--) { // the master (corner 0) goes in last
			int i = n;
			var block = (i & 2) != 0 ? ModAutomation.NURSERY_FRAME : i == 0 || i == 1 ? ModAutomation.NURSERY_DRY : ModAutomation.NURSERY_WET;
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
			check.accept(TankParts.controllerFor(world, pane) == t && TankParts.controllerFor(world, o.add(10, 2, 4)) == t, "any part of the tank finds its controller");
			world.setBlockState(pane, Blocks.AIR.getDefaultState());
			t.validate();
			check.accept(!world.getBlockState(edge).get(TankParts.FORMED), "a broken tank loosens its blocks");
		}
		clearBox(world, o.add(-1, -1, -1), o.add(10, 2, 4));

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
		buildNursery(world, nurPos);
		check.accept(NurseryBlock.cube(nurPos).stream().allMatch(p -> world.getBlockState(p).get(NurseryBlock.FORMED)), "floors and frames form a nursery");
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
			for (int i = 0; i < TankBlockEntity.BREED_TICKS; i++) tank.serverTick(world);
			check.accept(tank.getStack(0).isEmpty(), "a fed pair breeds on the timer");
			tank.clearPending();
			tank.setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SEAGRASS, 2));
			check.accept(tank.breed(tank.pairs().get(0), r) && tank.getStack(0).isEmpty(), "a fed pair breeds and eats 2 seagrass");

			for (int i = 0; i < 200 && inc.clutchCount() == 0; i++) tickMachines(world, chain);
			check.accept(inc.clutchCount() == 1 && tank.pendingClutches() == 0, "clutch travels tank -> incubator");
			int eggs = inc.eggCount();
			for (int i = 0; i < IncubatorBlockEntity.BASE_HATCH_TICKS + 200 && nursery.babyCount() < eggs; i++) tickMachines(world, chain);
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
			for (int i = 0; i < 60000 && (nursery.babyCount() + nursery.grownCount() > 0 || i % 100 != 0); i++) tickMachines(world, chain);
			for (int i = 0; i < 200; i++) tickMachines(world, chain);
			check.accept(tank.turtles().size() == 2 + Math.min(room, eggs), "grown turtles go back to the tank while it has room: " + tank.turtles().size() + " eggs " + eggs);
			check.accept(nursery.count(net.minecraft.item.Items.TURTLE_SCUTE) == eggs, "scutes are kept in the nursery");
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

		// grown turtles leave a nursery at once: on top without a tube, otherwise out of the open end of the tube
		BlockPos lone = o.add(6, 6, 6);
		buildNursery(world, lone);
		java.util.function.Supplier<List<TurtleEntity>> out = () -> world.getEntitiesByClass(TurtleEntity.class, area.expand(16), e -> e.isAlive());
		if (world.getBlockEntity(lone) instanceof NurseryBlockEntity nursery) {
			StoredTurtle nearly = StoredTurtle.of(soft.genome(), false).withAge(-1);
			nursery.receive(Cargo.of(nearly));
			nursery.serverTick(world);
			check.accept(nursery.occupants().isEmpty() && out.get().size() == 1, "with no tube, a grown turtle pops out immediately");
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

	private static void clearBox(ServerWorld world, BlockPos a, BlockPos b) {
		for (BlockPos p : BlockPos.iterate(a, b)) world.setBlockState(p, Blocks.AIR.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
	}

	private ChelonicultureCommand() {}
}
