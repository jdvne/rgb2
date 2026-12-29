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

/**
 * Never runs out. It stores nothing: every tick it offers {@link Rf#CREATIVE_PER_TICK} anew, so Electronum Wire, whose limit
 * is per tick, runs full. Carriers whose limit is per push (copper dust) still get one push a second, as from any source.
 */
public class CreativeGeneratorBlockEntity extends MachineBlockEntity implements Ticking {
	private int age;

	public CreativeGeneratorBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.CREATIVE_GENERATOR_BE, pos, state, 0, Role.SOURCE, 0); }

	@Override public void serverTick(ServerWorld world) { Power.push(world, pos, Rf.CREATIVE_PER_TICK, false, ++age % Rf.PULSE == 0); }

	@Override public boolean isLive() { return true; }
	@Override protected int guiValues() { return 3; }
	@Override protected int guiValue(int i) { return Rf.CREATIVE_PER_TICK; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new EnergyScreenHandler(syncId, inv, this); }
}
