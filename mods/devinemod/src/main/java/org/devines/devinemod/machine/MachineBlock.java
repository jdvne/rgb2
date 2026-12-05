package org.devines.devinemod.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.devinemod.power.CopperDustBlock;
import org.devines.devinemod.power.CopperWire;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.devinemod.power.CopperConnectable;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * A block that holds a {@link MachineBlockEntity}: opens its screen, drops its items when broken, ticks it on the server.
 * Each side shows a copper port while a copper wire runs into it there ({@code port_<side>} properties, drawn
 * as overlays in the blockstate). Subclasses adding properties must call {@code super.appendProperties} and pass their
 * placement state through {@link #withPorts}.
 */
public abstract class MachineBlock extends BlockWithEntity implements CopperConnectable {
	public static final Map<Direction, BooleanProperty> PORTS = new EnumMap<>(Map.of(
		Direction.NORTH, BooleanProperty.of("port_north"), Direction.EAST, BooleanProperty.of("port_east"),
		Direction.SOUTH, BooleanProperty.of("port_south"), Direction.WEST, BooleanProperty.of("port_west")));
	private final Supplier<BlockEntityType<? extends MachineBlockEntity>> type;

	protected MachineBlock(Settings settings, Supplier<BlockEntityType<? extends MachineBlockEntity>> type) {
		super(settings);
		this.type = type;
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { PORTS.values().forEach(builder::add); }

	/** {@code state} with each port shown where a copper wire runs into the machine. */
	public static BlockState withPorts(BlockState state, WorldView world, BlockPos pos) {
		for (var e : PORTS.entrySet()) state = state.with(e.getValue(), wired(world, pos, e.getKey()));
		return state;
	}

	/** Whether the dust on {@code side} of the machine at {@code pos} is drawn running into it. */
	private static boolean wired(WorldView world, BlockPos pos, Direction side) {
		BlockPos at = pos.offset(side);
		return CopperWire.isDust(world, at) && CopperDustBlock.wiresToward(world.getBlockState(at), side.getOpposite());
	}

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) { return withPorts(getDefaultState(), ctx.getWorld(), ctx.getBlockPos()); }

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos,
			Direction direction, BlockPos neighborPos, BlockState neighborState, Random random) {
		BooleanProperty port = PORTS.get(direction);
		return port == null ? state : state.with(port, wired(world, pos, direction));
	}

	/** Placed some other way than by a player (commands, rigs, tutorials): show the ports for dust already there. */
	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		super.onBlockAdded(state, world, pos, oldState, notify);
		BlockState ported = withPorts(state, world, pos);
		if (ported != state) world.setBlockState(pos, ported, Block.NOTIFY_LISTENERS);
	}

	@Override
	protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }

	@Nullable
	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return type.get().instantiate(pos, state); }

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> given) {
		return world.isClient || given != type.get() ? null : (w, p, s, be) -> MachineBlockEntity.tick(w, p, s, (MachineBlockEntity) be);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof NamedScreenHandlerFactory factory) player.openHandledScreen(factory);
		return ActionResult.SUCCESS;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		ItemScatterer.onStateReplaced(state, newState, world, pos);
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
