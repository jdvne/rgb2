package org.devines.paratech.tube;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.paratech.ModBlocks;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * An item tube. It joins other tubes and any container on its six sides. An end at a container inserts until it is clicked,
 * then extracts. Using a tube filter puts it on the extracting end clicked, or else on the tube itself; sneak + use with
 * empty hands takes it back.
 */
public class TubeBlock extends BlockWithEntity {
	public static final MapCodec<TubeBlock> CODEC = createCodec(TubeBlock::new);
	public static final Map<Direction, EnumProperty<TubeEnd>> ENDS = new EnumMap<>(Direction.class);
	/** Some filter is fitted (drawn as a blue band). */
	public static final BooleanProperty FILTERED = BooleanProperty.of("filtered");
	private static final VoxelShape[] SHAPES = new VoxelShape[64];

	static {
		for (Direction d : Direction.values()) ENDS.put(d, EnumProperty.of(d.asString(), TubeEnd.class));
		for (int mask = 0; mask < 64; mask++) {
			VoxelShape s = Block.createCuboidShape(5, 5, 5, 11, 11, 11);
			for (Direction d : Direction.values()) if ((mask >> d.getId() & 1) == 1) {
				double[] lo = {5, 5, 5}, hi = {11, 11, 11};
				int a = d.getAxis().ordinal();
				if (d.getDirection() == Direction.AxisDirection.POSITIVE) hi[a] = 16; else lo[a] = 0;
				s = VoxelShapes.union(s, Block.createCuboidShape(lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]));
			}
			SHAPES[mask] = s;
		}
	}

	public TubeBlock(Settings settings) {
		super(settings);
		BlockState s = getDefaultState().with(FILTERED, false);
		for (EnumProperty<TubeEnd> p : ENDS.values()) s = s.with(p, TubeEnd.NONE);
		setDefaultState(s);
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { ENDS.values().forEach(builder::add); builder.add(FILTERED); }
	@Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }
	@Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new TubeBlockEntity(pos, state); }

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return world.isClient || !ENDS.values().stream().anyMatch(p -> state.get(p) == TubeEnd.EXTRACT) ? null
			: (w, p, s, be) -> ((TubeBlockEntity) be).serverTick((ServerWorld) w);
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		int mask = 0;
		for (Direction d : Direction.values()) if (state.get(ENDS.get(d)) != TubeEnd.NONE) mask |= 1 << d.getId();
		return SHAPES[mask];
	}

	// ---- connections ---------------------------------------------------------------------------------------------

	/** Worked by hand only: it has no slots for a tube, so none ends at it. */
	private static boolean shuns(BlockState state) { return state.isOf(ModBlocks.RECONSTITUTION_TABLE); }

	private static TubeEnd endAt(World world, BlockPos pos, Direction side, TubeEnd now) {
		BlockPos to = pos.offset(side);
		if (!world.isPosLoaded(to)) return now;
		if (world.getBlockState(to).getBlock() instanceof TubeBlock) return TubeEnd.TUBE;
		if (shuns(world.getBlockState(to)) || ItemStorage.SIDED.find(world, to, side.getOpposite()) == null) return TubeEnd.NONE;
		return now == TubeEnd.EXTRACT ? now : TubeEnd.INSERT;
	}

	private static BlockState connected(BlockState state, World world, BlockPos pos) {
		for (Direction d : Direction.values()) state = state.with(ENDS.get(d), endAt(world, pos, d, state.get(ENDS.get(d))));
		return state;
	}

	@Override public BlockState getPlacementState(ItemPlacementContext ctx) { return connected(getDefaultState(), ctx.getWorld(), ctx.getBlockPos()); }

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction side,
			BlockPos neighborPos, BlockState neighborState, Random random) {
		if (!(world instanceof World w)) return state;
		for (Direction d : Direction.values()) // and ends from older worlds at what tubes no longer join
			if (d == side || state.get(ENDS.get(d)).container() && w.isPosLoaded(pos.offset(d)) && shuns(w.getBlockState(pos.offset(d)))) state = state.with(ENDS.get(d), endAt(w, pos, d, state.get(ENDS.get(d))));
		return state;
	}

	/** Placed some other way than by a player: join up with what is already there. */
	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		super.onBlockAdded(state, world, pos, oldState, notify);
		if (world.isClient || oldState.isOf(this)) return;
		BlockState joined = connected(state, world, pos);
		if (joined != state) world.setBlockState(pos, joined);
	}

	// ---- clicking ------------------------------------------------------------------------------------------------

	/** The side whose arm was clicked, or on the middle, the face clicked. */
	static Direction clicked(BlockHitResult hit) {
		Vec3d v = hit.getPos().subtract(Vec3d.ofCenter(hit.getBlockPos()));
		double ax = Math.abs(v.x), ay = Math.abs(v.y), az = Math.abs(v.z), max = Math.max(ax, Math.max(ay, az));
		return max < 3 / 16.0 + 0.002 ? hit.getSide() : Direction.getFacing(v);
	}

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (!(stack.getItem() instanceof TubeFilterItem) || !(world.getBlockEntity(pos) instanceof TubeBlockEntity be)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (world.isClient) return ActionResult.SUCCESS;
		Direction side = clicked(hit);
		ItemStack old = be.setFilter(state.get(ENDS.get(side)) == TubeEnd.EXTRACT ? side : null, stack.copyWithCount(1));
		stack.decrementUnlessCreative(1, player);
		player.getInventory().offerOrDrop(old);
		world.playSound(null, pos, SoundEvents.BLOCK_COPPER_PLACE, SoundCategory.BLOCKS, 0.7f, 1.4f);
		return ActionResult.SUCCESS;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		Direction side = clicked(hit);
		if (player.isSneaking()) {
			if (!state.get(FILTERED) || !(world.getBlockEntity(pos) instanceof TubeBlockEntity be)) return ActionResult.PASS;
			if (!world.isClient) player.getInventory().offerOrDrop(be.takeFilter(side));
			return ActionResult.SUCCESS;
		}
		EnumProperty<TubeEnd> end = ENDS.get(side);
		if (!state.get(end).container()) return ActionResult.PASS;
		if (!world.isClient) {
			boolean extract = state.get(end) == TubeEnd.INSERT;
			if (!extract && world.getBlockEntity(pos) instanceof TubeBlockEntity be) player.getInventory().offerOrDrop(be.setFilter(side, ItemStack.EMPTY));
			world.setBlockState(pos, world.getBlockState(pos).with(end, extract ? TubeEnd.EXTRACT : TubeEnd.INSERT));
			world.playSound(null, pos, SoundEvents.BLOCK_COPPER_BULB_TURN_ON, SoundCategory.BLOCKS, 0.7f, extract ? 1.3f : 0.9f);
			player.sendMessage(Text.translatable(extract ? "message.paratech.tube_extracts" : "message.paratech.tube_inserts"), true);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof TubeBlockEntity be) be.scatter();
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
