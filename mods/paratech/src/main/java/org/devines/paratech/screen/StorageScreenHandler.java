package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import org.devines.paratech.ModScreens;
import org.devines.paratech.storage.StorageBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Containers count items rather than stack them, so their slots are ghosts showing one item, with the count as a property.
 * Left-click puts the held stack in or takes a stack out, right-click one or half, shift-click sends a stack to the player;
 * clicking an empty set entry with nothing held clears it.
 */
public class StorageScreenHandler extends ParaScreenHandler {
	public final int entries;
	@Nullable private final StorageBlockEntity storage;

	public StorageScreenHandler(int syncId, PlayerInventory player, int entries) { this(syncId, player, entries, null, new SimpleInventory(entries), new ArrayPropertyDelegate(entries)); }

	public StorageScreenHandler(int syncId, PlayerInventory player, StorageBlockEntity be) {
		this(syncId, player, be.kind.entries, be, view(be.kind.entries, i -> be.entries.get(i).icon()), new PropertyDelegate() {
			@Override public int get(int i) { return (int) be.entries.get(i).amount; }
			@Override public void set(int i, int value) {}
			@Override public int size() { return be.kind.entries; }
		});
	}

	private StorageScreenHandler(int syncId, PlayerInventory player, int entries, @Nullable StorageBlockEntity be, Inventory shown, PropertyDelegate data) {
		super(entries == 1 ? ModScreens.CONTAINER : ModScreens.CATALOG, syncId, player, shown, data, 176, entries == 1 ? 148 : 256);
		this.entries = entries;
		this.storage = be;
		int columns = entries == 1 ? 1 : 8, x0 = entries == 1 ? 80 : 17;
		for (int i = 0; i < entries; i++) {
			int at = i;
			ghost(shown, i, x0 + i % columns * 18, (entries == 1 ? 26 : 18) + i / columns * 18, (p, button, shift) -> click(p, at, button, shift));
		}
		playerSlots(player);
	}

	public int count(int entry) { return data.get(entry); }

	private void click(PlayerEntity player, int i, int button, boolean shift) {
		if (storage == null) return;
		StorageBlockEntity.Entry e = storage.entries.get(i);
		ItemStack held = getCursorStack();
		if (shift) {
			ItemStack out = e.take(64);
			insertItem(out, machineSlots, slots.size(), true);
			if (!out.isEmpty()) e.put(out, out.getCount());
		} else if (!held.isEmpty()) {
			held.decrement(e.put(held, button == 1 ? 1 : held.getCount()));
		} else if (e.amount == 0) {
			e.assign(ItemVariant.blank());
		} else {
			int stack = (int) Math.min(e.amount, e.variant.toStack().getMaxCount());
			setCursorStack(e.take(button == 1 ? (stack + 1) / 2 : stack));
		}
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (storage != null && index >= machineSlots && slot.hasStack()) {
			slot.getStack().decrement(storage.quickInsert(slot.getStack()));
			slot.markDirty();
		}
		return ItemStack.EMPTY;
	}

	@Override
	public boolean canUse(PlayerEntity player) { return storage == null || Inventory.canPlayerUse(storage, player); }
}
