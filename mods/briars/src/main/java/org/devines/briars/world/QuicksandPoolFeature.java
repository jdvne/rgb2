package org.devines.briars.world;

import com.mojang.serialization.Codec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.feature.DefaultFeatureConfig;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.util.FeatureContext;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * A quicksand pool: a rounded blob level with the ground, {@link Thorns#POOL_DEPTH} deep in the middle and a block less
 * around the rim. It only takes ground that is flat there, keeps solid blocks on every side and underneath, and stays out
 * of anything with a tree, water or a cave against it: columns that don't fit are left out, and too small a pool isn't
 * made at all. Part of its edge is always level with it, so there is a way out. Runs before trees and plants grow.
 */
public class QuicksandPoolFeature extends Feature<DefaultFeatureConfig> {
	public QuicksandPoolFeature(Codec<DefaultFeatureConfig> codec) { super(codec); }

	@Override
	public boolean generate(FeatureContext<DefaultFeatureConfig> context) {
		StructureWorldAccess world = context.getWorld();
		if (!world.toServerWorld().getGameRules().getBoolean(Briars.QUICKSAND)) return false;
		Random random = context.getRandom();
		for (int i = 0; i < Thorns.POOL_TRIES; i++) { // jungles are hilly: look for a flat spot nearby
			int s = i == 0 ? 0 : Thorns.POOL_SEARCH;
			BlockPos at = context.getOrigin().add(random.nextBetween(-s, s), 3, random.nextBetween(-s, s));
			for (int down = 0; down < 8; down++, at = at.down()) {
				if (!surface(world, at)) continue;
				if (generate(world, at, random)) return true;
				break;
			}
		}
		return false;
	}

	/** Makes a pool whose top layer is at {@code center}'s height, if one fits. Reaches at most 6 blocks out. */
	public static boolean generate(StructureWorldAccess world, BlockPos center, Random random) {
		double rx = Thorns.POOL_RADIUS_MIN + random.nextDouble() * (Thorns.POOL_RADIUS_MAX - Thorns.POOL_RADIUS_MIN);
		double rz = Thorns.POOL_RADIUS_MIN + random.nextDouble() * (Thorns.POOL_RADIUS_MAX - Thorns.POOL_RADIUS_MIN);
		double turn = random.nextDouble() * Math.PI * 2;
		Map<BlockPos, Integer> depth = new HashMap<>(); // top block of each column -> how many blocks deep
		for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
			double wobble = 1 + 0.18 * Math.sin(3 * Math.atan2(z, x) + turn);
			double d = Math.sqrt(x * x / (rx * rx) + z * z / (rz * rz)) / wobble;
			BlockPos top = center.add(x, 0, z);
			if (d <= 1 && surface(world, top)) depth.put(top, d < 0.6 ? Thorns.POOL_DEPTH : Thorns.POOL_DEPTH - 1);
		}
		// taking a column out can open up its neighbors, so repeat until every one left is sealed
		while (depth.entrySet().removeIf(e -> !sealed(world, depth, e.getKey(), e.getValue()))) {}
		Set<BlockPos> pool = largestPart(depth.keySet());
		if (pool.size() < Thorns.POOL_MIN_COLUMNS || exits(world, pool) < Thorns.POOL_MIN_EXITS) return false;
		for (BlockPos top : pool) {
			for (int up = 2; up >= 1; up--) // the plants on it (a tall one's upper half first)
				if (!world.getBlockState(top.up(up)).isAir() && plant(world.getBlockState(top.up(up)))) world.setBlockState(top.up(up), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (int i = 0; i < depth.get(top); i++) world.setBlockState(top.down(i), ModBlocks.QUICKSAND.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		return true;
	}

	/** Bare or grassy earth with nothing but air or small plants on it. */
	private static boolean surface(StructureWorldAccess world, BlockPos top) {
		return world.getBlockState(top).isIn(BlockTags.DIRT) && world.getBlockState(top).isOpaqueFullCube() && plant(world.getBlockState(top.up()));
	}

	/** Air, or a plant small enough to be swallowed: nothing solid, no water, no vines hanging from a tree. */
	private static boolean plant(BlockState state) {
		return state.isAir() || state.isReplaceable() && state.getFluidState().isEmpty() && !state.isIn(BlockTags.CLIMBABLE);
	}

	private static boolean natural(BlockState state) { return state.isIn(BlockTags.DIRT) || state.isIn(BlockTags.BASE_STONE_OVERWORLD); }

	private static boolean sealed(StructureWorldAccess world, Map<BlockPos, Integer> depth, BlockPos top, int deep) {
		for (int i = 0; i < deep; i++) {
			BlockPos p = top.down(i);
			if (!natural(world.getBlockState(p))) return false;
			for (Direction d : Direction.Type.HORIZONTAL) {
				if (depth.getOrDefault(top.offset(d), 0) <= i && !world.getBlockState(p.offset(d)).isOpaqueFullCube()) return false;
				if (i == 0 && !world.getFluidState(p.offset(d).up()).isEmpty()) return false;
			}
		}
		return world.getBlockState(top.down(deep)).isOpaqueFullCube();
	}

	private static Set<BlockPos> largestPart(Set<BlockPos> columns) {
		Set<BlockPos> left = new HashSet<>(columns), best = Set.of();
		while (!left.isEmpty()) {
			Set<BlockPos> part = new HashSet<>();
			ArrayDeque<BlockPos> next = new ArrayDeque<>(Set.of(left.iterator().next()));
			while (!next.isEmpty()) {
				BlockPos p = next.poll();
				if (!left.remove(p)) continue;
				part.add(p);
				for (Direction d : Direction.Type.HORIZONTAL) next.add(p.offset(d));
			}
			if (part.size() > best.size()) best = part;
		}
		return best;
	}

	/** Blocks around the pool, level with it, that you can climb out onto. */
	private static int exits(StructureWorldAccess world, Set<BlockPos> pool) {
		Set<BlockPos> banks = new HashSet<>();
		for (BlockPos p : pool) for (Direction d : Direction.Type.HORIZONTAL) {
			BlockPos bank = p.offset(d);
			if (!pool.contains(bank) && plant(world.getBlockState(bank.up())) && plant(world.getBlockState(bank.up(2)))) banks.add(bank);
		}
		return banks.size();
	}
}
