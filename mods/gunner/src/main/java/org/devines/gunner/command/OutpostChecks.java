package org.devines.gunner.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.loot.context.LootWorldContext;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModItems;
import org.devines.gunner.Tuning;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.ModMobs;
import org.devines.gunner.world.ModStructures;
import org.devines.gunner.world.Outpost;
import org.devines.gunner.world.OutpostLayout;
import org.devines.gunner.world.OutpostLayout.Variant;
import org.devines.gunner.world.OutpostPiece;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** The Outposts' part of {@link Selftest}, and of {@link WorldgenChecks}. */
final class OutpostChecks {
	private final ServerWorld world;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	OutpostChecks(ServerWorld world, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.here = here;
		this.check = check;
	}

	void run() {
		layouts();
		for (Variant v : Variant.values()) build(v, v == Variant.RADIO ? BlockRotation.NONE : v == Variant.DEPOT ? BlockRotation.CLOCKWISE_180 : BlockRotation.CLOCKWISE_90);
		crates();
		var biomes = world.getRegistryManager().getOrThrow(RegistryKeys.BIOME);
		for (var biome : biomes.getOrThrow(BiomeTags.IS_OVERWORLD)) {
			boolean sea = biome.isIn(BiomeTags.IS_OCEAN) || biome.isIn(BiomeTags.IS_RIVER) || biome.matchesKey(BiomeKeys.DRIPSTONE_CAVES) || biome.matchesKey(BiomeKeys.LUSH_CAVES) || biome.matchesKey(BiomeKeys.DEEP_DARK);
			check.accept(biome.isIn(ModStructures.HAS_OUTPOST) != sea, biome.getIdAsString() + (sea ? " has no Outposts" : " is land, so it has Outposts"));
		}
		var sets = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET);
		var ours = (RandomSpreadStructurePlacement) sets.get(Gunner.id("outposts")).placement();
		var theirs = (RandomSpreadStructurePlacement) sets.getOrThrow(net.minecraft.structure.StructureSetKeys.PILLAGER_OUTPOSTS).value().placement();
		check.accept(ours.getSpacing() == theirs.getSpacing() && ours.getSeparation() == theirs.getSeparation(), "Outposts are as far apart as Pillager Outposts");
		long seed = world.getSeed();
		int a = 0, b = 0;
		for (int x = 0; x < 120; x++) for (int z = 0; z < 120; z++) {
			if (ours.applyFrequencyReduction(x, z, seed)) a++;
			if (theirs.applyFrequencyReduction(x, z, seed)) b++;
		}
		check.accept(a == b, "and as often there, got " + a + " and " + b);
		check.accept(Outpost.distance(new BlockBox(1200, 60, -1700, 1224, 80, -1600)) == 2000, "distance is from the nearest block");
	}

	/** Every seed's Outpost has room for its garrison, ways to its crates, and nothing outside the yard at ground level. */
	private void layouts() {
		for (Variant v : Variant.values()) for (long seed = 0; seed < 60; seed++) {
			OutpostLayout.Plan plan = OutpostLayout.plan(v, seed);
			String name = v.asString() + " " + seed;
			Map<BlockPos, BlockState> b = plan.blocks();
			for (OutpostLayout.Post p : plan.posts()) check.accept(open(b, p.at()) && open(b, p.at().up()) && solid(b, p.at().down()), name + " has room for a Doglin at " + p.at() + ", got " + b.get(p.at()) + " under " + b.get(p.at().up()));
			for (OutpostLayout.Crate c : plan.crates()) check.accept(b.get(c.at()).isOf(Blocks.BARREL) && open(b, c.at().up()), name + " has a crate that opens at " + c.at() + ", got " + b.get(c.at()) + " under " + b.get(c.at().up()));
			check.accept(plan.posts().size() == 8 && plan.posts().stream().filter(OutpostLayout.Post::holds).count() == 1, name + " has 8 Doglins, one of them up a tower");
			check.accept(plan.crates().stream().filter(OutpostLayout.Crate::weapons).count() == 1 && plan.crates().size() >= 4, name + " has a crate of weapons and at least three of ammunition");
			check.accept(b.keySet().stream().allMatch(p -> p.getY() >= 0 && p.getY() <= OutpostLayout.TOP && Math.abs(p.getX()) <= OutpostLayout.WIDE && Math.abs(p.getZ()) <= OutpostLayout.WIDE && (p.getY() > 4 || OutpostLayout.inside(p.getX(), p.getZ()))), name + " keeps to its yard");
		}
	}

	private static boolean open(Map<BlockPos, BlockState> b, BlockPos p) { BlockState s = b.get(p); return s == null || s.isAir() || s.isOf(Blocks.WHITE_CARPET) || s.isOf(Blocks.GREEN_CARPET); }
	private static boolean solid(Map<BlockPos, BlockState> b, BlockPos p) { BlockState s = b.get(p); return s != null && !s.isAir(); }

	/** On a slope of stone, in pieces as chunks would. */
	private void build(Variant v, BlockRotation turn) {
		BlockPos origin = here.add(0, -20, 40);
		BlockBox all = BlockBox.create(origin.add(-14, -14, -14), origin.add(14, OutpostLayout.TOP + 1, 14));
		try {
			for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) for (int y = -13; y <= x / 4; y++) if (y > x / 4 - 3) world.setBlockState(origin.add(x, y, z), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			OutpostPiece piece = new OutpostPiece(v, origin, turn, 85 + v.ordinal());
			for (int cx = (origin.getX() - 14) >> 4; cx <= (origin.getX() + 14) >> 4; cx++) for (int cz = (origin.getZ() - 14) >> 4; cz <= (origin.getZ() + 14) >> 4; cz++) {
				ChunkPos c = new ChunkPos(cx, cz);
				piece.build(world, new BlockBox(c.getStartX(), world.getBottomY(), c.getStartZ(), c.getEndX(), world.getTopYInclusive(), c.getEndZ()));
			}
			int wrong = 0, bare = 0;
			List<String> changed = new ArrayList<>();
			for (var e : piece.plan().blocks().entrySet()) if (!e.getValue().isAir()) {
				BlockPos at = piece.toWorld(e.getKey());
				BlockState want = e.getValue().rotate(turn), is = world.getBlockState(at);
				if (!is.equals(want)) wrong++;
				// but for the fence, which may take hold of the ground outside
				boolean within = Direction.Type.HORIZONTAL.stream().allMatch(d -> OutpostLayout.inside(e.getKey().getX() + d.getOffsetX(), e.getKey().getZ() + d.getOffsetZ()));
				if (within && !Block.postProcessState(is, world, at).equals(is)) changed.add(is + " at " + e.getKey());
				if (e.getKey().getY() == 0 && world.getBlockState(at.down()).isAir()) bare++;
			}
			check.accept(wrong == 0, v.asString() + " is built whole, " + wrong + " blocks wrong");
			check.accept(changed.isEmpty(), v.asString() + " looks the same after a neighbor changes, but not " + changed);
			check.accept(bare == 0, v.asString() + " has ground under its yard, not under " + bare);
			List<Doglin> garrison = world.getEntitiesByClass(Doglin.class, Box.enclosing(origin.add(-14, 0, -14), origin.add(14, 20, 14)), e -> true);
			check.accept(garrison.size() == 8 && garrison.stream().allMatch(d -> d.isPersistent() && d.post() != null && Gun.of(d.getMainHandStack()) != null && world.isSpaceEmpty(d)), v.asString() + " has 8 armed Doglins who stay, got " + garrison.size());
			int opened = 0;
			for (OutpostLayout.Crate c : piece.plan().crates()) if (world.getBlockEntity(piece.toWorld(c.at())) instanceof BarrelBlockEntity barrel) {
				var table = barrel.getLootTable();
				if (table == (c.weapons() ? OutpostPiece.WEAPONS : OutpostPiece.AMMO) && barrel.hasCustomName()) opened++;
			}
			check.accept(opened == piece.plan().crates().size(), v.asString() + "'s crates are stocked, got " + opened);
		} finally {
			for (Entity e : world.getOtherEntities(null, Box.enclosing(origin.add(-16, -14, -16), origin.add(16, 24, 16)))) if (!e.isPlayer()) e.discard();
			for (BlockPos p : BlockPos.iterate(all.getMinX(), all.getMinY() - 2, all.getMinZ(), all.getMaxX(), all.getMaxY(), all.getMaxZ())) if (!world.getBlockState(p).isAir()) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		}
	}

	private void crates() {
		var context = new LootWorldContext.Builder(world).add(LootContextParameters.ORIGIN, here.toCenterPos()).build(LootContextTypes.CHEST);
		Map<Boolean, Integer> guns = new HashMap<>();
		for (boolean weapons : new boolean[]{false, true}) for (long seed = 1; seed <= 50; seed++) {
			List<ItemStack> got = world.getServer().getReloadableRegistries().getLootTable(weapons ? OutpostPiece.WEAPONS : OutpostPiece.AMMO).generateLoot(context, seed);
			guns.merge(weapons, (int) got.stream().filter(s -> Gun.of(s) != null).count(), Integer::sum);
			check.accept(got.stream().anyMatch(s -> ModItems.AMMO.containsValue(s.getItem())), "there is ammunition in every crate, got " + got);
		}
		check.accept(guns.get(true) == 50 && guns.get(false) == 0, "and a gun in every crate of weapons, got " + guns);
	}

	/** In the real world: where they are, and one of them with everything in it. */
	static void worldgen(ServerWorld world, BiConsumer<Boolean, String> check) {
		var generator = world.getChunkManager().getChunkGenerator();
		var calculator = world.getChunkManager().getStructurePlacementCalculator();
		var structure = (Outpost) world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(ModStructures.OUTPOST_KEY).value();
		var placement = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET).get(Gunner.id("outposts")).placement();
		int sites = 0, near = 0;
		List<String> bare = new ArrayList<>();
		Map<Variant, Integer> found = new HashMap<>();
		for (int x = -320; x <= 320; x++) for (int z = -320; z <= 320; z++) {
			if (!placement.shouldGenerate(calculator, x, z)) continue;
			var start = structure.createStructureStart(world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(ModStructures.OUTPOST_KEY), world.getRegistryKey(), world.getRegistryManager(), generator, generator.getBiomeSource(), calculator.getNoiseConfig(), world.getStructureTemplateManager(), world.getSeed(), new ChunkPos(x, z), 0, world,
				biome -> biome.isIn(ModStructures.HAS_OUTPOST));
			if (Math.hypot(x * 16, z * 16) > Tuning.OUTPOST_DISTANCE + 40) {
				ChunkPos c = new ChunkPos(x, z);
				int cx = c.getCenterX(), cz = c.getCenterZ(), y = generator.getHeightInGround(cx, cz, Heightmap.Type.OCEAN_FLOOR_WG, world, calculator.getNoiseConfig());
				boolean dry = y == generator.getHeightInGround(cx, cz, Heightmap.Type.WORLD_SURFACE_WG, world, calculator.getNoiseConfig());
				if (dry && generator.getBiomeSource().getBiome(cx >> 2, y >> 2, cz >> 2, calculator.getNoiseConfig().getMultiNoiseSampler()).isIn(ModStructures.HAS_OUTPOST)) {
					sites++;
					if (!start.hasChildren()) bare.add(cx + " " + cz);
				}
			}
			if (!start.hasChildren()) continue;
			OutpostPiece piece = (OutpostPiece) start.getChildren().getFirst();
			found.merge(piece.variant(), 1, Integer::sum);
			if (Outpost.distance(piece.getBoundingBox()) < Tuning.OUTPOST_DISTANCE) near++;
		}
		int all = found.values().stream().mapToInt(Integer::intValue).sum();
		Gunner.LOGGER.info("outposts within 320 chunks: {}, {} dry sites, none at {}", found, sites, bare);
		check.accept(near == 0, "no Outpost is within " + Tuning.OUTPOST_DISTANCE + " blocks of 0, 0, got " + near);
		check.accept(all >= sites * 0.7 && found.size() == 3, "most sites on land have one, and there are all three, got " + found + " at " + sites);

		BlockPos at = GunnerCommand.nearestOutpost(world, BlockPos.ORIGIN);
		check.accept(at != null, "the nearest can be found");
		if (at == null) return;
		ChunkPos c = new ChunkPos(at);
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) world.getChunk(c.x + x, c.z + z);
		var start = world.getStructureAccessor().getStructureStarts(c, s -> s == structure).stream().findFirst().orElse(null);
		check.accept(start != null, "it is where it was found, at " + at);
		if (start == null) return;
		OutpostPiece piece = (OutpostPiece) start.getChildren().getFirst();
		int wrong = 0;
		for (var e : piece.plan().blocks().entrySet()) if (e.getKey().getY() > 0 && !e.getValue().isAir() && !world.getBlockState(piece.toWorld(e.getKey())).isOf(e.getValue().getBlock())) wrong++;
		check.accept(wrong < 12, "it is built whole, " + wrong + " blocks missing at " + piece.origin());
		long crates = piece.plan().crates().stream().filter(k -> world.getBlockEntity(piece.toWorld(k.at())) instanceof BarrelBlockEntity b && b.getLootTable() != null).count();
		check.accept(crates == piece.plan().crates().size(), "its crates are stocked, got " + crates);
		var spawns = generator.getEntitySpawnList(world.getBiome(piece.origin()), world.getStructureAccessor(), net.minecraft.entity.SpawnGroup.MONSTER, piece.origin().up(2));
		check.accept(spawns.getEntries().size() == 1 && spawns.getEntries().getFirst().type == ModMobs.DOGLIN, "only Doglins spawn in it, got " + spawns.getEntries());
		Gunner.LOGGER.info("looked at the {} at {}", piece.variant(), piece.origin());
	}
}
