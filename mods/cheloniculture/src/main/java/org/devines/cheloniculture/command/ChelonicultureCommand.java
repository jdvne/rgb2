package org.devines.cheloniculture.command;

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
		for (String rid : List.of("tagging_pliers", "genome_scanner", "incubator",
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

		String result = failures.isEmpty() ? "CHELO_SELFTEST PASS (" + checks[0] + " checks)" : "CHELO_SELFTEST FAIL: " + String.join("; ", failures.stream().distinct().limit(10).toList());
		Cheloniculture.LOGGER.info(result);
		c.getSource().sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	private ChelonicultureCommand() {}
}
