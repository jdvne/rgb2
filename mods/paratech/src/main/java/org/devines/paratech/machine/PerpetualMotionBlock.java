package org.devines.paratech.machine;

import net.minecraft.block.entity.BlockEntityType;
import org.devines.paratech.data.AnomalyData;

import java.util.function.Supplier;

/** Perpetual Motion Generators 1 to 8: what each makes, and the data it holds for the next one. What turns in it faces whoever placed it. */
public class PerpetualMotionBlock extends FacingPoweredBlock {
	public final int perTick;
	public final AnomalyData data;

	public PerpetualMotionBlock(Settings settings, Supplier<BlockEntityType<?>> type, int perTick, AnomalyData data) {
		super(settings, type);
		this.perTick = perTick;
		this.data = data;
	}
}
