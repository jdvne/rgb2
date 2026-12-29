package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.AlloyScreenHandler;

/** Alloying on {@link Rf#ALLOY_PER_TICK} RF a tick. Short of power it waits, and keeps its progress like the other machines. */
public class AlloyMachineBlockEntity extends AlloyingBlockEntity {
	public static final int SLOT_OUTPUT = 3, SLOTS = 4;

	public AlloyMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.ALLOY_MACHINE_BE, pos, state, SLOTS, SLOT_OUTPUT, Role.SINK, Rf.ALLOY_MAX); }

	@Override
	protected boolean heat() {
		if (energy < Rf.ALLOY_PER_TICK) return false;
		setEnergy(energy - Rf.ALLOY_PER_TICK);
		return true;
	}

	@Override protected int guiValues() { return 3; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> progress; default -> total; }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new AlloyScreenHandler(syncId, inv, true, this, gui); }
}
