package org.devines.rubies.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;

/**
 * Base for the machine screens: machine slots first, then the player's inventory (y 84) and hotbar (y 142). Shift-click
 * moves into the first machine slot that accepts the item, or back to the player.
 */
public abstract class MachineScreenHandler extends ScreenHandler {
	protected final Inventory inventory;
	protected final PropertyDelegate data;
	private int machineSlots;

	protected MachineScreenHandler(ScreenHandlerType<?> type, int syncId, PlayerInventory playerInv, Inventory inventory, PropertyDelegate data) {
		super(type, syncId);
		checkSize(inventory, inventory.size());
		checkDataCount(data, data.size());
		this.inventory = inventory;
		this.data = data;
		addProperties(data);
		inventory.onOpen(playerInv.player);
	}

	/** A machine slot that only takes what the machine accepts ({@link Inventory#isValid}). */
	protected Slot machineSlot(Inventory inv, int index, int x, int y) {
		machineSlots++;
		return addSlot(new Slot(inv, index, x, y) {
			@Override public boolean canInsert(ItemStack stack) { return inv.isValid(index, stack); }
			/** Vanilla asks canInsert of whatever is in the slot; an empty one must say yes, or REI's + refuses to fill it. */
			@Override public boolean canTakePartial(PlayerEntity player) { return !hasStack() || super.canTakePartial(player); }
		});
	}

	/** Any custom slot that belongs to the machine side (must be added before the player slots). */
	protected Slot addMachineSlot(Slot slot) {
		machineSlots++;
		return addSlot(slot);
	}

	/** A slot the player can only take from. */
	protected Slot outputSlot(Inventory inv, int index, int x, int y) {
		machineSlots++;
		return addSlot(new Slot(inv, index, x, y) {
			@Override public boolean canInsert(ItemStack stack) { return false; }
		});
	}

	protected void addPlayerSlots(PlayerInventory playerInv) { addPlayerSlots(playerInv, 84); }

	/** The inventory from {@code y} down, for a screen taller than usual. */
	protected void addPlayerSlots(PlayerInventory playerInv, int y) {
		for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(playerInv, col + row * 9 + 9, 8 + col * 18, y + row * 18));
		for (int col = 0; col < 9; col++) addSlot(new Slot(playerInv, col, 8 + col * 18, y + 58));
	}

	public int machineSlots() { return machineSlots; }

	public int get(int index) { return data.get(index); }

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), original = stack.copy();
		if (index < machineSlots) {
			if (!insertItem(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
			slot.onQuickTransfer(stack, original);
		} else {
			boolean moved = false;
			for (int i = 0; i < machineSlots && !stack.isEmpty(); i++) {
				if (slots.get(i).canInsert(stack) && insertItem(stack, i, i + 1, false)) moved = true;
			}
			if (!moved) return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
		else slot.markDirty();
		if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
		slot.onTakeItem(player, stack);
		return original;
	}

	@Override
	public boolean canUse(PlayerEntity player) { return inventory.canPlayerUse(player); }

	@Override
	public void onClosed(PlayerEntity player) {
		super.onClosed(player);
		inventory.onClose(player);
	}
}
