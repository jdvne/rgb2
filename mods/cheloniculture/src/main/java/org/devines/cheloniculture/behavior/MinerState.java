package org.devines.cheloniculture.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.util.collection.DefaultedList;

import java.util.List;

/** A mining turtle's saved state. Mutable: the screen and the tick both work on the same instance. */
public final class MinerState {
	/** Slot 0 is the pickaxe, 1-9 cargo, 10 holds a chest, and the chest opens up slots 11-37. */
	public static final int CHEST_SLOT = 10, BASE_SLOTS = 11, SLOTS = 38;
	public static final int IDLE = 0, DIG = 1, UNLOAD = 2, FINISH = 3, BREAK = 4;

	public final DefaultedList<ItemStack> items = DefaultedList.ofSize(SLOTS, ItemStack.EMPTY);
	/** depth 0 means no limit: down until the world ends. */
	public int width = 3, length = 3, depth = 0;
	/** Horizontal quarter turns the turtle faces; -1 until it is first set down. */
	public int heading = -1;
	public long home;
	/** The current job has left something in place. */
	public boolean skipped;
	public int facing, index, phase = IDLE, status = Miner.READY;
	/** The chosen {@link MinerTask}'s ordinal. */
	public int task;

	public MinerTask task() { return MinerTask.of(task); }

	public boolean chested() { return !items.get(CHEST_SLOT).isEmpty(); }

	/** Whether slot i can hold quarried loot right now. */
	public boolean cargo(int i) { return i >= 1 && i < CHEST_SLOT || i >= BASE_SLOTS && chested(); }

	/** Free room for at least one more kind of item. */
	public boolean hasRoom() {
		for (int i = 1; i < SLOTS; i++) if (cargo(i) && items.get(i).isEmpty()) return true;
		return false;
	}

	public boolean emptied() {
		for (int i = 1; i < SLOTS; i++) if (i != CHEST_SLOT && !items.get(i).isEmpty()) return false;
		return true;
	}

	public static final Codec<MinerState> CODEC = RecordCodecBuilder.create(i -> i.group(
		ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(s -> List.copyOf(s.items)),
		Codec.INT.listOf().fieldOf("numbers").forGetter(s -> List.of(s.width, s.length, s.depth, s.facing, s.index, s.phase, s.status, s.skipped ? 1 : 0, s.heading, s.task)),
		Codec.LONG.fieldOf("home").forGetter(s -> s.home)
	).apply(i, (items, n, home) -> {
		MinerState s = new MinerState();
		for (int k = 0; k < Math.min(SLOTS, items.size()); k++) s.items.set(k, items.get(k));
		s.width = n.get(0); s.length = n.get(1); s.depth = n.get(2);
		s.facing = n.get(3); s.index = n.get(4); s.phase = n.get(5); s.status = n.get(6); s.skipped = n.size() > 7 && n.get(7) == 1; s.heading = n.size() > 8 ? n.get(8) : -1;
		s.task = n.size() > 9 ? n.get(9) : 0; // older saves only quarried
		s.home = home;
		return s;
	}));
}
