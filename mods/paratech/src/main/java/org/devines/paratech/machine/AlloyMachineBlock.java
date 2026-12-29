package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.state.StateManager;

import java.util.function.Supplier;

public class AlloyMachineBlock extends FacingPoweredBlock {
	public AlloyMachineBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(AlloyFurnaceBlock.LIT, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		super.appendProperties(builder);
		builder.add(AlloyFurnaceBlock.LIT);
	}
}
