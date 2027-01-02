package org.devines.paratech.machine;

import net.minecraft.block.entity.BlockEntityType;

import java.util.function.Supplier;

/** A battery bank; they differ only in how much they hold, and share one block entity. */
public class BatteryBankBlock extends PoweredBlock {
	public final int maxEnergy;

	public BatteryBankBlock(Settings settings, Supplier<BlockEntityType<?>> type, int maxEnergy) {
		super(settings, type);
		this.maxEnergy = maxEnergy;
	}
}
