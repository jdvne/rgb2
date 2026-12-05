package org.devines.devinemod.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.power.CopperPowerSource;

/** Furnace-like generator; its wire is live while it holds any SPU. */
public class SimpleGeneratorBlock extends MachineBlock implements CopperPowerSource {
	public static final MapCodec<SimpleGeneratorBlock> CODEC = createCodec(SimpleGeneratorBlock::new);
	public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;
	public static final BooleanProperty LIT = Properties.LIT;

	public SimpleGeneratorBlock(Settings settings) {
		super(settings, () -> ModBlocks.SIMPLE_GENERATOR_BE);
		setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(LIT, false));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { super.appendProperties(builder); builder.add(FACING, LIT); }

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		return withPorts(getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite()), ctx.getWorld(), ctx.getBlockPos());
	}

	@Override protected BlockState rotate(BlockState state, BlockRotation rotation) { return state.with(FACING, rotation.rotate(state.get(FACING))); }
	@Override protected BlockState mirror(BlockState state, BlockMirror mirror) { return state.rotate(mirror.getRotation(state.get(FACING))); }

	@Override
	public boolean isCopperLive(World world, BlockPos pos, BlockState state) {
		return world.getBlockEntity(pos) instanceof SimpleGeneratorBlockEntity be && be.getEnergy() > 0;
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (!state.get(LIT)) return;
		double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
		if (random.nextDouble() < 0.1) world.playSound(x, y, z, SoundEvents.BLOCK_FURNACE_FIRE_CRACKLE, SoundCategory.BLOCKS, 1f, 1f, false);
		Direction facing = state.get(FACING);
		double spread = random.nextDouble() * 0.6 - 0.3;
		double dx = facing.getAxis() == Direction.Axis.X ? facing.getOffsetX() * 0.52 : spread;
		double dz = facing.getAxis() == Direction.Axis.Z ? facing.getOffsetZ() * 0.52 : spread;
		double dy = 1.0 - (1.0 + random.nextDouble() * 4.0) / 16.0; // the firebox at the top of the front texture
		world.addParticle(ParticleTypes.SMOKE, x + dx, y + dy, z + dz, 0, 0, 0);
		world.addParticle(ParticleTypes.FLAME, x + dx, y + dy, z + dz, 0, 0, 0);
	}
}
