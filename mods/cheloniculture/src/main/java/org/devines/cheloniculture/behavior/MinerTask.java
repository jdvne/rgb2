package org.devines.cheloniculture.behavior;

import net.minecraft.item.Item;
import net.minecraft.item.Items;

/**
 * The jobs a mining turtle can be set to, one tab each in its screen. Saved by ordinal, so add new ones at the end.
 * Lang keys: {@code miner.cheloniculture.task.<key>} (name), {@code .info} (tooltip), {@code .start} (start button).
 */
public enum MinerTask {
	/** Dig out a box in front of it and bring the loot home. */
	QUARRY("quarry", Items.IRON_PICKAXE),
	/** Sit still and break whatever block turns up in front of it. */
	BREAKER("breaker", Items.COBBLESTONE);

	public final String key;
	public final Item icon;

	MinerTask(String key, Item icon) {
		this.key = key;
		this.icon = icon;
	}

	public static MinerTask of(int i) { return i >= 0 && i < values().length ? values()[i] : QUARRY; }
}
