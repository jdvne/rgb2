package org.devines.cheloniculture.behavior;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.util.collection.DefaultedList;

import java.util.ArrayList;
import java.util.List;

/**
 * A mining or farmer turtle's saved state. Mutable: the screen and the tick both work on the same instance. A farmer uses
 * slot 0 for an optional hoe, {@link #task} for a {@link FarmerTask}, and the field settings below.
 */
public final class MinerState {
	/** Slot 0 is the pickaxe, 1-9 cargo, 10 holds a chest, the chest opens up slots 11-37, and 38 is fuel (kelp). */
	public static final int CHEST_SLOT = 10, BASE_SLOTS = 11, FUEL_SLOT = 38, SLOTS = 39;
	/** Phases. A farmer's field pass is {@link #DIG}, its stationary watch {@link #BREAK}, and the pause between passes {@link #WAIT}. */
	public static final int IDLE = 0, DIG = 1, UNLOAD = 2, FINISH = 3, BREAK = 4, TRAVEL = 5, WAIT = 6;

	public final DefaultedList<ItemStack> items = DefaultedList.ofSize(SLOTS, ItemStack.EMPTY);
	/** Quarry box; depth 0 means no limit: down until the world ends. */
	public int width = 3, length = 3, depth = 0;
	/** Tunnel cross-section and length. */
	public int tunnelWidth = 1, tunnelHeight = 2, tunnelLength = 32;
	/** Horizontal quarter turns the turtle faces; -1 until it is first set down. */
	public int heading = -1;
	public long home;
	/** The current job has left something in place. */
	public boolean skipped;
	public int facing, index, phase = IDLE, status = Miner.READY;
	/** The chosen {@link MinerTask}'s ordinal. */
	public int task;
	/** Switched on: holds still and works. Off: an ordinary turtle (wanders, follows seagrass, breeds); the job waits. */
	public boolean on = true;
	/** Fuel points already burned into it; a block costs one (two while Mending repairs the pickaxe). */
	public int fuel;
	/** Burn time the current fuel started from, for the screen's burn bar (not saved: after a reload the bar starts from what is left). */
	public int burnMax;
	/** The move task's coordinates are offsets from where it stands, not world coordinates. */
	public boolean relative = true;
	/** Where a {@link #TRAVEL} goes, and the phase it takes up on arrival. */
	public long target;
	public int then = IDLE;
	/** A farmer's field: width (to its right), length (ahead) and height (layers up, for vine walls and stacked beds). */
	public int fieldWidth = 9, fieldLength = 9, fieldHeight = 1;
	/** Minutes a farmer waits at home between field passes, and the ticks left of the current wait. */
	public int delay = Farmer.DEFAULT_DELAY, wait;

	public FarmerTask farmerTask() { return FarmerTask.of(task); }

	public MinerTask task() { return MinerTask.of(task); }

	public boolean chested() { return !items.get(CHEST_SLOT).isEmpty(); }

	/** Slots that hold what it dug up (whether or not usable right now). */
	public static boolean loot(int i) { return i >= 1 && i < SLOTS && i != CHEST_SLOT && i != FUEL_SLOT; }

	/** Whether slot i can hold quarried loot right now. */
	public boolean cargo(int i) { return i >= 1 && i < CHEST_SLOT || i >= BASE_SLOTS && i < FUEL_SLOT && chested(); }

	/** Free room for at least one more kind of item. */
	public boolean hasRoom() {
		for (int i = 1; i < SLOTS; i++) if (cargo(i) && items.get(i).isEmpty()) return true;
		return false;
	}

	public boolean emptied() {
		for (int i = 1; i < SLOTS; i++) if (loot(i) && !items.get(i).isEmpty()) return false;
		return true;
	}

	public static final Codec<MinerState> CODEC = RecordCodecBuilder.create(i -> i.group(
		ItemStack.OPTIONAL_CODEC.listOf().fieldOf("items").forGetter(s -> List.copyOf(s.items)),
		Codec.INT.listOf().fieldOf("numbers").forGetter(MinerState::numbers),
		Codec.LONG.fieldOf("home").forGetter(s -> s.home),
		Codec.LONG.optionalFieldOf("target", 0L).forGetter(s -> s.target)
	).apply(i, (items, n, home, target) -> {
		MinerState s = new MinerState();
		for (int k = 0; k < Math.min(SLOTS, items.size()); k++) s.items.set(k, items.get(k));
		s.width = n.get(0); s.length = n.get(1); s.depth = n.get(2);
		s.facing = n.get(3); s.index = n.get(4); s.phase = n.get(5); s.status = n.get(6); s.skipped = n.size() > 7 && n.get(7) == 1; s.heading = n.size() > 8 ? n.get(8) : -1;
		s.task = n.size() > 9 ? n.get(9) : 0; // older saves only quarried
		if (n.size() > 18) { // older saves: on, unfueled, default tunnel
			s.on = n.get(10) == 1; s.fuel = n.get(11);
			s.tunnelWidth = n.get(12); s.tunnelHeight = n.get(13); s.tunnelLength = n.get(14);
			s.relative = n.get(15) == 1; s.then = n.get(16);
		}
		if (n.size() > 23) { // older saves: no farmer settings
			s.fieldWidth = n.get(19); s.fieldLength = n.get(20); s.fieldHeight = n.get(21); s.delay = n.get(22); s.wait = n.get(23);
		}
		s.home = home;
		s.target = target;
		return s;
	}));

	private List<Integer> numbers() {
		List<Integer> n = new ArrayList<>(List.of(width, length, depth, facing, index, phase, status, skipped ? 1 : 0, heading, task));
		n.addAll(List.of(on ? 1 : 0, fuel, tunnelWidth, tunnelHeight, tunnelLength, relative ? 1 : 0, then, 0, 0)); // two spare
		n.addAll(List.of(fieldWidth, fieldLength, fieldHeight, delay, wait));
		return n;
	}
}
