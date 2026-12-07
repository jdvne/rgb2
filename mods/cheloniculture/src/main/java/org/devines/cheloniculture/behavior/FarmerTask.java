package org.devines.cheloniculture.behavior;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

/**
 * The jobs a farmer turtle can be set to, one tab each in its screen. Saved by ordinal, so add new ones at the end.
 * Lang keys: {@code farmer.cheloniculture.task.<key>} (name), {@code .info} (tooltip), {@code .start} (start button),
 * {@code .short} (the text shown where a task with settings shows them).
 */
public enum FarmerTask {
	/** Sit in one crop block and harvest it each time it is fully grown. */
	STATIONARY("stationary", Items.WHEAT_SEEDS),
	/** Snake through a field (width x length x height) harvesting what is fully grown, then wait and go again. */
	FIELD("field", Items.WHEAT);

	public final String key;
	public final Item icon;

	FarmerTask(String key, Item icon) {
		this.key = key;
		this.icon = icon;
	}

	public static FarmerTask of(int i) { return i >= 0 && i < values().length ? values()[i] : STATIONARY; }
}
