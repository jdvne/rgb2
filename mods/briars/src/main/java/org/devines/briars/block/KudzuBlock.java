package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.Fertilizable;
import net.minecraft.block.MultifaceGrower;
import net.minecraft.block.MultifaceGrowthBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import net.minecraft.world.Heightmap;
import org.devines.briars.Briars;
import org.devines.briars.Bushwhacker;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;
import org.jetbrains.annotations.Nullable;

/**
 * Kudzu: a leafy cover, like glow lichen, on any side of a block. It climbs anything with a solid face, walls and roofs
 * you built included (not ice or magma: {@code #briars:kudzu_never_grows_on}), smothers grass and small plants, and spreads under open
 * sky ({@link #underSky}), never into water, on 1 in {@link Thorns#KUDZU_SPREAD_CHANCE} random ticks. {@code /gamerule doKudzuSpread false} stops it. Walking
 * through kudzu on the ground slows you, and grass it lies on dies into rooted dirt; it burns fast and drops nothing without shears.
 */
public class KudzuBlock extends MultifaceGrowthBlock implements Fertilizable {
	public static final MapCodec<KudzuBlock> CODEC = createCodec(KudzuBlock::new);
	private final MultifaceGrower grower = new MultifaceGrower(new Checker(this));

	public KudzuBlock(Settings settings) { super(settings); }

	@Override
	public MapCodec<KudzuBlock> getCodec() { return CODEC; }

	@Override
	public MultifaceGrower getGrower() { return grower; }

	/** Kudzu may cover this block (if it has a solid face, which the growth rules check): anything but {@code #briars:kudzu_never_grows_on}. */
	public static boolean covers(BlockState state) {
		return !state.isIn(ModBlocks.KUDZU_NEVER_GROWS_ON);
	}

	/** The one test every way of growing or placing kudzu goes through; {@code state} is what is at {@code pos} now. Never into water, or onto more sides under it. */
	@Override
	public boolean canGrowWithDirection(BlockView world, BlockState state, BlockPos pos, Direction direction) {
		return state.getFluidState().isEmpty() && super.canGrowWithDirection(world, state, pos, direction) && covers(world.getBlockState(pos.offset(direction)));
	}

	@Override
	protected boolean hasRandomTicks(BlockState state) { return true; }

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (!world.getGameRules().getBoolean(Briars.KUDZU_SPREADS)) return;
		if (drowned(state)) {
			if (random.nextInt(Thorns.KUDZU_DROWN_CHANCE) == 0) world.setBlockState(pos, state.getFluidState().getBlockState(), NOTIFY_ALL);
			return;
		}
		if (random.nextInt(Thorns.KUDZU_ROOT_CHANCE) == 0) rootGround(world, pos);
		if (random.nextInt(Thorns.KUDZU_THICKEN_CHANCE) == 0 && thicken(world, pos)) return;
		if (random.nextInt(Thorns.KUDZU_SPREAD_CHANCE) == 0) spread(world, pos, random, Thorns.KUDZU_SPREAD_TRIES);
	}

	/** Kudzu with water in its block: it can't grow there, but older worlds have some. It does nothing but die, leaving the water. */
	private static boolean drowned(BlockState state) { return !state.getFluidState().isEmpty(); }

	/** Any water that reaches kudzu washes it away, as it does vines and thin mats, rather than soaking it. */
	@Override
	public boolean canFillWithFluid(@Nullable PlayerEntity player, BlockView world, BlockPos pos, BlockState state, Fluid fluid) {
		return fluid.isIn(FluidTags.WATER);
	}

	@Override
	public boolean tryFillWithFluid(WorldAccess world, BlockPos pos, BlockState state, FluidState fluid) {
		if (!fluid.isIn(FluidTags.WATER)) return false;
		if (!world.isClient()) {
			world.setBlockState(pos, fluid.getBlockState(), NOTIFY_ALL);
			world.scheduleFluidTick(pos, fluid.getFluid(), fluid.getFluid().getTickRate(world));
		}
		return true;
	}

	/** Kudzu lying on the ground (that or a mat at {@code pos}) kills a grass block under it: its roots leave rooted dirt. */
	public static boolean rootGround(ServerWorld world, BlockPos pos) {
		BlockState here = world.getBlockState(pos);
		boolean onGround = here.isOf(ModBlocks.KUDZU) && hasDirection(here, Direction.DOWN) || here.getBlock() instanceof KudzuMatBlock;
		if (!onGround || !world.getBlockState(pos.down()).isOf(Blocks.GRASS_BLOCK)) return false;
		return world.setBlockState(pos.down(), Blocks.ROOTED_DIRT.getDefaultState(), NOTIFY_ALL);
	}

	/** Kudzu lying only on the ground builds up into a kudzu mat; returns whether it did. */
	public static boolean thicken(ServerWorld world, BlockPos pos) {
		BlockState here = world.getBlockState(pos);
		if (!here.isOf(ModBlocks.KUDZU) || !hasDirection(here, Direction.DOWN) || drowned(here)) return false;
		for (Direction d : DIRECTIONS) if (d != Direction.DOWN && hasDirection(here, d)) return false;
		BlockState mat = KudzuMatBlock.placed(ModBlocks.KUDZU_MAT, world, pos);
		return mat.canPlaceAt(world, pos) && world.setBlockState(pos, mat, NOTIFY_ALL);
	}

	/** Lays fresh kudzu on the ground at {@code pos} if it is open, under sky and on something kudzu covers. */
	public static boolean seed(ServerWorld world, BlockPos pos) {
		BlockState there = world.getBlockState(pos);
		if (!(there.isAir() || there.isReplaceable() && there.getFluidState().isEmpty() && !there.isIn(BlockTags.FIRE) && !there.isOf(ModBlocks.KUDZU))) return false;
		if (!underSky(world, pos)) return false;
		BlockState kudzu = ((KudzuBlock) ModBlocks.KUDZU).withDirection(Blocks.AIR.getDefaultState(), world, pos, Direction.DOWN);
		return kudzu != null && world.setBlockState(pos, kudzu, NOTIFY_ALL);
	}

	/** True for kudzu and both mats: everything that random-ticks as kudzu. */
	public static boolean isKudzu(BlockState state) {
		return state.isOf(ModBlocks.KUDZU) || state.getBlock() instanceof KudzuMatBlock;
	}

	/**
	 * Fast-forwards {@code rounds} random ticks for every kudzu and mat within {@code radius} (each gets one per round),
	 * exactly as the world would, gamerule included. For the tutorial, /briars spread and the self test.
	 */
	public static void fastForward(ServerWorld world, BlockPos center, int radius, int rounds) {
		for (int i = 0; i < rounds; i++) {
			java.util.List<BlockPos> all = new java.util.ArrayList<>();
			for (BlockPos p : BlockPos.iterate(center.add(-radius, -8, -radius), center.add(radius, 16, radius)))
				if (isKudzu(world.getBlockState(p))) all.add(p.toImmutable());
			for (BlockPos p : all) {
				BlockState s = world.getBlockState(p);
				if (isKudzu(s)) s.randomTick(world, p, world.getRandom());
			}
		}
	}

	/**
	 * Kudzu only spreads under open sky: nothing above it but air and leaves (and plants). Caves, overhangs and roofs stop
	 * it. A heightmap, not light, so it holds the moment blocks change.
	 */
	public static boolean underSky(WorldView world, BlockPos pos) {
		return pos.getY() + 1 >= world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ());
	}

	/** Tries to grow {@code tries} times from the kudzu at {@code pos} (if it is under open sky); returns how many grew. */
	public int spread(ServerWorld world, BlockPos pos, Random random, int tries) {
		if (!underSky(world, pos)) return 0;
		int grew = 0;
		for (int i = 0; i < tries; i++) {
			BlockState here = world.getBlockState(pos);
			if (!here.isOf(this) || drowned(here)) break;
			if (grower.grow(here, world, pos, random).isPresent()) grew++;
		}
		return grew;
	}

	/** One growth step, open sky or not, for world generation. */
	public boolean growOnce(WorldAccess world, BlockPos pos, Random random) {
		BlockState here = world.getBlockState(pos);
		return here.isOf(this) && grower.grow(here, world, pos, random).isPresent();
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		if (entity instanceof LivingEntity && entity.isOnGround() && hasDirection(state, Direction.DOWN) && !Bushwhacker.cutsThrough(entity, state))
			entity.setVelocity(entity.getVelocity().multiply(Thorns.KUDZU_SLOW, 1, Thorns.KUDZU_SLOW));
	}

	@Override
	protected boolean isTransparent(BlockState state) { return state.getFluidState().isEmpty(); }

	@Override
	public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) {
		return !drowned(state) && Direction.stream().anyMatch(d -> grower.canGrow(state, world, pos, d.getOpposite()));
	}

	@Override
	public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) { return true; }

	@Override
	public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) { grower.grow(state, world, pos, random); }

	/** Like lichen's, but kudzu also grows over grass, ferns and other plants you could place a block over (not fluids or fire). */
	private static class Checker extends MultifaceGrower.LichenGrowChecker {
		Checker(KudzuBlock kudzu) { super(kudzu); }

		@Override
		protected boolean canGrow(BlockView world, BlockPos pos, BlockPos growPos, Direction direction, BlockState state) {
			return super.canGrow(world, pos, growPos, direction, state)
				|| state.isReplaceable() && state.getFluidState().isEmpty() && !state.isIn(BlockTags.FIRE);
		}
	}
}
