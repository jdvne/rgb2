package org.devines.devinemod.power;

import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * A block that feeds a copper dust network. While it is live, the dust touching it glows at full strength (15) and each
 * wire block further on glows one less, which is also how far its energy reaches ({@link org.devines.devinemod.Spu#WIRE_RANGE}).
 * When liveness changes, call {@link CopperWire#sourceChanged} so the wire relights.
 */
public interface CopperPowerSource extends CopperConnectable {
	boolean isCopperLive(World world, BlockPos pos, BlockState state);
}
