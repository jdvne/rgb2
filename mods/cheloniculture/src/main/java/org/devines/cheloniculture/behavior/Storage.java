package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.collection.DefaultedList;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The storage turtle's built-in chest: a double chest's worth of slots (54), opened with sneak + empty hand by anyone. It is
 * part of the turtle, so there is nothing to equip; the contents spill when the turtle dies or is packed into a carrier
 * (via {@code Saddles.drop}), so they never travel through machines.
 */
public final class Storage {
	public static final int SIZE = 54;
	/** How many players have each storage turtle open, so the lid stays up until the last one closes it. */
	private static final Map<TurtleEntity, Integer> VIEWERS = new WeakHashMap<>();

	public static boolean is(TurtleEntity t) { return Roles.of(t) == TurtleTypes.STORAGE; }

	/** Sneak + empty hand opens the chest. Null = not for us (feeding, pliers, carriers and so on still work). */
	@Nullable
	public static ActionResult interact(TurtleEntity t, PlayerEntity player, Hand hand) {
		if (hand != Hand.MAIN_HAND || !is(t) || !player.shouldCancelInteraction() || !player.getStackInHand(hand).isEmpty()) return null;
		if (!t.getWorld().isClient) open(t, player);
		return ActionResult.SUCCESS;
	}

	/** The chest's items, created on first use. */
	public static DefaultedList<ItemStack> items(TurtleEntity t) {
		DefaultedList<ItemStack> items = t.getAttached(ModAttachments.STORAGE);
		if (items == null) {
			items = DefaultedList.ofSize(SIZE, ItemStack.EMPTY);
			t.setAttached(ModAttachments.STORAGE, items);
		}
		return items;
	}

	/** Anything inside: such a turtle is kept (never released or swims off). */
	public static boolean hasItems(TurtleEntity t) {
		List<ItemStack> items = t.getAttached(ModAttachments.STORAGE);
		return items != null && items.stream().anyMatch(s -> !s.isEmpty());
	}

	/** Spill everything. Safe to call on any turtle, any number of times. */
	public static void drop(ServerWorld world, TurtleEntity t) {
		List<ItemStack> items = t.removeAttached(ModAttachments.STORAGE);
		if (items == null) return;
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.set(i, ItemStack.EMPTY); // an open screen must not keep a copy
			if (!stack.isEmpty()) t.dropStack(world, stack);
		}
	}

	/** A live view of the turtle's items, unusable once the turtle is gone. */
	public static SimpleInventory view(TurtleEntity t) {
		DefaultedList<ItemStack> items = items(t);
		return new SimpleInventory(SIZE) {
			@Override public ItemStack getStack(int i) { return items.get(i); }
			@Override public void setStack(int i, ItemStack stack) { items.set(i, stack); }
			@Override public ItemStack removeStack(int i, int n) { return items.get(i).split(n); }
			@Override public ItemStack removeStack(int i) { return items.set(i, ItemStack.EMPTY); }
			@Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
			@Override public void markDirty() { t.setPersistent(); }
			@Override public void onOpen(PlayerEntity p) {
				if (p.isSpectator() || t.getWorld().isClient) return;
				if (VIEWERS.merge(t, 1, Integer::sum) == 1) {
					t.setAttached(ModAttachments.STORAGE_OPEN, true);
					t.playSound(SoundEvents.BLOCK_CHEST_OPEN, 0.6f, 1.1f);
				}
			}
			@Override public void onClose(PlayerEntity p) {
				if (p.isSpectator() || t.getWorld().isClient) return;
				Integer left = VIEWERS.computeIfPresent(t, (k, n) -> n > 1 ? n - 1 : null);
				if (left == null) {
					t.removeAttached(ModAttachments.STORAGE_OPEN);
					t.playSound(SoundEvents.BLOCK_CHEST_CLOSE, 0.6f, 1.1f);
				}
			}
			@Override public boolean canPlayerUse(PlayerEntity p) {
				return t.isAlive() && t.getAttached(ModAttachments.STORAGE) == items && p.squaredDistanceTo(t) < 64;
			}
		};
	}

	private static void open(TurtleEntity t, PlayerEntity player) {
		player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
			(id, inventory, p) -> GenericContainerScreenHandler.createGeneric9x6(id, inventory, view(t)), t.getDisplayName()));
	}

	private Storage() {}
}
