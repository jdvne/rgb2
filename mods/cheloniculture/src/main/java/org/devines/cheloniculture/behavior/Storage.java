package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.collection.DefaultedList;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.BarrelScreenHandler;
import org.devines.cheloniculture.screen.StorageScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The built-in chest of the storage, large storage and warehouse turtles, and the barrel turtle's barrel ({@link #slots} has the
 * sizes), opened with sneak + empty hand by anyone. More than one double chest's worth opens a screen with pages
 * ({@link StorageScreenHandler}); a barrel holds one item only and has its own screen ({@link Barrel}). It is
 * part of the turtle, so there is nothing to equip; the contents spill when the turtle dies or is packed into a carrier
 * (via {@code Saddles.drop}), so they never travel through machines.
 */
public final class Storage {
	/** One screenful: a double chest. */
	public static final int PAGE = StorageScreenHandler.PAGE;
	/** How many players have each storage turtle open, so the lid stays up until the last one closes it. */
	private static final Map<TurtleEntity, Integer> VIEWERS = new WeakHashMap<>();

	/** How many slots a type has built in (whole pages, but for the barrel); 0 for a turtle without a chest. */
	public static int slots(TurtleType type) {
		if (type == TurtleTypes.STORAGE) return PAGE;
		if (type == TurtleTypes.BARREL) return Barrel.STACKS;
		if (type == TurtleTypes.LARGE_STORAGE) return 2 * PAGE;
		if (type == TurtleTypes.WAREHOUSE) return 6 * PAGE;
		return 0;
	}

	public static boolean is(TurtleEntity t) { return slots(Roles.of(t)) > 0; }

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
		int size = Math.max(PAGE, slots(Roles.of(t)));
		if (items == null || items.size() < size) { // new, or saved by a type with less room
			DefaultedList<ItemStack> grown = DefaultedList.ofSize(size, ItemStack.EMPTY);
			if (items != null) for (int i = 0; i < items.size(); i++) grown.set(i, items.get(i));
			items = grown;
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
		boolean barrel = Roles.of(t) == TurtleTypes.BARREL;
		return new SimpleInventory(items.size()) {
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
					t.playSound(barrel ? SoundEvents.BLOCK_BARREL_OPEN : SoundEvents.BLOCK_CHEST_OPEN, 0.6f, 1.1f);
				}
			}
			@Override public void onClose(PlayerEntity p) {
				if (p.isSpectator() || t.getWorld().isClient) return;
				Integer left = VIEWERS.computeIfPresent(t, (k, n) -> n > 1 ? n - 1 : null);
				if (left == null) {
					t.removeAttached(ModAttachments.STORAGE_OPEN);
					t.playSound(barrel ? SoundEvents.BLOCK_BARREL_CLOSE : SoundEvents.BLOCK_CHEST_CLOSE, 0.6f, 1.1f);
				}
			}
			@Override public boolean canPlayerUse(PlayerEntity p) {
				return t.isAlive() && t.getAttached(ModAttachments.STORAGE) == items && p.squaredDistanceTo(t) < 64;
			}
		};
	}

	private static void open(TurtleEntity t, PlayerEntity player) {
		if (Roles.of(t) == TurtleTypes.BARREL) {
			// one from before barrels held a single item hands back the rest
			List<ItemStack> others = Barrel.sort(t);
			if (!others.isEmpty() && t.getWorld() instanceof ServerWorld world) {
				for (ItemStack stack : others) t.dropStack(world, stack);
				player.sendMessage(Text.translatable("message.cheloniculture.barrel_sorted"), false);
			}
			player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, inventory, p) -> new BarrelScreenHandler(id, inventory, t), t.getDisplayName()));
			return;
		}
		int pages = items(t).size() / PAGE;
		if (pages > 1) {
			player.openHandledScreen(new ExtendedScreenHandlerFactory<Integer>() {
				@Override public Integer getScreenOpeningData(ServerPlayerEntity p) { return pages; }
				@Override public Text getDisplayName() { return t.getDisplayName(); }
				@Override public ScreenHandler createMenu(int id, PlayerInventory inventory, PlayerEntity p) {
					return new StorageScreenHandler(id, inventory, view(t), pages);
				}
			});
			return;
		}
		player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
			(id, inventory, p) -> GenericContainerScreenHandler.createGeneric9x6(id, inventory, view(t)), t.getDisplayName()));
	}

	private Storage() {}
}
