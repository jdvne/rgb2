package org.devines.cheloniculture.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.Property;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.devines.cheloniculture.ModScreens;

/**
 * A chest too big for one screen (large storage and warehouse turtles): a double chest's slots showing one page at a time.
 * The server owns the page (a button click asks for one) and the ordinary slot sync then sends what is on it, so the client
 * only ever holds the page it sees.
 */
public class StorageScreenHandler extends ScreenHandler {
	/** Slots per page: a double chest. */
	public static final int PAGE = 54;

	public final int pages;
	private final Inventory chest;
	private final Property page = Property.create();

	/** Client: 54 blank slots for the server to fill. */
	public StorageScreenHandler(int syncId, PlayerInventory playerInventory, int pages) { this(syncId, playerInventory, new SimpleInventory(PAGE), pages); }

	/** Server: {@code chest} has {@code pages} times {@link #PAGE} slots. */
	public StorageScreenHandler(int syncId, PlayerInventory playerInventory, Inventory chest, int pages) {
		super(ModScreens.STORAGE, syncId);
		this.chest = chest;
		this.pages = pages;
		addProperty(page);
		chest.onOpen(playerInventory.player);
		Inventory window = new Window();
		for (int row = 0; row < 6; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(window, col + row * 9, 8 + col * 18, 18 + row * 18));
		addPlayerSlots(playerInventory, 8, 140);
	}

	/** The page showing, from 0. */
	public int page() { return page.get(); }

	/** The button id is the page to show. */
	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (id < 0 || id >= pages) return false;
		page.set(id);
		return true;
	}

	@Override public boolean canUse(PlayerEntity player) { return chest.canPlayerUse(player); }

	@Override
	public void onClosed(PlayerEntity player) {
		super.onClosed(player);
		chest.onClose(player);
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), copy = stack.copy();
		if (index < PAGE ? !insertItem(stack, PAGE, slots.size(), true) : !insertItem(stack, 0, PAGE, false)) return ItemStack.EMPTY;
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
		else slot.markDirty();
		return copy;
	}

	/** The page of the chest that is showing. On the client the stand-in inventory is just that page. */
	private final class Window implements Inventory {
		private int at(int slot) { return chest.size() > PAGE ? page.get() * PAGE + slot : slot; }

		@Override public int size() { return PAGE; }
		@Override public boolean isEmpty() { return chest.isEmpty(); }
		@Override public ItemStack getStack(int slot) { return chest.getStack(at(slot)); }
		@Override public ItemStack removeStack(int slot, int amount) { return chest.removeStack(at(slot), amount); }
		@Override public ItemStack removeStack(int slot) { return chest.removeStack(at(slot)); }
		@Override public void setStack(int slot, ItemStack stack) { chest.setStack(at(slot), stack); }
		@Override public void markDirty() { chest.markDirty(); }
		@Override public boolean canPlayerUse(PlayerEntity player) { return chest.canPlayerUse(player); }
		@Override public void clear() { for (int i = 0; i < PAGE; i++) setStack(i, ItemStack.EMPTY); }
	}
}
