package org.devines.rubies.power;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.WireConnection;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import net.minecraft.world.WorldView;
import net.minecraft.world.block.WireOrientation;
import net.minecraft.world.tick.ScheduledTickView;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Copper dust: a wire that carries power, laid like redstone and drawn with redstone's models in copper. It is its own
 * block (not a redstone wire), so it never powers, connects to or reacts to vanilla redstone. POWER is only the glow
 * ({@link CopperWire#flush}); energy itself moves in pushes from sources ({@link CopperWire#push}).
 */
public class CopperDustBlock extends Block {
	public static final MapCodec<CopperDustBlock> CODEC = createCodec(CopperDustBlock::new);
	public static final EnumProperty<WireConnection> NORTH = Properties.NORTH_WIRE_CONNECTION;
	public static final EnumProperty<WireConnection> EAST = Properties.EAST_WIRE_CONNECTION;
	public static final EnumProperty<WireConnection> SOUTH = Properties.SOUTH_WIRE_CONNECTION;
	public static final EnumProperty<WireConnection> WEST = Properties.WEST_WIRE_CONNECTION;
	public static final IntProperty POWER = Properties.POWER;
	private static final Map<Direction, EnumProperty<WireConnection>> PROP = new EnumMap<>(Map.of(
		Direction.NORTH, NORTH, Direction.EAST, EAST, Direction.SOUTH, SOUTH, Direction.WEST, WEST));

	// shapes copied from vanilla redstone dust
	private static final VoxelShape DOT = Block.createCuboidShape(3, 0, 3, 13, 1, 13);
	private static final Map<Direction, VoxelShape> SIDE_SHAPE = new EnumMap<>(Map.of(
		Direction.NORTH, Block.createCuboidShape(3, 0, 0, 13, 1, 13),
		Direction.SOUTH, Block.createCuboidShape(3, 0, 3, 13, 1, 16),
		Direction.EAST, Block.createCuboidShape(3, 0, 3, 16, 1, 13),
		Direction.WEST, Block.createCuboidShape(0, 0, 3, 13, 1, 13)));
	private static final Map<Direction, VoxelShape> UP_SHAPE = new EnumMap<>(Map.of(
		Direction.NORTH, VoxelShapes.union(SIDE_SHAPE.get(Direction.NORTH), Block.createCuboidShape(3, 0, 0, 13, 16, 1)),
		Direction.SOUTH, VoxelShapes.union(SIDE_SHAPE.get(Direction.SOUTH), Block.createCuboidShape(3, 0, 15, 13, 16, 16)),
		Direction.EAST, VoxelShapes.union(SIDE_SHAPE.get(Direction.EAST), Block.createCuboidShape(15, 0, 3, 16, 16, 13)),
		Direction.WEST, VoxelShapes.union(SIDE_SHAPE.get(Direction.WEST), Block.createCuboidShape(0, 0, 3, 1, 16, 13))));
	private final Map<BlockState, VoxelShape> shapes = new HashMap<>();

	public CopperDustBlock(Settings settings) {
		super(settings);
		setDefaultState(getStateManager().getDefaultState().with(NORTH, WireConnection.NONE).with(EAST, WireConnection.NONE)
			.with(SOUTH, WireConnection.NONE).with(WEST, WireConnection.NONE).with(POWER, 0));
		for (BlockState s : getStateManager().getStates()) {
			if (s.get(POWER) != 0) continue;
			VoxelShape shape = DOT;
			for (Direction d : Direction.Type.HORIZONTAL) {
				WireConnection c = s.get(PROP.get(d));
				if (c == WireConnection.SIDE) shape = VoxelShapes.union(shape, SIDE_SHAPE.get(d));
				else if (c == WireConnection.UP) shape = VoxelShapes.union(shape, UP_SHAPE.get(d));
			}
			shapes.put(s, shape);
		}
	}

	@Override
	protected MapCodec<? extends Block> getCodec() { return CODEC; }

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(NORTH, EAST, SOUTH, WEST, POWER);
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return shapes.get(state.with(POWER, 0));
	}

	// ---- placement and looks --------------------------------------------------------------------------------------

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) { return CopperWire.canHoldDust(world, pos.down()); }

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		return connected(ctx.getWorld(), ctx.getBlockPos(), getDefaultState());
	}

	/** Whether this dust's wire is drawn running off toward {@code dir} (not just a stub or a line passing by). */
	public static boolean wiresToward(BlockState state, Direction dir) {
		return state.getBlock() instanceof CopperDustBlock && PROP.containsKey(dir) && state.get(PROP.get(dir)).isConnected();
	}

	/** The state with its four connections drawn for where it sits (POWER kept). */
	private BlockState connected(BlockView world, BlockPos pos, BlockState state) {
		boolean openAbove = !world.getBlockState(pos.up()).isSolidBlock(world, pos.up());
		for (Direction d : Direction.Type.HORIZONTAL) state = state.with(PROP.get(d), connection(world, pos, state, d, openAbove));
		// a wire with links on one axis only is drawn straight through, like redstone; no links at all is a dot
		boolean ns = state.get(NORTH).isConnected() || state.get(SOUTH).isConnected();
		boolean ew = state.get(EAST).isConnected() || state.get(WEST).isConnected();
		if (ns && !ew) {
			if (!state.get(NORTH).isConnected()) state = state.with(NORTH, WireConnection.SIDE);
			if (!state.get(SOUTH).isConnected()) state = state.with(SOUTH, WireConnection.SIDE);
		} else if (ew && !ns) {
			if (!state.get(EAST).isConnected()) state = state.with(EAST, WireConnection.SIDE);
			if (!state.get(WEST).isConnected()) state = state.with(WEST, WireConnection.SIDE);
		}
		return state;
	}

	private static WireConnection connection(BlockView world, BlockPos pos, BlockState state, Direction dir, boolean openAbove) {
		BlockPos side = pos.offset(dir);
		if (!CopperWire.loaded(world, side)) return state.get(PROP.get(dir)); // as it was: never load a chunk to look
		BlockState s = world.getBlockState(side);
		if (s.getBlock() instanceof CopperDustBlock || s.getBlock() instanceof CopperConnectable) return WireConnection.SIDE;
		// the same tests as CopperWire.links, so what's drawn is what's linked
		if (openAbove && CopperWire.canHoldDust(world, side) && CopperWire.isDust(world, side.up()))
			return s.isSideSolidFullSquare(world, side, dir.getOpposite()) ? WireConnection.UP : WireConnection.SIDE;
		if (!s.isSolidBlock(world, side) && CopperWire.isDust(world, side.down())) return WireConnection.SIDE;
		return WireConnection.NONE;
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos,
			Direction direction, BlockPos neighborPos, BlockState neighborState, Random random) {
		if (direction == Direction.DOWN && !canPlaceAt(state, world, pos)) return Blocks.AIR.getDefaultState(); // breaks with a drop
		return connected(world, pos, state);
	}

	/** Tell dust diagonally above and below (climbing/dropping links) to redraw, as redstone does. */
	@Override
	protected void prepare(BlockState state, WorldAccess world, BlockPos pos, int flags, int maxUpdateDepth) {
		for (Direction d : Direction.Type.HORIZONTAL) {
			for (BlockPos diag : new BlockPos[]{pos.offset(d).up(), pos.offset(d).down()}) {
				if (CopperWire.isDust(world, diag)) {
					BlockPos from = diag.offset(d.getOpposite());
					world.replaceWithStateForNeighborUpdate(d.getOpposite(), diag, from, world.getBlockState(from), flags, maxUpdateDepth);
				}
			}
		}
	}

	// ---- glow -----------------------------------------------------------------------------------------------------
	// Changes only mark the network; CopperWire.flush recomputes it once at the end of the tick.

	/** Light from a powered wire: none when dark, up to 4 at full power. */
	public static int light(BlockState state) {
		int power = state.get(POWER);
		return power == 0 ? 0 : 1 + power / 5;
	}

	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		if (!oldState.isOf(this)) CopperWire.markDirty(world, pos);
		// placed some other way than by a player (commands, rigs, tutorials): draw its connections now, and tell the
		// neighbors so machines open their ports
		BlockState drawn = connected(world, pos, state);
		if (!world.isClient && drawn != state) world.setBlockState(pos, drawn, Block.NOTIFY_ALL);
	}

	@Override
	protected void neighborUpdate(BlockState state, World world, BlockPos pos, Block sourceBlock, @Nullable WireOrientation wireOrientation, boolean notify) {
		if (world.isClient) return;
		if (!state.canPlaceAt(world, pos)) {
			dropStacks(state, world, pos);
			world.removeBlock(pos, false);
			return;
		}
		CopperWire.markDirty(world, pos);
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		super.onStateReplaced(state, world, pos, newState, moved);
		if (moved || state.isOf(newState.getBlock()) || world.isClient) return;
		for (BlockPos p : CopperWire.possibleLinks(pos)) if (CopperWire.isDust(world, p)) CopperWire.markDirty(world, p); // the pieces left behind
	}

	/** Powered wire throws a few sparks and copper glints, more the closer it is to the source. */
	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		int power = state.get(POWER);
		if (power == 0) return;
		double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5, z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5, y = pos.getY() + 0.07;
		if (random.nextFloat() < 0.04f + power * 0.012f)
			world.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, (random.nextDouble() - 0.5) * 0.06, 0.04 + random.nextDouble() * 0.04, (random.nextDouble() - 0.5) * 0.06);
		if (random.nextFloat() < 0.15f + power * 0.02f)
			world.addParticle(new DustParticleEffect(color(power), 0.6f), x, y, z, 0, 0, 0);
	}

	/** The tint for a glow level: dull copper at 0, warming to bright hot copper at 15 (used by the block color provider too). */
	public static int color(int power) {
		float f = power == 0 ? 0 : 0.35f + 0.65f * power / 15f;
		int r = Math.round(150 + f * 105), g = Math.round(84 + f * 126), b = Math.round(52 + f * 86);
		return (r << 16) | (g << 8) | b;
	}

	@Override
	protected BlockState rotate(BlockState state, BlockRotation rotation) {
		BlockState out = state;
		for (Direction d : Direction.Type.HORIZONTAL) out = out.with(PROP.get(rotation.rotate(d)), state.get(PROP.get(d)));
		return out;
	}

	@Override
	protected BlockState mirror(BlockState state, BlockMirror mirror) {
		BlockState out = state;
		for (Direction d : Direction.Type.HORIZONTAL) out = out.with(PROP.get(mirror.apply(d)), state.get(PROP.get(d)));
		return out;
	}
}
