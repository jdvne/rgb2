package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.random.Random;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.climate.Climate;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * A 2x2x2 cube forms one nursery: four filled floors below (two sand and two water, two soul sand and
 * two lava, or four end stone; see {@link NurseryRealm} and {@link FloorFilling}), three frames and the controller on top.
 */
public class NurseryBlock extends MachineBlock implements net.minecraft.block.Waterloggable {
	/** Underwater (ruined labs, or built in the sea) the parts hold water like glass panes do, so it renders cleanly. */
	public static final BooleanProperty WATERLOGGED = net.minecraft.state.property.Properties.WATERLOGGED;
	public static final BooleanProperty FORMED = BooleanProperty.of("formed");
	/** Position in the cube: bit 0 = +x, bit 1 = +y, bit 2 = +z. */
	public static final IntProperty CORNER = IntProperty.of("corner", 0, 7);
	/** Unused since the floors decide the pool ({@link NurseryRealm}); kept so old worlds load, and always reset to false. */
	public static final BooleanProperty LAVA = BooleanProperty.of("lava");

	public NurseryBlock(Settings settings, BiFunction<BlockPos, BlockState, MachineBlockEntity> factory, Supplier<BlockEntityType<? extends MachineBlockEntity>> type) {
		super(settings, factory, type);
		setDefaultState(Climate.basic(getStateManager().getDefaultState().with(FORMED, false).with(CORNER, 0).with(WATERLOGGED, false).with(LAVA, false)));
	}

	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> b) {
		b.add(FORMED, CORNER, WATERLOGGED, LAVA);
		Climate.appendProperties(b);
	}

	@Override
	public BlockState getPlacementState(net.minecraft.item.ItemPlacementContext ctx) {
		BlockState s = super.getPlacementState(ctx);
		return s == null ? null : s.with(WATERLOGGED, ctx.getWorld().getFluidState(ctx.getBlockPos()).getFluid() == net.minecraft.fluid.Fluids.WATER);
	}

	@Override
	protected net.minecraft.fluid.FluidState getFluidState(BlockState state) {
		return state.get(WATERLOGGED) ? net.minecraft.fluid.Fluids.WATER.getStill(false) : super.getFluidState(state);
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, net.minecraft.world.WorldView world, net.minecraft.world.tick.ScheduledTickView tickView,
			BlockPos pos, net.minecraft.util.math.Direction direction, BlockPos neighborPos, BlockState neighborState, Random random) {
		if (state.get(WATERLOGGED)) tickView.scheduleFluidTick(pos, net.minecraft.fluid.Fluids.WATER, net.minecraft.fluid.Fluids.WATER.getTickRate(world));
		return super.getStateForNeighborUpdate(state, world, tickView, pos, direction, neighborPos, neighborState, random);
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (state.get(FORMED) && (state.get(CORNER) & 2) != 0) Climate.ambience(state, world, pos, random); // from the top layer
		if (state.isOf(ModAutomation.NURSERY_LAVA) && random.nextInt(8) == 0) // the odd pop from the pool, kept inside the glass
			world.addParticle(net.minecraft.particle.ParticleTypes.LAVA, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 0.5, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0, 0);
	}

	/** The eight positions of a cube, in corner order. */
	public static List<BlockPos> cube(BlockPos origin) {
		List<BlockPos> out = new ArrayList<>(8);
		for (int i = 0; i < 8; i++) out.add(origin.add(i & 1, i >> 1 & 1, i >> 2 & 1));
		return out;
	}

	public static BlockPos origin(BlockPos pos, BlockState state) {
		int i = state.get(CORNER);
		return pos.add(-(i & 1), -(i >> 1 & 1), -(i >> 2 & 1));
	}

	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		if (world.isClient || oldState.isOf(this)) return;
		for (BlockPos origin : BlockPos.iterate(pos.add(-1, -1, -1), pos)) {
			List<BlockPos> cube = cube(origin.toImmutable());
			if (!fits(world, cube)) continue;
			for (int i = 0; i < 8; i++) {
				world.setBlockState(cube.get(i), world.getBlockState(cube.get(i)).with(FORMED, true).with(CORNER, i), Block.NOTIFY_ALL);
			}
			return;
		}
	}

	/** Click a floor with a filling, or the climate kit, seagrass and so on ({@link NurseryBlockEntity#useItem}). */
	@Override
	protected net.minecraft.util.ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, net.minecraft.entity.player.PlayerEntity player,
			net.minecraft.util.Hand hand, net.minecraft.util.hit.BlockHitResult hit) {
		net.minecraft.util.ActionResult filled = FloorFilling.use(stack, state, world, pos, player, hand, hit);
		return filled != null ? filled : super.onUseWithItem(stack, state, world, pos, player, hand, hit);
	}

	@Override
	protected net.minecraft.util.ActionResult onUse(BlockState state, World world, BlockPos pos, net.minecraft.entity.player.PlayerEntity player, net.minecraft.util.hit.BlockHitResult hit) {
		if (!state.get(FORMED) && FloorFilling.passes(player)) return net.minecraft.util.ActionResult.PASS;
		return super.onUse(state, world, pos, player, hit);
	}

	@Override
	protected ItemStack getPickStack(net.minecraft.world.WorldView world, BlockPos pos, BlockState state, boolean includeData) {
		return FloorFilling.of(this) != null ? new ItemStack(ModAutomation.NURSERY_FLOOR) : super.getPickStack(world, pos, state, includeData);
	}

	/** Why the loose nursery blocks around here are no nursery yet. */
	public enum Problem {
		/** Blocks are missing or in the wrong places. */
		SHAPE("message.cheloniculture.nursery_loose"),
		/** Everything stands, but a floor has nothing in it. */
		EMPTY("message.cheloniculture.nursery_empty_floor"),
		/** The four fillings don't go together. */
		MIXED("message.cheloniculture.nursery_mixed");

		private final String key;
		Problem(String key) { this.key = key; }
		public net.minecraft.text.Text text() { return net.minecraft.text.Text.translatable(key); }
	}

	/** What is wrong with the most finished cube around a nursery block; null if one of them is (or would make) a nursery. */
	public static @org.jetbrains.annotations.Nullable Problem problem(World world, BlockPos pos) {
		Problem best = Problem.SHAPE;
		for (BlockPos origin : BlockPos.iterate(pos.add(-1, -1, -1), pos)) {
			Problem p = check(world, cube(origin.toImmutable()));
			if (p == null) return null;
			if (p.ordinal() > best.ordinal()) best = p;
		}
		return best;
	}

	/** Loose nursery blocks in the right places, with fillings that go together? */
	private static boolean fits(World world, List<BlockPos> cube) { return check(world, cube) == null; }

	private static @org.jetbrains.annotations.Nullable Problem check(World world, List<BlockPos> cube) {
		int dry = 0, controllers = 0;
		boolean empty = false, mixed = false;
		NurseryRealm realm = null;
		for (int i = 0; i < 8; i++) {
			BlockState s = world.getBlockState(cube.get(i));
			boolean top = (i & 2) != 0;
			if (!top && s.isOf(ModAutomation.NURSERY_FLOOR)) { empty = true; continue; }
			if (!(s.getBlock() instanceof NurseryBlock) || s.get(FORMED)) return Problem.SHAPE;
			if (top != (s.isOf(ModAutomation.NURSERY_FRAME) || s.isOf(ModAutomation.NURSERY_CONTROLLER))) return Problem.SHAPE;
			if (s.isOf(ModAutomation.NURSERY_CONTROLLER)) controllers++;
			if (top) continue;
			NurseryRealm r = NurseryRealm.of(s.getBlock());
			mixed |= realm != null && r != realm; // all four floors from one realm
			realm = r;
			if (s.isOf(r.dry())) dry++;
		}
		if (controllers != 1) return Problem.SHAPE;
		if (empty) return Problem.EMPTY;
		return mixed || realm != NurseryRealm.END && dry != 2 ? Problem.MIXED : null;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		// breaking one block of a formed cube empties the whole nursery and loosens the other seven
		if (!state.isOf(newState.getBlock()) && state.get(FORMED) && world instanceof ServerWorld sw) {
			BlockPos origin = origin(pos, state);
			if (world.getBlockEntity(origin) instanceof NurseryBlockEntity master) {
				master.onBroken(sw);
				ItemScatterer.spawn(world, pos, master); // through the master while it still counts as formed
				master.clear();
			}
			// the upgrade belongs to the cube, so breaking it hands the one kit back
			if (state.get(Climate.CLIMATE)) ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(ModItems.NURSERY_CLIMATE_KIT));
			for (BlockPos p : cube(origin)) {
				BlockState s = world.getBlockState(p);
				if (!p.equals(pos) && s.getBlock() instanceof NurseryBlock)
					world.setBlockState(p, s.getBlock().getDefaultState().with(WATERLOGGED, s.get(WATERLOGGED)), Block.NOTIFY_ALL);
			}
		}
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
