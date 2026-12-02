package org.devines.cheloniculture.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.block.IncubatorBlockEntity;

/**
 * Container for the incubator GUI: three machine slots (tags, modifier, fuel) plus the player's inventory.
 * Clutch progress and fuel are synced through the property delegate (see IncubatorBlockEntity.DATA_COUNT).
 */
public class IncubatorScreenHandler extends ScreenHandler {
	/** Machine slot positions (relative to the GUI's top-left). Kept here so the screen can draw around them. */
	public static final int[] SLOT_X = {26, 80, 134};
	public static final int SLOT_Y = 96;
	public static final int INV_TOP = 160;

	public final Inventory inventory;
	public final PropertyDelegate data;

	public IncubatorScreenHandler(int syncId, PlayerInventory playerInventory) {
		this(syncId, playerInventory, new SimpleInventory(IncubatorBlockEntity.SIZE), new ArrayPropertyDelegate(IncubatorBlockEntity.DATA_COUNT));
	}

	public IncubatorScreenHandler(int syncId, PlayerInventory playerInventory, Inventory inventory, PropertyDelegate data) {
		super(ModScreens.INCUBATOR, syncId);
		checkSize(inventory, IncubatorBlockEntity.SIZE);
		checkDataCount(data, IncubatorBlockEntity.DATA_COUNT);
		this.inventory = inventory;
		this.data = data;
		inventory.onOpen(playerInventory.player);
		for (int i = 0; i < IncubatorBlockEntity.SIZE; i++) addSlot(new RuleSlot(inventory, i, SLOT_X[i], SLOT_Y));
		addPlayerSlots(playerInventory, 8, INV_TOP);
		addProperties(data);
	}

	/** A machine slot that only takes what the incubator accepts (checked identically on client and server). */
	private static final class RuleSlot extends Slot {
		private final int index;
		RuleSlot(Inventory inventory, int index, int x, int y) { super(inventory, index, x, y); this.index = index; }

		@Override public boolean canInsert(ItemStack stack) { return IncubatorBlockEntity.accepts(index, stack); }
	}

	@Override
	public boolean canUse(PlayerEntity player) { return inventory.canPlayerUse(player); }

	@Override
	public void onClosed(PlayerEntity player) {
		super.onClosed(player);
		inventory.onClose(player);
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		ItemStack moved = ItemStack.EMPTY;
		Slot slot = slots.get(index);
		if (slot != null && slot.hasStack()) {
			ItemStack stack = slot.getStack();
			moved = stack.copy();
			int machine = IncubatorBlockEntity.SIZE, end = slots.size();
			if (index < machine) {
				if (!insertItem(stack, machine, end, true)) return ItemStack.EMPTY;
			} else {
				int target = -1;
				for (int i = 0; i < machine; i++) if (IncubatorBlockEntity.accepts(i, stack)) { target = i; break; }
				if (target >= 0) {
					if (!insertItem(stack, target, target + 1, false)) return ItemStack.EMPTY;
				} else if (index < machine + 27) {
					if (!insertItem(stack, machine + 27, end, false)) return ItemStack.EMPTY;   // main inventory -> hotbar
				} else if (!insertItem(stack, machine, machine + 27, false)) {
					return ItemStack.EMPTY;                                                        // hotbar -> main inventory
				}
			}
			if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY); else slot.markDirty();
			if (stack.getCount() == moved.getCount()) return ItemStack.EMPTY;
			slot.onTakeItem(player, stack);
		}
		return moved;
	}
}
