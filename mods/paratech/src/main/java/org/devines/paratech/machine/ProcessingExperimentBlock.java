package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.util.StringIdentifiable;

import java.util.Locale;
import java.util.function.Supplier;

/** Its stage is in the block state, so the data tool (which sees only that) can tell when it is a source. */
public class ProcessingExperimentBlock extends FacingPoweredBlock {
	/** Waiting for cogs or power; at work; complete without power; complete and powered, so a source of T1 Processing data. */
	public enum Stage implements StringIdentifiable {
		IDLE, WORKING, DORMANT, SOURCE;

		@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	}

	public static final EnumProperty<Stage> STAGE = EnumProperty.of("stage", Stage.class);

	public ProcessingExperimentBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(STAGE, Stage.IDLE));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		super.appendProperties(builder);
		builder.add(STAGE);
	}
}
