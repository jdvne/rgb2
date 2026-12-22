package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;

import java.util.function.Supplier;

public class SpawnerGeneratorBlock extends PoweredBlock {
	/** Standing in a monster spawner's spawning space, so making power. */
	public static final BooleanProperty ACTIVE = BooleanProperty.of("active");

	public SpawnerGeneratorBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(ACTIVE, false));
	}

	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(ACTIVE); }
}
