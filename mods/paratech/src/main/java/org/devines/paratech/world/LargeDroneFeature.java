package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.util.math.random.RandomSeed;
import net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom;
import net.minecraft.world.Heightmap;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.mixin.ChunkGeneratorAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** A dead large drone, sunk into the surface (or the sea floor) with its dome showing. */
public class LargeDroneFeature extends Feature<DefaultFeatureConfig> {
	public static final GenerationStep.Feature STEP = GenerationStep.Feature.SURFACE_STRUCTURES;
	/** As in {@code placed_feature/dead_large_drone.json}: one chunk in this many tries. */
	private static final int CHANCE = 1_100;
	/** Most the ground may rise or fall under the head. */
	private static final int MAX_SLOPE = 4;

	public LargeDroneFeature() { super(DefaultFeatureConfig.CODEC); }

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		BlockPos at = context.getOrigin();
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int[] d : new int[][]{{0, 0}, {5, 0}, {-5, 0}, {0, 5}, {0, -5}}) {
			int y = world.getTopY(Heightmap.Type.OCEAN_FLOOR_WG, at.getX() + d[0], at.getZ() + d[1]) - 1;
			low = Math.min(low, y);
			high = Math.max(high, y);
		}
		if (high - low > MAX_SLOPE || low + Drones.LARGE_LOW <= world.getBottomY()) return false;
		place(world, at.withY(low), context.getRandom().nextLong());
		return true;
	}

	/** Put one in with its rim level with the ground block {@code at}. A claw over lower ground reaches down to it. */
	public static void place(StructureWorldAccess world, BlockPos at, long seed) {
		for (Map.Entry<BlockPos, BlockState> e : Drones.large(seed).entrySet()) {
			BlockPos p = at.add(e.getKey());
			world.setBlockState(p, e.getValue(), Block.NOTIFY_LISTENERS);
			if (e.getKey().getY() != Drones.LARGE_LOW) continue;
			for (int y = 1; y <= 4; y++) {
				BlockPos under = p.down(y);
				if (!world.getBlockState(under).getCollisionShape(world, under).isEmpty()) break;
				world.setBlockState(under, ModBlocks.DRONE_SHELL.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
	}

	/** The nearest drone, on the surface beside it. Features have no {@code /locate}, so this replays the dice worldgen rolls for each chunk. */
	@Nullable
	public static BlockPos find(ServerWorld world, BlockPos from, int chunks) {
		var placed = world.getRegistryManager().getOrThrow(RegistryKeys.PLACED_FEATURE).get(RegistryKey.of(RegistryKeys.PLACED_FEATURE, Paratech.id("dead_large_drone")));
		var steps = ((ChunkGeneratorAccessor) world.getChunkManager().getChunkGenerator()).paratech$features().get();
		if (placed == null || steps.size() <= STEP.ordinal() || !steps.get(STEP.ordinal()).features().contains(placed)) return null;
		int index = steps.get(STEP.ordinal()).indexMapping().applyAsInt(placed);
		ChunkPos home = new ChunkPos(from);
		ChunkRandom random = new ChunkRandom(new Xoroshiro128PlusPlusRandom(RandomSeed.getSeed()));
		for (int ring = 0; ring <= chunks; ring++) for (int x = -ring; x <= ring; x++) for (int z = -ring; z <= ring; z++) {
			if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
			ChunkPos c = new ChunkPos(home.x + x, home.z + z);
			random.setDecoratorSeed(random.setPopulationSeed(world.getSeed(), c.getStartX(), c.getStartZ()), index, STEP.ordinal());
			if (random.nextFloat() >= 1f / CHANCE) continue;
			BlockPos at = c.getStartPos().add(random.nextInt(16), 0, random.nextInt(16));
			world.getChunk(at);
			for (int y = world.getTopY(Heightmap.Type.WORLD_SURFACE, at.getX(), at.getZ()); y > world.getBottomY() + 8; y--)
				if (Drones.isDrone(world.getBlockState(at.withY(y)))) return world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, at.east(12));
		}
		return null;
	}
}
