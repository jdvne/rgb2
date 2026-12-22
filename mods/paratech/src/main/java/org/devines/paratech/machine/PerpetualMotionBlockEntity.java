package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.power.Power;
import org.devines.paratech.screen.EnergyScreenHandler;

/** Makes {@link Rf#MOTION_PER_TICK} RF a tick, forever, from nothing. */
public class PerpetualMotionBlockEntity extends MachineBlockEntity implements Ticking {
	private int age;

	public PerpetualMotionBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.PERPETUAL_MOTION_GENERATOR_1_BE, pos, state, 0, Role.SOURCE, Rf.MOTION_MAX); }

	@Override
	public void serverTick(ServerWorld world) {
		setEnergy(energy + Rf.MOTION_PER_TICK);
		if (++age % Rf.PULSE == 0) setEnergy(energy - Power.push(world, pos, energy, false));
	}

	@Override public boolean isLive() { return true; }
	@Override protected int guiValues() { return 2; }
	@Override protected int guiValue(int i) { return i == 0 ? energy : Rf.MOTION_PER_TICK; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new EnergyScreenHandler(syncId, inv, this); }
}
