package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The barrel turtle's side of {@link Storage}: {@link #STACKS} stacks of one item, like the barrels of storage mods. They sit in
 * the ordinary storage slots, so saving, spilling and "has items" work as for the other storage turtles.
 *
 * <p>Barrel turtles used to be chests, so one from an older world may hold a mix. It keeps all of it until a player opens
 * it ({@link #sort}); meanwhile nothing that asks here can lose any of it.
 */
public final class Barrel {
	public static final int STACKS = 64;

	/** One of the item it is set to (the one it has most of), or empty. */
	public static ItemStack item(TurtleEntity t) {
		ItemStack best = ItemStack.EMPTY;
		int most = 0;
		List<ItemStack> items = Storage.items(t);
		for (int i = 0; i < items.size(); i++) {
			ItemStack s = items.get(i);
			if (s.isEmpty() || ItemStack.areItemsAndComponentsEqual(s, best)) continue;
			int n = count(items, s);
			if (n > most) {
				most = n;
				best = s;
			}
		}
		return best.copyWithCount(1);
	}

	private static int count(List<ItemStack> items, ItemStack of) {
		return items.stream().filter(s -> ItemStack.areItemsAndComponentsEqual(s, of)).mapToInt(ItemStack::getCount).sum();
	}

	/** How many of {@link #item} it holds. */
	public static int count(TurtleEntity t) {
		ItemStack item = item(t);
		return item.isEmpty() ? 0 : count(Storage.items(t), item);
	}

	/** The most of its item it can hold: 64 stacks, however high the item stacks. */
	public static int capacity(TurtleEntity t) {
		ItemStack item = item(t);
		return STACKS * (item.isEmpty() ? 64 : item.getMaxCount());
	}

	/** Put in up to {@code count} of the stack (left as it is). Returns how many went in: none of a second item. */
	public static int insert(TurtleEntity t, ItemStack stack, int count) {
		ItemStack item = item(t);
		if (stack.isEmpty() || !item.isEmpty() && !ItemStack.areItemsAndComponentsEqual(item, stack)) return 0;
		List<ItemStack> items = Storage.items(t);
		int want = Math.min(count, stack.getCount()), left = want;
		for (ItemStack s : items) {
			if (left == 0) break;
			if (!ItemStack.areItemsAndComponentsEqual(s, stack)) continue;
			int n = Math.min(left, s.getMaxCount() - s.getCount());
			if (n <= 0) continue;
			s.increment(n);
			left -= n;
		}
		for (int i = 0; i < items.size() && left > 0; i++) {
			if (!items.get(i).isEmpty()) continue;
			int n = Math.min(left, stack.getMaxCount());
			items.set(i, stack.copyWithCount(n));
			left -= n;
		}
		if (left < want) t.setPersistent();
		return want - left;
	}

	/** Take out up to {@code count} of its item, never more than one stack. */
	public static ItemStack take(TurtleEntity t, int count) {
		ItemStack item = item(t);
		if (item.isEmpty()) return ItemStack.EMPTY;
		List<ItemStack> items = Storage.items(t);
		int want = Math.min(count, item.getMaxCount()), left = want;
		for (int i = items.size() - 1; i >= 0 && left > 0; i--) {
			ItemStack s = items.get(i);
			if (!ItemStack.areItemsAndComponentsEqual(s, item)) continue;
			int n = Math.min(left, s.getCount());
			s.decrement(n);
			left -= n;
		}
		return want == left ? ItemStack.EMPTY : item.copyWithCount(want - left);
	}

	/** Remove everything that isn't {@link #item} and return it, for the caller to hand back. */
	public static List<ItemStack> sort(TurtleEntity t) {
		ItemStack item = item(t);
		List<ItemStack> others = new ArrayList<>(), items = Storage.items(t);
		for (int i = 0; i < items.size(); i++) {
			ItemStack s = items.get(i);
			if (!s.isEmpty() && !ItemStack.areItemsAndComponentsEqual(s, item)) others.add(items.set(i, ItemStack.EMPTY));
		}
		return others;
	}

	private Barrel() {}
}
