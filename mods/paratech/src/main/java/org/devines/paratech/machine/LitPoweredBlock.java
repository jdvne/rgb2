package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.state.StateManager;

import java.util.function.Supplier;

/** A machine whose front lights up while it works: the alloy, hyper-compression and material encoding machines. */
public class LitPoweredBlock extends FacingPoweredBlock {
	public LitPoweredBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(AlloyFurnaceBlock.LIT, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		super.appendProperties(builder);
		builder.add(AlloyFurnaceBlock.LIT);
	}
}
