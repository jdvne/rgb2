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
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.poi.PointOfInterest;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;
import org.devines.paratech.thaumaturgy.OrangeMote;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Flat on a wall, like a ladder. Nothing breaks it, but it goes with the block behind it. Whoever so much as glances at it gets its cognitohazard, if it does anything to their kind. */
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

	/**
	 * The hazards of the glyphs (and orange motes) in this creature's view, of those {@code wanted}: in range, not too far from the crosshair, and in
	 * plain sight. The Blindness effect keeps all of them out; the cognitohazard only those further off. The world keeps a list of glyphs (as points of interest), so this only looks at glyphs, never through all the blocks.
	 */
	public static Set<Cognitohazard> seenBy(ServerWorld world, LivingEntity entity, Predicate<Cognitohazard> wanted) {
		Set<Cognitohazard> seen = EnumSet.noneOf(Cognitohazard.class);
		if (entity.hasStatusEffect(StatusEffects.BLINDNESS) || Arrays.stream(Cognitohazard.values()).noneMatch(wanted)) return seen;
		Vec3d eye = entity.getEyePos(), look = entity.getRotationVec(1);
		// nobody sees past their own blindness
		double range = Cognitohazards.has(entity, Cognitohazard.BLINDNESS) ? Math.min(Tuning.HAZARD_SIGHT, Tuning.GLYPH_RANGE) : Tuning.GLYPH_RANGE;
		for (BlockPos pos : entity instanceof PlayerEntity ? near(world, eye, range) : MobGlyphs.near(world, eye, range)) {
			BlockState state = world.getBlockState(pos);
			if (!(state.getBlock() instanceof GlyphBlock glyph) || seen.contains(glyph.hazard) || !wanted.test(glyph.hazard)) continue;
			Direction out = state.get(FACING);
			Vec3d middle = Vec3d.ofCenter(pos).offset(out, -0.4), way = middle.subtract(eye);
			if (way.dotProduct(Vec3d.of(out.getVector())) >= 0 || way.length() > range || way.normalize().dotProduct(look) < Math.cos(Math.toRadians(Tuning.GLYPH_VIEW))) continue;
			// any part of it will do: the middle, or near a corner
			Vec3d side = Vec3d.of(out.rotateYClockwise().getVector()).multiply(0.35);
			for (Vec3d part : new Vec3d[]{middle, middle.add(side).add(0, 0.35, 0), middle.subtract(side).add(0, 0.35, 0), middle.add(side).add(0, -0.35, 0), middle.subtract(side).add(0, -0.35, 0)})
				if (clear(world, entity, eye, part)) { seen.add(glyph.hazard); break; }
		}
		// an orange mote counts as a glyph with no back
		if (wanted.test(Cognitohazard.BLIND_SPOT)) for (OrangeMote mote : world.getEntitiesByType(ModBlocks.ORANGE_MOTE, Box.of(eye, 2 * range, 2 * range, 2 * range), m -> true)) {
			Vec3d middle = mote.getBoundingBox().getCenter(), way = middle.subtract(eye);
			if (way.length() <= range && way.normalize().dotProduct(look) >= Math.cos(Math.toRadians(Tuning.GLYPH_VIEW)) && clear(world, entity, eye, middle)) seen.add(Cognitohazard.BLIND_SPOT);
		}
		return seen;
	}

	/** Every glyph in the loaded chunks this near. */
	public static List<BlockPos> near(ServerWorld world, Vec3d at, double range) { return near(at, range, (x, z) -> inChunk(world, x, z)); }

	interface Chunks { List<BlockPos> glyphs(int x, int z); }

	static List<BlockPos> near(Vec3d at, double range, Chunks chunks) {
		List<BlockPos> all = new ArrayList<>();
		for (int x = MathHelper.floor(at.x - range) >> 4; x <= MathHelper.floor(at.x + range) >> 4; x++) for (int z = MathHelper.floor(at.z - range) >> 4; z <= MathHelper.floor(at.z + range) >> 4; z++)
			all.addAll(chunks.glyphs(x, z));
		return all;
	}

	/** None if it isn't loaded. */
	static List<BlockPos> inChunk(ServerWorld world, int x, int z) {
		if (world.getChunkManager().getWorldChunk(x, z) == null) return List.of();
		return world.getPointOfInterestStorage().getInChunk(t -> t.value() == ModBlocks.GLYPH_POI, new ChunkPos(x, z), PointOfInterestStorage.OccupationStatus.ANY).map(PointOfInterest::getPos).toList();
	}

	/** Whether nothing solid is in between. Glass, plants, water and other glyphs hide nothing. */
	private static boolean clear(World world, LivingEntity entity, Vec3d eye, Vec3d end) {
		return BlockView.raycast(eye, end, world, (w, pos) -> {
			BlockState s = w.getBlockState(pos);
			if (s.isAir() || s.getBlock() instanceof GlyphBlock || s.getBlock() instanceof PaneBlock) return null;
			return s.getCameraCollisionShape(w, pos, ShapeContext.of(entity)).raycast(eye, end, pos) != null ? false : null;
		}, w -> true);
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
