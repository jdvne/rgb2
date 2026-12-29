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

/** Makes its block's {@link PerpetualMotionBlock#perTick} RF a tick, forever, from nothing. */
public class PerpetualMotionBlockEntity extends MachineBlockEntity implements Ticking {
	private final int perTick;
	private int age;

	public PerpetualMotionBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.PERPETUAL_MOTION_BE, pos, state, 0, Role.SOURCE, perTick(state) * Rf.MOTION_STORED_TICKS);
		perTick = perTick(state);
	}

	private static int perTick(BlockState state) { return state.getBlock() instanceof PerpetualMotionBlock b ? b.perTick : Rf.MOTION_PER_TICK; }

	@Override
	public void serverTick(ServerWorld world) {
		setEnergy(energy + perTick);
		if (++age % Rf.PULSE == 0) setEnergy(energy - Power.push(world, pos, energy, false));
	}

	@Override public boolean isLive() { return true; }
	@Override protected int guiValues() { return 3; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> perTick; default -> getMaxEnergy(); }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new EnergyScreenHandler(syncId, inv, this); }
}
