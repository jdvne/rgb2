package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.briars.Briars;
import org.devines.briars.Bushwhacker;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;

/**
 * Kudzu that has lain on the ground a while builds up: first a kudzu mat (a thin tangle with leaves sticking up; you wade
 * through it), then a dense kudzu mat (half a block thick, but you sink into it a quarter of a block, and wading it is slow). Both kill the
 * grass under them (to rooted dirt), send fresh runners of kudzu to the spots around them, drop nothing without shears, and burn.
 * They only sit on blocks kudzu covers; take the ground away and they go too. Against a wall that kudzu has climbed (kudzu on the
 * wall above, or kudzu or a mat on top of it) the mat climbs its side of the wall too ({@link #NORTH} etc.), and a dense mat sends
 * runners up a bare wall beside it. {@code doKudzuSpread} stops all of it.
 */
public class KudzuMatBlock extends Block {
	public static final MapCodec<KudzuMatBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		com.mojang.serialization.Codec.BOOL.fieldOf("dense").forGetter(b -> b.dense), createSettingsCodec()).apply(i, KudzuMatBlock::new));
	private static final VoxelShape THIN = Block.createCuboidShape(0, 0, 0, 16, 3, 16);
	private static final VoxelShape THICK = Block.createCuboidShape(0, 0, 0, 16, 8, 16);
	/** A dense mat looks half a block thick but you sink into it: it only holds you up a quarter of a block. */
	private static final VoxelShape FOOTING = Block.createCuboidShape(0, 0, 0, 16, 4, 16);

	/** The mat climbs the wall on that side (see {@link #wallState}). */
	public static final BooleanProperty NORTH = Properties.NORTH, EAST = Properties.EAST, SOUTH = Properties.SOUTH, WEST = Properties.WEST;

	public final boolean dense;

	public KudzuMatBlock(boolean dense, Settings settings) {
		super(settings);
		this.dense = dense;
		setDefaultState(getDefaultState().with(NORTH, false).with(EAST, false).with(SOUTH, false).with(WEST, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(NORTH, EAST, SOUTH, WEST); }

	public static BooleanProperty wallProperty(Direction side) {
		return switch (side) {
			case NORTH -> NORTH;
			case EAST -> EAST;
			case SOUTH -> SOUTH;
			default -> WEST;
		};
	}

	/** {@code block}'s state for {@code pos}, climbing each wall beside it that kudzu has already climbed. */
	public static BlockState placed(Block block, WorldView world, BlockPos pos) {
		BlockState state = block.getDefaultState();
		for (Direction side : Direction.Type.HORIZONTAL) state = state.with(wallProperty(side), climbsWall(world, pos, side));
		return state;
	}

	/** A coverable wall beside the mat that kudzu has climbed: kudzu on it just above the mat, or kudzu or a mat on top of it. */
	public static boolean climbsWall(WorldView world, BlockPos pos, Direction side) {
		if (!coverableWall(world, pos, side)) return false;
		BlockState above = world.getBlockState(pos.up());
		if (above.isOf(ModBlocks.KUDZU) && KudzuBlock.hasDirection(above, side)) return true;
		BlockState onTop = world.getBlockState(pos.offset(side).up());
		return onTop.getBlock() instanceof KudzuMatBlock || onTop.isOf(ModBlocks.KUDZU) && KudzuBlock.hasDirection(onTop, Direction.DOWN);
	}

	private static boolean coverableWall(WorldView world, BlockPos pos, Direction side) {
		BlockPos wall = pos.offset(side);
		BlockState state = world.getBlockState(wall);
		return KudzuBlock.covers(state) && state.isSideSolidFullSquare(world, wall, side.getOpposite());
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) { return placed(this, ctx.getWorld(), ctx.getBlockPos()); }

	@Override
	protected MapCodec<KudzuMatBlock> getCodec() { return CODEC; }

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) { return dense ? THICK : THIN; }

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return dense ? FOOTING : VoxelShapes.empty();
	}

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		BlockState below = world.getBlockState(pos.down());
		return KudzuBlock.covers(below) && below.isSideSolidFullSquare(world, pos.down(), Direction.UP);
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction,
		BlockPos neighborPos, BlockState neighborState, Random random) {
		if (direction == Direction.DOWN) return canPlaceAt(state, world, pos) ? state : net.minecraft.block.Blocks.AIR.getDefaultState();
		// The wall beside us or the kudzu above changed: recheck the walls (the tops of the walls are diagonal, so random ticks catch those).
		return refreshWalls(state, world, pos);
	}

	private static BlockState refreshWalls(BlockState state, WorldView world, BlockPos pos) {
		for (Direction side : Direction.Type.HORIZONTAL) state = state.with(wallProperty(side), climbsWall(world, pos, side));
		return state;
	}

	@Override
	protected boolean hasRandomTicks(BlockState state) { return true; }

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		BlockState fresh = refreshWalls(state, world, pos);
		if (fresh != state) world.setBlockState(pos, state = fresh, NOTIFY_LISTENERS);
		if (!world.getGameRules().getBoolean(Briars.KUDZU_SPREADS)) return;
		if (random.nextInt(Thorns.KUDZU_ROOT_CHANCE) == 0) KudzuBlock.rootGround(world, pos);
		if (!dense && random.nextInt(Thorns.MAT_THICKEN_CHANCE) == 0) {
			world.setBlockState(pos, placed(ModBlocks.DENSE_KUDZU_MAT, world, pos), NOTIFY_ALL);
			return;
		}
		if (random.nextInt(Thorns.MAT_SEED_CHANCE) == 0 && KudzuBlock.underSky(world, pos)) {
			if (dense && climb(world, pos, Direction.Type.HORIZONTAL.random(random))) return;
			seedNeighbor(world, pos, random);
		}
	}

	/** A dense mat against a bare wall sends kudzu up it: onto the wall just above the mat. Returns whether it grew. */
	public static boolean climb(ServerWorld world, BlockPos pos, Direction side) {
		if (!coverableWall(world, pos, side) || !coverableWall(world, pos.up(), side)) return false;
		BlockPos up = pos.up();
		BlockState there = world.getBlockState(up);
		if (!(there.isAir() || there.isOf(ModBlocks.KUDZU))) return false;
		BlockState kudzu = ((KudzuBlock) ModBlocks.KUDZU).withDirection(there, world, up, side);
		return kudzu != null && kudzu != there && world.setBlockState(up, kudzu, NOTIFY_ALL);
	}

	/** Sends a runner to a random side: fresh kudzu on the ground there, a step up or down if that is where the ground is. */
	public static boolean seedNeighbor(ServerWorld world, BlockPos pos, Random random) {
		BlockPos side = pos.offset(Direction.Type.HORIZONTAL.random(random));
		return KudzuBlock.seed(world, side) || KudzuBlock.seed(world, side.up()) || KudzuBlock.seed(world, side.down());
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		if (!dense && entity instanceof LivingEntity && entity.isOnGround() && !Bushwhacker.cutsThrough(entity, state))
			entity.setVelocity(entity.getVelocity().multiply(Thorns.MAT_SLOW, 1, Thorns.MAT_SLOW));
	}
}
