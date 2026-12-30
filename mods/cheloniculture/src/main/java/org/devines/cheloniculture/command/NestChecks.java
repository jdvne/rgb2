package org.devines.cheloniculture.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.structure.Structure;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.automation.NurseryRealm;
import org.devines.cheloniculture.block.HangingLayerBlock;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.world.NestEggs;
import org.devines.cheloniculture.world.RuinPiece;
import org.devines.cheloniculture.world.RuinStructure;
import org.devines.cheloniculture.world.RuinStructure.Kind;
import org.devines.packcore.Sections;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** The nests of the Nether and the End: what can be built anywhere (part of the self-test), and what needs the real dimensions ({@code /cheloniculture worldgen}). */
final class NestChecks {
	private static final List<Kind> KINDS = List.of(Kind.SOUL_NEST, Kind.END_NEST);
	private static final Map<Kind, String> SETS = Map.of(Kind.SOUL_NEST, "soul_nests", Kind.END_NEST, "end_nests");

	static void run(ServerWorld world, BlockPos base, BiConsumer<Boolean, String> check) {
		Sections section = new Sections(Cheloniculture.LOGGER, "cheloniculture", check);
		section.run("Nether and End nests", () -> layouts(world, base, check));
		section.run("Nether and End nests in bad spots", () -> badSpots(world, base, check));
		section.run("brushing still blocks", () -> brushing(world, base, check));
		section.run("hanging layers", () -> hanging(world, base, check));
		section.run("Nether and End nest eggs", () -> eggs(world, base, check));
	}

	// ---- built anywhere -------------------------------------------------------------------------------------------

	private static Block find(Kind kind) { return kind == Kind.END_NEST ? ModBlocks.SUSPICIOUS_CRUSHED_END_STONE : ModBlocks.SUSPICIOUS_SOUL_SAND; }

	private static Block layer(Kind kind) { return kind == Kind.END_NEST ? ModBlocks.CRUSHED_END_STONE_LAYER : ModBlocks.SOUL_SAND_LAYER; }

	/** What a nest came to, counted from the blocks. */
	private record Nest(int finds, int layers, int heap, boolean loot, String trouble) {
		static Nest read(ServerWorld world, Kind kind, BlockPos origin) {
			boolean end = kind == Kind.END_NEST;
			int finds = 0, layers = 0, heap = 0;
			boolean loot = true;
			String trouble = "";
			for (BlockPos p : BlockPos.iterate(origin.add(0, -3, 0), origin.add(4, 3, 4))) {
				BlockState s = world.getBlockState(p);
				if (s.isOf(find(kind))) {
					finds++;
					loot &= world.getBlockEntity(p) instanceof BrushableBlockEntity be
						&& be.createNbt(world.getRegistryManager()).getString("LootTable").equals((end ? RuinPiece.END_NEST_LOOT : RuinPiece.SOUL_NEST_LOOT).getValue().toString());
				}
				if (s.isOf(layer(kind))) {
					layers++;
					if (!s.canPlaceAt(world, p)) trouble = "a layer with nothing to hold it at " + p.toShortString();
					if (end && !s.get(HangingLayerBlock.HANGING)) trouble = "a layer that doesn't hang";
				}
				if (p.getY() == origin.getY() + (end ? -1 : 1) && s.isOf(end ? ModBlocks.CRUSHED_END_STONE : Blocks.SOUL_SAND)) heap++;
			}
			return new Nest(finds, layers, heap, loot, trouble);
		}

		boolean whole() { return finds >= 1 && finds <= 2 && heap == 5 && layers >= 12 && loot && trouble.isEmpty(); }
	}

	private static Map<BlockPos, BlockState> snapshot(ServerWorld world, BlockPos origin) {
		Map<BlockPos, BlockState> out = new HashMap<>();
		for (BlockPos p : BlockPos.iterate(origin.add(-2, -5, -2), origin.add(6, 4, 6))) out.put(p.toImmutable(), world.getBlockState(p));
		return out;
	}

	private static void clear(ServerWorld world, BlockPos base) {
		for (BlockPos p : BlockPos.iterate(base.add(-3, -5, -3), base.add(7, 9, 7))) if (!world.getBlockState(p).isAir()) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		for (ItemEntity e : world.getEntitiesByClass(ItemEntity.class, new Box(base).expand(12), e -> true)) e.discard();
	}

	private static void layouts(ServerWorld world, BlockPos base, BiConsumer<Boolean, String> check) {
		for (Kind kind : KINDS) for (BlockRotation rotation : BlockRotation.values()) for (long seed = 1; seed <= 3; seed++) {
			String what = kind + " " + rotation + " #" + seed;
			BlockPos origin = NestCommands.build(world, kind, base, seed).origin();
			ground(world, kind, origin);
			RuinPiece piece = new RuinPiece(kind, origin, rotation, seed);
			BlockBox all = piece.getBoundingBox();
			NestCommands.generate(world, piece, all);
			Nest nest = Nest.read(world, kind, origin);
			check.accept(nest.whole(), what + ": one or two clutches in a mound of five blocks and layers, got " + nest);
			var whole = snapshot(world, origin);
			// nothing falls or drops off when it is touched
			for (BlockPos p : whole.keySet()) {
				BlockState s = world.getBlockState(p);
				if (s.isOf(find(kind))) s.scheduledTick(world, p, world.getRandom());
				world.updateNeighbors(p, s.getBlock());
			}
			check.accept(whole.equals(snapshot(world, origin)) && world.getEntitiesByClass(net.minecraft.entity.FallingBlockEntity.class, new Box(origin).expand(10), e -> true).isEmpty(),
				what + ": stays where it is");
			// cut by a chunk border, either half first: the same nest
			for (int cut = 1; cut <= 4; cut++) for (boolean lowFirst : new boolean[] {true, false}) {
				ground(world, kind, origin);
				BlockBox low = new BlockBox(all.getMinX(), all.getMinY(), all.getMinZ(), origin.getX() + cut - 1, all.getMaxY(), all.getMaxZ());
				BlockBox high = new BlockBox(origin.getX() + cut, all.getMinY(), all.getMinZ(), all.getMaxX(), all.getMaxY(), all.getMaxZ());
				NestCommands.generate(world, piece, lowFirst ? low : high);
				NestCommands.generate(world, piece, lowFirst ? high : low);
				check.accept(whole.equals(snapshot(world, origin)), what + ": the same nest when a chunk border cuts it at " + cut);
			}
			clear(world, base);
		}
	}

	/** Bare ground for a nest at {@code origin}, as {@link NestCommands#build} lays it. */
	private static void ground(ServerWorld world, Kind kind, BlockPos origin) {
		boolean end = kind == Kind.END_NEST;
		for (BlockPos p : BlockPos.iterate(origin.add(-2, -3, -2), origin.add(6, 3, 6))) {
			int y = p.getY() - origin.getY();
			Block b = end ? (y >= 0 ? Blocks.END_STONE : Blocks.AIR) : y > 0 ? Blocks.AIR : y == 0 ? Blocks.SOUL_SAND : Blocks.STONE;
			world.setBlockState(p, b.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		}
	}

	private static void badSpots(ServerWorld world, BlockPos base, BiConsumer<Boolean, String> check) {
		record Spot(Kind kind, String what, BlockPos at, Block block) {}
		for (Spot spot : List.of(new Spot(Kind.SOUL_NEST, "beside lava", new BlockPos(4, 0, 4), Blocks.LAVA), new Spot(Kind.SOUL_NEST, "over a cave", new BlockPos(0, -2, 0), Blocks.AIR),
			new Spot(Kind.SOUL_NEST, "in a basalt pillar", new BlockPos(2, 1, 2), Blocks.BASALT), new Spot(Kind.END_NEST, "under a thin edge", new BlockPos(4, 2, 0), Blocks.AIR),
			new Spot(Kind.END_NEST, "inside the island", new BlockPos(2, -1, 2), Blocks.END_STONE))) {
			BlockPos origin = base.up(4);
			ground(world, spot.kind, origin);
			world.setBlockState(origin.add(spot.at), spot.block.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			var before = snapshot(world, origin);
			RuinPiece piece = new RuinPiece(spot.kind, origin, BlockRotation.NONE, 1);
			NestCommands.generate(world, piece, piece.getBoundingBox());
			check.accept(before.equals(snapshot(world, origin)), "no " + spot.kind + " " + spot.what);
			clear(world, base);
		}
	}

	private static void brushing(ServerWorld world, BlockPos base, BiConsumer<Boolean, String> check) {
		var player = FakePlayer.get(world);
		ItemStack brush = new ItemStack(Items.BRUSH);
		ItemStack silk = new ItemStack(Items.DIAMOND_SHOVEL);
		silk.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
		for (Kind kind : KINDS) {
			boolean end = kind == Kind.END_NEST;
			BlockPos p = base.up(4);
			world.setBlockState(p, find(kind).getDefaultState());
			check.accept(Block.getDroppedStacks(world.getBlockState(p), world, p, world.getBlockEntity(p), player, silk).isEmpty(), find(kind) + " drops nothing when broken");
			if (!(world.getBlockEntity(p) instanceof BrushableBlockEntity be)) { check.accept(false, find(kind) + " has vanilla's brushing block entity"); continue; }
			be.setLootTable(end ? RuinPiece.END_NEST_LOOT : RuinPiece.SOUL_NEST_LOOT, 5);
			StringBuilder stages = new StringBuilder();
			for (int i = 0; i < 10; i++) {
				be.brush(1000 + 10L * i, world, player, end ? Direction.DOWN : Direction.UP, brush);
				BlockState now = world.getBlockState(p);
				stages.append(now.contains(Properties.DUSTED) ? String.valueOf(now.get(Properties.DUSTED)) : now.isOf(end ? ModBlocks.CRUSHED_END_STONE : Blocks.SOUL_SAND) ? "." : "?");
			}
			check.accept(stages.toString().equals("112223333."), find(kind) + " goes through every stage and leaves the plain block, got " + stages);
			var items = world.getEntitiesByClass(ItemEntity.class, new Box(p).expand(2), e -> true);
			var parents = items.size() == 1 ? NestEggs.parentsOf(items.getFirst().getStack()) : null;
			NestEggs.Pool pool = end ? NestEggs.Pool.END : NestEggs.Pool.SOUL;
			check.accept(parents != null && pool.types().contains(parents.mother().turtleType()) && pool.types().contains(parents.father().turtleType()) && NestEggs.isWild(items.getFirst().getStack()),
				kind + ": brushes out a wild clutch of its own pool, got " + items);
			if (items.size() == 1) {
				ItemEntity egg = items.getFirst();
				double y = egg.getY();
				for (int i = 0; i < 40; i++) egg.tick();
				check.accept(end ? egg.getY() == y && egg.getBlockPos().equals(p.down()) : egg.getY() <= y, end ? "eggs brushed out under an island hang there instead of falling into the void, fell " + (y - egg.getY())
					: "eggs brushed out of soul sand lie on it");
				check.accept(egg.hasNoGravity() == end, kind + ": only the End's finds float");
			}
			clear(world, base);
		}
	}

	private static void hanging(ServerWorld world, BlockPos base, BiConsumer<Boolean, String> check) {
		BlockPos p = base.up(4);
		BlockState layer = ModBlocks.CRUSHED_END_STONE_LAYER.getDefaultState();
		var player = FakePlayer.get(world);
		ItemStack stack = new ItemStack(ModBlocks.CRUSHED_END_STONE_LAYER, 16);
		world.setBlockState(p.up(), Blocks.END_STONE.getDefaultState());
		place(world, player, stack, p.up(), Direction.DOWN);
		check.accept(world.getBlockState(p).equals(layer.with(HangingLayerBlock.HANGING, true)), "a layer put against a ceiling hangs from it, got " + world.getBlockState(p));
		place(world, player, stack, p, Direction.DOWN);
		check.accept(world.getBlockState(p).equals(layer.with(HangingLayerBlock.HANGING, true).with(SnowBlock.LAYERS, 2)), "another one builds it down, got " + world.getBlockState(p));
		double low = world.getBlockState(p).getOutlineShape(world, p).getMin(Direction.Axis.Y);
		check.accept(low == 12 / 16., "two hanging layers fill the top quarter of the block, from " + low);
		check.accept(Block.getDroppedStacks(world.getBlockState(p), world, p, null).getFirst().getCount() == 2, "two hanging layers drop two");
		world.setBlockState(p.up(), Blocks.AIR.getDefaultState());
		check.accept(world.getBlockState(p).isAir(), "hanging layers go with their ceiling");
		world.setBlockState(p.down(), Blocks.END_STONE.getDefaultState());
		place(world, player, stack, p.down(), Direction.UP);
		check.accept(world.getBlockState(p).equals(layer), "a layer put on a floor lies on it, got " + world.getBlockState(p));
		// the soul forms: laid on soul sand, which is lower than a full block, and on the suspicious kind of it
		for (Block floor : List.of(Blocks.SOUL_SAND, ModBlocks.SUSPICIOUS_SOUL_SAND))
			{ world.setBlockState(p.down(), floor.getDefaultState()); check.accept(ModBlocks.SOUL_SAND_LAYER.getDefaultState().canPlaceAt(world, p), "soul sand layers lie on " + floor); }
		clear(world, base);
		for (String id : List.of("soul_sand_layer", "soul_sand_from_layers", "crushed_end_stone", "crushed_end_stone_layer", "crushed_end_stone_from_layers"))
			check.accept(world.getServer().getRecipeManager().get(RegistryKey.of(RegistryKeys.RECIPE, Identifier.of(Cheloniculture.MOD_ID, id))).isPresent(), "recipe " + id);
	}

	private static void place(ServerWorld world, net.minecraft.entity.player.PlayerEntity player, ItemStack stack, BlockPos against, Direction side) {
		var hit = new BlockHitResult(against.toCenterPos().add(side.getOffsetX() * .5, side.getOffsetY() * .5, side.getOffsetZ() * .5), side, against, false);
		((BlockItem) stack.getItem()).place(new ItemPlacementContext(world, player, Hand.MAIN_HAND, stack, hit));
	}

	private static void eggs(ServerWorld world, BlockPos base, BiConsumer<Boolean, String> check) {
		Random r = Random.create(74);
		for (NestEggs.Pool pool : NestEggs.Pool.values()) {
			if (pool.home == NurseryRealm.OVERWORLD) continue;
			StringBuilder odds = new StringBuilder();
			pool.odds().forEach((t, p) -> odds.append(t.id()).append(' ').append(String.format("%.1f%% ", p * 100)));
			Cheloniculture.LOGGER.info("CHELO nest pool {} mother odds: {}", pool.asString(), odds);
			List<TurtleType> types = pool.types();
			check.accept(types.size() >= 3, pool + " pool: a choice of types, got " + types.size());
			for (TurtleType a : types) {
				check.accept(NurseryRealm.home(a) == pool.home && TurtleTypes.generation(a) <= pool.deepest(), pool + " pool: only types from there, not from the end of the tree, got " + a.id());
				check.accept(TurtleTypes.CROSSES.stream().noneMatch(c -> (c.a() == a || c.b() == a) && (c.result() == TurtleTypes.CHAOS || c.result() == TurtleTypes.ORDER)), pool + " pool: " + a.id() + " is not one cross from the top");
				for (TurtleType b : types) check.accept(Genetics.typeOdds(a, b, 1).keySet().stream().allMatch(t -> NurseryRealm.home(t) == pool.home), pool + " pool: " + a.id() + " x " + b.id() + " only hatches types from there");
			}
			for (int i = 0; i < 500; i++) {
				var p = NestEggs.roll(pool, r);
				check.accept(types.contains(p.mother().turtleType()) && types.contains(p.father().turtleType()) && !p.mother().bred(), pool + " pool: rolls wild parents of its own");
				// home for the clutch, so an incubator there (or with a sample from there) hatches it at full speed
				check.accept(pool.home.growth(NurseryRealm.home(p.mother().turtleType(), p.father().turtleType())) == 1, pool + " clutches hatch in an incubator of their own dimension");
			}
			// put on sand, the egg hatches one of its parents' kind, whatever the dimension
			BlockPos nest = base.up(2);
			world.setBlockState(nest.down(), Blocks.SAND.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(nest, Blocks.TURTLE_EGG.getDefaultState(), Block.NOTIFY_LISTENERS);
			var parents = NestEggs.roll(pool, r);
			TurtleHooks.onEggPlaced(world, nest, NestEggs.egg(parents, 1));
			TurtleEntity baby = net.minecraft.entity.EntityType.TURTLE.create(world, net.minecraft.entity.SpawnReason.BREEDING);
			baby.setBreedingAge(-24000);
			baby.setHomePos(nest);
			baby.refreshPositionAndAngles(nest.getX() + .5, nest.getY(), nest.getZ() + .5, 0, 0);
			world.spawnEntity(baby);
			Genome g = TurtleHooks.genomeOf(baby);
			check.accept(g != null && (g.type().equals(parents.mother().type()) || g.type().equals(parents.father().type())), pool + " egg on sand hatches its parents' kind, got " + (g == null ? null : g.type()));
			baby.discard();
			clear(world, base);
		}
	}

	// ---- in the real dimensions -----------------------------------------------------------------------------------

	/** Prints CHELO_WORLDGEN PASS/FAIL; {@code ./dev worldgen} runs it. */
	static int worldgen(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		Sections section = new Sections(Cheloniculture.LOGGER, "cheloniculture worldgen", check);
		for (Kind kind : KINDS) section.run(kind.asString(), () -> natural(src.getServer().getWorld(NestCommands.dimension(kind.asString())), kind, check));
		String result = failures.isEmpty() ? "CHELO_WORLDGEN PASS (" + checks[0] + " checks)" : "CHELO_WORLDGEN FAIL: " + String.join("; ", failures.stream().distinct().limit(10).toList());
		Cheloniculture.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	/** How far the survey looks, in chunks from its middle, and how many of the nests it finds are built and looked at. */
	private static final int SURVEY = 48, LOOK = 4;

	private static void natural(ServerWorld world, Kind kind, BiConsumer<Boolean, String> check) {
		boolean end = kind == Kind.END_NEST;
		ChunkPos middle = end ? new ChunkPos(1600 >> 4, 0) : new ChunkPos(0, 0);
		List<BlockPos> spots = survey(world, kind, middle);
		Cheloniculture.LOGGER.info("CHELO {}: {} spots within {} blocks of {} {}, nearest {}", kind.asString(), spots.size(), SURVEY * 16, middle.getStartX(), middle.getStartZ(),
			spots.isEmpty() ? "none" : spots.getFirst().toShortString());
		check.accept(spots.size() >= 3, kind + ": a few within " + SURVEY * 16 + " blocks, got " + spots.size());
		int built = 0;
		for (BlockPos origin : spots.subList(0, Math.min(LOOK, spots.size()))) {
			for (ChunkPos c : ChunkPos.stream(new ChunkPos(origin), new ChunkPos(origin.add(4, 0, 4))).toList()) world.getChunk(c.x, c.z);
			Nest nest = Nest.read(world, kind, origin);
			if (nest.finds() == 0) { Cheloniculture.LOGGER.info("CHELO {} at {} was given up: a cave or something else in the way", kind.asString(), origin.toShortString()); continue; }
			built++;
			check.accept(nest.loot() && nest.trouble().isEmpty() && nest.finds() <= 2 && nest.heap() >= 1, kind + " at " + origin.toShortString() + " is whole, got " + nest);
			if (end) {
				check.accept(Math.hypot(origin.getX(), origin.getZ()) > 900, "no nest under the main island, got " + origin.toShortString());
				boolean open = true, rock = true;
				for (int i = 3; i <= 5; i++) open &= world.getBlockState(origin.add(2, -i, 2)).isAir();
				for (int i = 1; i <= 5; i++) rock &= !world.getBlockState(origin.add(2, i, 2)).isAir();
				check.accept(open && rock, "an End nest hangs under rock with open air below, at " + origin.toShortString());
			} else {
				check.accept(world.getBiome(origin).matchesKey(net.minecraft.world.biome.BiomeKeys.SOUL_SAND_VALLEY), "a soul nest lies in a soul sand valley, got " + world.getBiome(origin).getIdAsString());
				boolean open = true, dry = true;
				for (int i = 3; i <= 5; i++) open &= world.getBlockState(origin.add(2, i, 2)).isAir();
				for (BlockPos p : BlockPos.iterate(origin, origin.add(4, 2, 4))) dry &= world.getFluidState(p).isEmpty();
				check.accept(open && dry, "a soul nest lies in the open and out of the lava, at " + origin.toShortString());
			}
			if (built == 1) { // where /cheloniculture visit puts you
				BlockPos feet = NestCommands.stand(world, kind, origin);
				check.accept(world.isAir(feet) && world.isAir(feet.up()) && !world.getBlockState(feet.down()).getCollisionShape(world, feet.down()).isEmpty(), kind + ": a safe place to stand beside it, at " + feet.toShortString());
				if (end) for (int x = 1; x <= 3; x++) check.accept(!world.isAir(origin.add(x, -5, 2)) && world.isAir(origin.add(x, -4, 2)), "a floor right under the finds, four blocks below them");
			}
		}
		check.accept(built > 0, kind + ": at least one of the nearest " + LOOK + " was built");
	}

	/** Where the structure would start around a chunk, nearest first, worked out from noise alone: no chunk is made. */
	private static List<BlockPos> survey(ServerWorld world, Kind kind, ChunkPos middle) {
		var registries = world.getRegistryManager();
		var set = registries.getOrThrow(RegistryKeys.STRUCTURE_SET).get(Identifier.of(Cheloniculture.MOD_ID, SETS.get(kind)));
		var structure = (RuinStructure) set.structures().getFirst().structure().value();
		var placement = (RandomSpreadStructurePlacement) set.placement();
		var manager = world.getChunkManager();
		List<BlockPos> out = new ArrayList<>();
		int step = placement.getSpacing();
		for (int x = middle.x - SURVEY; x <= middle.x + SURVEY; x += step) for (int z = middle.z - SURVEY; z <= middle.z + SURVEY; z += step) {
			ChunkPos at = placement.getStartChunk(world.getSeed(), x, z);
			structure.getValidStructurePosition(new Structure.Context(registries, manager.getChunkGenerator(), manager.getChunkGenerator().getBiomeSource(), manager.getNoiseConfig(),
				world.getStructureTemplateManager(), world.getSeed(), at, world, structure.getValidBiomes()::contains)).ifPresent(p -> out.add(p.position()));
		}
		BlockPos center = new BlockPos(middle.getStartX(), 0, middle.getStartZ());
		out.sort(java.util.Comparator.comparingDouble(p -> p.withY(0).getSquaredDistance(center)));
		return out;
	}

	private NestChecks() {}
}
