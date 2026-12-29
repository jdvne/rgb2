package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.TransparentBlock;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * The blocks a tank is built from. Once the controller finds a complete tank they switch to their formed look, and using
 * any of them acts on the controller.
 */
public final class TankParts {
	public static final BooleanProperty FORMED = BooleanProperty.of("formed");
	/** Frames only: 0 beam along x, 1 along y, 2 along z, 3 corner. */
	public static final IntProperty SHAPE = IntProperty.of("shape", 0, 3);

	/** Which neighbors are frames: no outline is drawn toward them. */
	public static final java.util.Map<Direction, BooleanProperty> JOINS = new java.util.EnumMap<>(Direction.class);
	static {
		for (Direction d : Direction.values()) JOINS.put(d, BooleanProperty.of(d.asString()));
	}

	public static boolean isSolidPart(BlockState s) { return s.getBlock() instanceof Frame; }

	/** Glass and the controller (glass with a panel in it) read as one surface: no faces between them. */
	private static boolean isPane(BlockState s) { return s.getBlock() instanceof Glass || s.getBlock() instanceof Machine; }

	public static boolean isPart(BlockState s) { return s.contains(FORMED) && (s.getBlock() instanceof Frame || s.getBlock() instanceof Glass || s.getBlock() instanceof Machine); }

	/** Walk the formed shell from {@code from} until a controller claiming that position turns up. */
	@Nullable
	public static TankBlockEntity controllerFor(World world, BlockPos from) {
		if (!isPart(world.getBlockState(from)) || !world.getBlockState(from).get(FORMED)) return null;
		var queue = new ArrayDeque<BlockPos>();
		Set<BlockPos> seen = new HashSet<>();
		queue.add(from);
		seen.add(from);
		while (!queue.isEmpty() && seen.size() < 2000) {
			BlockPos p = queue.poll();
			if (world.getBlockEntity(p) instanceof TankBlockEntity t && t.shape() != null && t.shape().inShell(from)) return t;
			for (Direction d : Direction.values()) {
				BlockPos n = p.offset(d);
				BlockState s = world.getBlockState(n);
				if (isPart(s) && s.get(FORMED) && seen.add(n)) queue.add(n);
			}
		}
		return null;
	}

	/** Using frame or glass of a formed tank: carriers, seagrass and modifier potions go in, anything else opens the GUI. */
	private static ActionResult useItem(ItemStack stack, World world, BlockPos pos, PlayerEntity player) {
		boolean forTank = stack.getItem() instanceof org.devines.cheloniculture.item.TurtleCarrierItem || TankBlockEntity.feeds(stack);
		if (!forTank || !world.getBlockState(pos).get(FORMED)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (!world.isClient) {
			TankBlockEntity tank = controllerFor(world, pos);
			if (tank != null) tank.useItem(player, stack);
		}
		return ActionResult.SUCCESS;
	}

	private static ActionResult open(BlockState state, World world, BlockPos pos, PlayerEntity player) {
		if (!state.get(FORMED)) return ActionResult.PASS;
		if (!world.isClient) {
			TankBlockEntity tank = controllerFor(world, pos);
			if (tank != null) tank.use(player);
		}
		return ActionResult.SUCCESS;
	}

	/** Hoppers and tubes on any frame or glass block of a formed tank reach its controller's inventory (seagrass and modifier potions in, nothing out). */
	@Nullable
	private static net.minecraft.inventory.SidedInventory tankInventory(BlockState state, net.minecraft.world.WorldAccess world, BlockPos pos) {
		if (!(world instanceof World w) || w.isClient || !state.get(FORMED)) return null;
		return controllerFor(w, pos);
	}

	public static final class Frame extends TransparentBlock implements net.minecraft.block.InventoryProvider { // culls the faces between frame blocks
		public Frame(Settings settings) {
			super(settings);
			BlockState state = getStateManager().getDefaultState().with(FORMED, false).with(SHAPE, 3);
			for (BooleanProperty p : JOINS.values()) state = state.with(p, false);
			setDefaultState(state);
		}

		@Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(FORMED, SHAPE); JOINS.values().forEach(b::add); }

		@Override public net.minecraft.inventory.SidedInventory getInventory(BlockState state, net.minecraft.world.WorldAccess world, BlockPos pos) { return tankInventory(state, world, pos); }

		@Override
		protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
			return useItem(stack, world, pos, player);
		}

		@Override
		protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) { return open(state, world, pos, player); }
	}

	public static final class Glass extends TransparentBlock implements net.minecraft.block.InventoryProvider {
		public Glass(Settings settings) {
			super(settings);
			setDefaultState(getStateManager().getDefaultState().with(FORMED, false));
		}

		@Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(FORMED); }

		@Override public net.minecraft.inventory.SidedInventory getInventory(BlockState state, net.minecraft.world.WorldAccess world, BlockPos pos) { return tankInventory(state, world, pos); }

		@Override protected boolean isSideInvisible(BlockState state, BlockState from, Direction d) { return isPane(from) || super.isSideInvisible(state, from, d); }

		@Override
		protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
			return useItem(stack, world, pos, player);
		}

		@Override
		protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) { return open(state, world, pos, player); }
	}

	/** The controller: a pane of tank glass with an access panel standing in it, facing out of the tank once formed. */
	public static final class Machine extends MachineBlock {
		public Machine(Settings settings, BiFunction<BlockPos, BlockState, MachineBlockEntity> factory, Supplier<BlockEntityType<? extends MachineBlockEntity>> type) {
			super(settings, factory, type);
			setDefaultState(getStateManager().getDefaultState().with(FORMED, false).with(Properties.HORIZONTAL_FACING, Direction.NORTH));
		}

		@Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) { b.add(FORMED, Properties.HORIZONTAL_FACING); }

		@Override
		public BlockState getPlacementState(ItemPlacementContext ctx) {
			return getDefaultState().with(Properties.HORIZONTAL_FACING, ctx.getHorizontalPlayerFacing().getOpposite()); // panel toward the player
		}

		// glass-like, as TransparentBlock
		@Override protected boolean isSideInvisible(BlockState state, BlockState from, Direction d) { return isPane(from) || super.isSideInvisible(state, from, d); }
		@Override protected VoxelShape getCameraCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) { return VoxelShapes.empty(); }
		@Override protected float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) { return 1.0f; }
		@Override protected boolean isTransparent(BlockState state) { return true; }
	}

	private TankParts() {}
}
