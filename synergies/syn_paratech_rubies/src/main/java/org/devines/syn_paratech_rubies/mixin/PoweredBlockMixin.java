package org.devines.syn_paratech_rubies.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.PoweredBlock;
import org.devines.rubies.power.CopperPowerSource;
import org.spongepowered.asm.mixin.Mixin;

/** Copper dust connects to Paratech's powered blocks and glows beside the ones that give power. */
@Mixin(value = PoweredBlock.class, remap = false)
public abstract class PoweredBlockMixin implements CopperPowerSource {
	@Override
	public boolean isCopperLive(World world, BlockPos pos, BlockState state) { return world.getBlockEntity(pos) instanceof MachineBlockEntity m && m.isLive(); }
}
