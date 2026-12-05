package org.devines.devinemod.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.power.CopperPowerSource;

public class BatteryBufferBlock extends MachineBlock implements CopperPowerSource {
	public static final MapCodec<BatteryBufferBlock> CODEC = createCodec(BatteryBufferBlock::new);
	public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;
	/** Bars lit on the front gauge. */
	public static final IntProperty CHARGE = IntProperty.of("charge", 0, 4);

	public BatteryBufferBlock(Settings settings) {
		super(settings, () -> ModBlocks.BATTERY_BUFFER_BE);
		setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH).with(CHARGE, 0));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { super.appendProperties(builder); builder.add(FACING, CHARGE); }

	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		return withPorts(getDefaultState().with(FACING, ctx.getHorizontalPlayerFacing().getOpposite()), ctx.getWorld(), ctx.getBlockPos());
	}

	@Override protected BlockState rotate(BlockState state, BlockRotation rotation) { return state.with(FACING, rotation.rotate(state.get(FACING))); }
	@Override protected BlockState mirror(BlockState state, BlockMirror mirror) { return state.rotate(mirror.getRotation(state.get(FACING))); }

	@Override
	public boolean isCopperLive(World world, BlockPos pos, BlockState state) {
		return world.getBlockEntity(pos) instanceof BatteryBufferBlockEntity be && be.getEnergy() > 0;
	}
}
