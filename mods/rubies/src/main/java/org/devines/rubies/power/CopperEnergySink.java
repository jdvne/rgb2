package org.devines.rubies.power;

/** A block entity that takes power from a copper network (directly beside a source or anywhere along its wire). */
public interface CopperEnergySink {
	/** Take up to {@code amount} RF and return how much of it was taken: the source pays for exactly that. */
	int receiveCopperEnergy(int amount);

	/** Batteries never feed batteries, so energy can't bounce between two buffers. */
	default boolean isBuffer() { return false; }
}
