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

/** A 2x2x2 cube forms one nursery: two dry and two wet floor blocks below, three frames and the controller on top. */
public class NurseryBlock extends MachineBlock implements net.minecraft.block.Waterloggable {
	/** Underwater (ruined labs, or built in the sea) the parts hold water like glass panes do, so it renders cleanly. */
	public static final BooleanProperty WATERLOGGED = net.minecraft.state.property.Properties.WATERLOGGED;
	public static final BooleanProperty FORMED = BooleanProperty.of("formed");
	/** Position in the cube: bit 0 = +x, bit 1 = +y, bit 2 = +z. */
	public static final IntProperty CORNER = IntProperty.of("corner", 0, 7);
	/** Wet floors only: the pool holds lava, not water (a nursery in the Nether, or a climate nursery with a Nether sample). */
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
		return s == null ? null : s.with(WATERLOGGED, ctx.getWorld().getFluidState(ctx.getBlockPos()).getFluid() == net.minecraft.fluid.Fluids.WATER)
			.with(LAVA, this == ModAutomation.NURSERY_WET && inNether(ctx.getWorld(), ctx.getBlockPos()));
	}

	public static boolean inNether(net.minecraft.world.WorldView world, BlockPos pos) {
		return world.getBiome(pos).isIn(net.minecraft.registry.tag.BiomeTags.IS_NETHER);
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
		if (state.get(LAVA) && random.nextInt(8) == 0) // the odd pop from the pool, kept inside the glass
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

	/** Loose nursery blocks in the right places? */
	private static boolean fits(World world, List<BlockPos> cube) {
		int dry = 0, wet = 0, controllers = 0;
		for (int i = 0; i < 8; i++) {
			BlockState s = world.getBlockState(cube.get(i));
			if (!(s.getBlock() instanceof NurseryBlock) || s.get(FORMED)) return false;
			boolean top = (i & 2) != 0;
			if (top != (s.isOf(ModAutomation.NURSERY_FRAME) || s.isOf(ModAutomation.NURSERY_CONTROLLER))) return false;
			if (s.isOf(ModAutomation.NURSERY_CONTROLLER)) controllers++;
			if (s.isOf(ModAutomation.NURSERY_DRY)) dry++;
			if (s.isOf(ModAutomation.NURSERY_WET)) wet++;
		}
		return dry == 2 && wet == 2 && controllers == 1;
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
					world.setBlockState(p, s.getBlock().getDefaultState().with(WATERLOGGED, s.get(WATERLOGGED)).with(LAVA, s.isOf(ModAutomation.NURSERY_WET) && inNether(world, p)), Block.NOTIFY_ALL);
			}
		}
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
