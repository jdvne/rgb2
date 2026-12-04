package org.devines.cheloniculture.automation;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.cheloniculture.block.IncubatorBlock;

import java.util.EnumMap;
import java.util.Map;

/** A glass tube. Small ones carry eggs and babies, large ones adults; both connect to their own size and to machines. */
public class TubeBlock extends BlockWithEntity implements net.minecraft.block.Waterloggable {
	/** Water around the tube (outside the glass), as for any waterloggable block. */
	public static final net.minecraft.state.property.BooleanProperty WATERLOGGED = net.minecraft.state.property.Properties.WATERLOGGED;
	/** Water inside the tube (a water bucket fills it, an empty one drains it): turtles swim through twice as fast. */
	public static final net.minecraft.state.property.BooleanProperty FILLED = net.minecraft.state.property.BooleanProperty.of("filled");
	/** What a side joins: nothing, another tube, or a machine (which gets a flange). */
	public enum Link implements StringIdentifiable {
		NONE, TUBE, FLANGE;
		@Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
	}

	public static final Map<Direction, EnumProperty<Link>> SIDES = new EnumMap<>(Direction.class);
	static {
		for (Direction d : Direction.values()) SIDES.put(d, EnumProperty.of(d.asString(), Link.class));
	}

	public final boolean small;

	public TubeBlock(boolean small, Settings settings) {
		super(settings);
		this.small = small;
		BlockState s = getStateManager().getDefaultState();
		for (EnumProperty<Link> p : SIDES.values()) s = s.with(p, Link.NONE);
		setDefaultState(s.with(WATERLOGGED, false).with(FILLED, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		for (EnumProperty<Link> p : SIDES.values()) builder.add(p);
		builder.add(WATERLOGGED, FILLED);
	}

	@Override
	protected MapCodec<TubeBlock> getCodec() { return createCodec(s -> new TubeBlock(small, s)); }

	Link link(BlockState other) {
		Block b = other.getBlock();
		if (Tubes.isTube(other, small)) return Link.TUBE;
		return b instanceof MachineBlock || b instanceof IncubatorBlock || TankParts.isPart(other) ? Link.FLANGE : Link.NONE;
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		return connected(ctx.getWorld(), ctx.getBlockPos())
			.with(WATERLOGGED, ctx.getWorld().getFluidState(ctx.getBlockPos()).getFluid() == net.minecraft.fluid.Fluids.WATER);
	}

	/** Ticks cargo spends crossing one tube block. */
	public static int ticksPerBlock(BlockState state) {
		return state.getBlock() instanceof TubeBlock && state.get(FILLED) ? TubeBlockEntity.TICKS_PER_BLOCK / 2 : TubeBlockEntity.TICKS_PER_BLOCK;
	}

	@Override
	protected net.minecraft.util.ActionResult onUseWithItem(net.minecraft.item.ItemStack stack, BlockState state, World world, BlockPos pos,
			net.minecraft.entity.player.PlayerEntity player, net.minecraft.util.Hand hand, net.minecraft.util.hit.BlockHitResult hit) {
		// fill or drain the inside; sneaking skips this, so a bucket then waterlogs or drains the outside as usual
		boolean fill = stack.isOf(net.minecraft.item.Items.WATER_BUCKET) && !state.get(FILLED);
		boolean drain = stack.isOf(net.minecraft.item.Items.BUCKET) && state.get(FILLED);
		if (!fill && !drain) return net.minecraft.util.ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (!world.isClient) {
			world.setBlockState(pos, state.with(FILLED, fill), Block.NOTIFY_ALL);
			player.setStackInHand(hand, net.minecraft.item.ItemUsage.exchangeStack(stack, player,
				new net.minecraft.item.ItemStack(fill ? net.minecraft.item.Items.BUCKET : net.minecraft.item.Items.WATER_BUCKET)));
			world.playSound(null, pos, fill ? net.minecraft.sound.SoundEvents.ITEM_BUCKET_EMPTY : net.minecraft.sound.SoundEvents.ITEM_BUCKET_FILL,
				net.minecraft.sound.SoundCategory.BLOCKS, 1f, 1f);
		}
		return net.minecraft.util.ActionResult.SUCCESS;
	}

	@Override
	protected net.minecraft.fluid.FluidState getFluidState(BlockState state) {
		return state.get(WATERLOGGED) ? net.minecraft.fluid.Fluids.WATER.getStill(false) : super.getFluidState(state);
	}

	/** This tube at {@code pos}, joined to its neighbors (also used by worldgen, which sends no neighbor updates). */
	public BlockState connected(BlockView world, BlockPos pos) {
		BlockState here = world.getBlockState(pos);
		BlockState s = getDefaultState().with(WATERLOGGED, here.isOf(this) && here.get(WATERLOGGED)).with(FILLED, here.isOf(this) && here.get(FILLED));
		for (Direction d : Direction.values()) s = s.with(SIDES.get(d), link(world.getBlockState(pos.offset(d))));
		return s;
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos,
			Direction direction, BlockPos neighborPos, BlockState neighborState, Random random) {
		if (state.get(WATERLOGGED)) tickView.scheduleFluidTick(pos, net.minecraft.fluid.Fluids.WATER, net.minecraft.fluid.Fluids.WATER.getTickRate(world));
		return state.with(SIDES.get(direction), link(neighborState));
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		double a = small ? 4 : 1, b = 16 - a;
		VoxelShape shape = Block.createCuboidShape(a, a, a, b, b, b);
		for (Direction d : Direction.values()) {
			if (state.get(SIDES.get(d)) == Link.NONE) continue;
			shape = VoxelShapes.union(shape, Block.createCuboidShape(
				d == Direction.WEST ? 0 : a, d == Direction.DOWN ? 0 : a, d == Direction.NORTH ? 0 : a,
				d == Direction.EAST ? 16 : b, d == Direction.UP ? 16 : b, d == Direction.SOUTH ? 16 : b));
		}
		return shape;
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new TubeBlockEntity(pos, state); }

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return validateTicker(type, ModAutomation.TUBE_BE, world.isClient ? TubeBlockEntity::clientTick : TubeBlockEntity::tick);
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld sw && world.getBlockEntity(pos) instanceof TubeBlockEntity t && t.cargo() != null) {
			MachineBlockEntity.spill(sw, pos, t.cargo());
		}
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
