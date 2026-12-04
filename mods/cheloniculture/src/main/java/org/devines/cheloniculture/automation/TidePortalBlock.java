package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.EntityShapeContext;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.pathing.NavigationType;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;

/**
 * The open face of a tide gate: a standing sheet of water. It never flows (no fluid ticks are ever scheduled), turtles pass
 * into it and are released; players can step in too but only get nausea. Like a nether portal it
 * collapses when its ring is broken.
 */
public class TidePortalBlock extends Block {
	public static final EnumProperty<Direction.Axis> AXIS = Properties.HORIZONTAL_AXIS;
	/** Which quarter of the 2x2 opening (along + 2 * up), so one big swirl spans the whole gate. */
	public static final net.minecraft.state.property.IntProperty QUADRANT = net.minecraft.state.property.IntProperty.of("quadrant", 0, 3);
	private static final VoxelShape X_SHAPE = Block.createCuboidShape(0, 0, 6, 16, 16, 10);
	private static final VoxelShape Z_SHAPE = Block.createCuboidShape(6, 0, 0, 10, 16, 16);

	public TidePortalBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(AXIS, Direction.Axis.X).with(QUADRANT, 0));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(AXIS, QUADRANT); }

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return state.get(AXIS) == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
	}

	/**
	 * Empty for every real entity: turtles and players step in like a nether portal. Without an entity (water flow checks
	 * and block-face tests) it is a full cube, so outside water can neither flow in nor be fed by the gate's own water.
	 */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		if (context instanceof EntityShapeContext e && e.getEntity() == null) return net.minecraft.util.shape.VoxelShapes.fullCube();
		return net.minecraft.util.shape.VoxelShapes.empty();
	}

	@Override
	protected FluidState getFluidState(BlockState state) { return Fluids.WATER.getStill(false); }

	@Override
	protected boolean canPathfindThrough(BlockState state, NavigationType type) { return type != NavigationType.AIR; }

	/** In the gate's own plane every neighbor must be another opening block or a pearled frame. */
	public static boolean intact(BlockState state, WorldView world, BlockPos pos) {
		for (Direction d : Direction.values()) {
			if (d.getAxis() != Direction.Axis.Y && d.getAxis() != state.get(AXIS)) continue;
			BlockState n = world.getBlockState(pos.offset(d));
			if (!n.isOf(ModAutomation.TIDE_PORTAL) && !TidePortal.pearled(n)) return false;
		}
		return true;
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction direction,
			BlockPos neighborPos, BlockState neighborState, Random random) {
		// returning air here would go through World.breakBlock, which leaves our water behind: drain on a tick instead
		if (!intact(state, world, pos)) tickView.scheduleBlockTick(pos, this, 1);
		return state; // deliberately no fluid tick: the water stands still
	}

	@Override
	protected void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (!intact(state, world, pos)) world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		if (world instanceof ServerWorld sw && entity instanceof TurtleEntity t) TidePortal.enter(sw, t, pos);
		// players can stand in it but never go anywhere: the sea only makes them dizzy
		if (!world.isClient && entity instanceof net.minecraft.entity.player.PlayerEntity p) {
			var nausea = p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.NAUSEA);
			if (nausea == null || nausea.getDuration() < 100)
				p.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.NAUSEA, 200, 0, true, false, true));
		}
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(3) != 0) return;
		double x = pos.getX() + random.nextDouble(), y = pos.getY() + random.nextDouble(), z = pos.getZ() + random.nextDouble();
		boolean alongX = state.get(AXIS) == Direction.Axis.X;
		double off = (random.nextBoolean() ? 1 : -1) * (1.5 + random.nextDouble());
		// like the enchanting table's glyphs, nautilus particles fly from position + velocity to the position: into the sheet
		if (alongX) world.addParticle(ParticleTypes.NAUTILUS, x, y, pos.getZ() + 0.5, 0, 0, off);
		else world.addParticle(ParticleTypes.NAUTILUS, pos.getX() + 0.5, y, z, off, 0, 0);
		if (random.nextInt(4) == 0) world.addParticle(ParticleTypes.BUBBLE_COLUMN_UP, x, y, z, 0, 0.05, 0);
	}

	@Override
	protected ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state, boolean includeData) { return ItemStack.EMPTY; }

	@Override
	protected BlockState rotate(BlockState state, BlockRotation rotation) {
		return rotation == BlockRotation.CLOCKWISE_90 || rotation == BlockRotation.COUNTERCLOCKWISE_90
			? state.with(AXIS, state.get(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
	}
}
