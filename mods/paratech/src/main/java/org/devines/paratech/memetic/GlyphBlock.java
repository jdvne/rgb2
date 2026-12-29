package org.devines.paratech.memetic;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.Waterloggable;
import net.minecraft.entity.LivingEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.paratech.Tuning;
import org.jetbrains.annotations.Nullable;

/** Flat on a wall, like a ladder. Nothing breaks it, but it goes with the block behind it. Whoever looks at it gets its cognitohazard. */
public class GlyphBlock extends HorizontalFacingBlock implements Waterloggable {
	public static final BooleanProperty WATERLOGGED = Properties.WATERLOGGED;
	private static final VoxelShape NORTH = createCuboidShape(0, 0, 15, 16, 16, 16), SOUTH = createCuboidShape(0, 0, 0, 16, 16, 1),
		WEST = createCuboidShape(15, 0, 0, 16, 16, 16), EAST = createCuboidShape(0, 0, 0, 1, 16, 16);

	public final Cognitohazard hazard;

	public GlyphBlock(Settings settings, Cognitohazard hazard) {
		super(settings);
		this.hazard = hazard;
		setDefaultState(getDefaultState().with(FACING, Direction.NORTH).with(WATERLOGGED, false));
	}

	/** The glyph this creature is looking at, if any: in range, in the crosshairs, and in plain sight. */
	@Nullable
	public static Cognitohazard seenBy(World world, LivingEntity entity) {
		Vec3d eye = entity.getEyePos(), end = eye.add(entity.getRotationVec(1).multiply(Tuning.GLYPH_RANGE));
		// the first thing met: a glyph's hazard, or a wall, which isn't a glyph. Glass and plants don't hide one
		Block met = BlockView.raycast(eye, end, world, (w, pos) -> {
			BlockState s = w.getBlockState(pos);
			if (s.isAir()) return null;
			VoxelShape shape = s.getBlock() instanceof GlyphBlock ? s.getOutlineShape(w, pos) : s.getBlock() instanceof PaneBlock ? null : s.getCameraCollisionShape(w, pos, ShapeContext.of(entity));
			return shape != null && shape.raycast(eye, end, pos) != null ? s.getBlock() : null;
		}, w -> null);
		return met instanceof GlyphBlock glyph ? glyph.hazard : null;
	}

	@Override protected MapCodec<? extends HorizontalFacingBlock> getCodec() { return createCodec(s -> new GlyphBlock(s, hazard)); }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING, WATERLOGGED); }
	@Override protected FluidState getFluidState(BlockState state) { return state.get(WATERLOGGED) ? Fluids.WATER.getStill(false) : super.getFluidState(state); }

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return switch (state.get(FACING)) { case SOUTH -> SOUTH; case WEST -> WEST; case EAST -> EAST; default -> NORTH; };
	}

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		BlockPos wall = pos.offset(state.get(FACING).getOpposite());
		return world.getBlockState(wall).isSideSolidFullSquare(world, wall, state.get(FACING));
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction side, BlockPos neighborPos, BlockState neighborState, Random random) {
		if (side.getOpposite() == state.get(FACING) && !state.canPlaceAt(world, pos)) return Blocks.AIR.getDefaultState();
		if (state.get(WATERLOGGED)) tickView.scheduleFluidTick(pos, Fluids.WATER, Fluids.WATER.getTickRate(world));
		return super.getStateForNeighborUpdate(state, world, tickView, pos, side, neighborPos, neighborState, random);
	}

	@Nullable
	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		BlockState state = getDefaultState().with(WATERLOGGED, ctx.getWorld().getFluidState(ctx.getBlockPos()).getFluid() == Fluids.WATER);
		for (Direction d : ctx.getPlacementDirections())
			if (d.getAxis().isHorizontal() && state.with(FACING, d.getOpposite()).canPlaceAt(ctx.getWorld(), ctx.getBlockPos())) return state.with(FACING, d.getOpposite());
		return null;
	}
}
