package org.devines.devinemod.power;

/** A block entity that takes SPU from a copper network (directly beside a source or anywhere along its wire). */
public interface CopperEnergySink {
	/** True if it has room for more energy right now. */
	boolean canReceiveCopperEnergy();

	void receiveCopperEnergy(int amount);

	/** Batteries never feed batteries, so energy can't bounce between two buffers. */
	default boolean isBuffer() { return false; }
}
