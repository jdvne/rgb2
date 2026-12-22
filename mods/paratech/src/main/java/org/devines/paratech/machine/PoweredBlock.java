package org.devines.paratech.machine;

import net.minecraft.block.entity.BlockEntityType;

import java.util.function.Supplier;

/** A machine block that makes, stores or uses RF. The Rubies synergy lets copper dust connect to exactly these. */
public class PoweredBlock extends MachineBlock {
	public PoweredBlock(Settings settings, Supplier<BlockEntityType<?>> type) { super(settings, type); }
}
