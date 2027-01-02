package org.devines.rubies.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import org.devines.rubies.ModBlocks;

/** The machining table that works by itself; LIT (the lamps on its sides) while it is making something. */
public class AutoMachiningTableBlock extends MachineBlock {
	public static final MapCodec<AutoMachiningTableBlock> CODEC = createCodec(AutoMachiningTableBlock::new);
	public static final BooleanProperty LIT = Properties.LIT;

	public AutoMachiningTableBlock(Settings settings) {
		super(settings, () -> ModBlocks.AUTO_MACHINING_TABLE_BE);
		setDefaultState(getStateManager().getDefaultState().with(LIT, false));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { super.appendProperties(builder); builder.add(LIT); }
}
