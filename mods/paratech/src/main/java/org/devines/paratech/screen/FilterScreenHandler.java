package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModScreens;
import org.devines.paratech.tube.TubeFilterItem;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/** Nine ghost slots written straight to the filter in the player's hand. */
public class FilterScreenHandler extends ParaScreenHandler {
	private final ItemStack filter;
	private final BooleanSupplier held;

	public FilterScreenHandler(int syncId, PlayerInventory player) { this(syncId, player, ItemStack.EMPTY, () -> true); }

	public FilterScreenHandler(int syncId, PlayerInventory player, ItemStack filter, BooleanSupplier held) {
		super(ModScreens.FILTER, syncId, player, new SimpleInventory(TubeFilterItem.SIZE), numbers(1), 176, 138);
		this.filter = filter;
		this.held = held;
		List<Item> now = TubeFilterItem.list(filter);
		for (int i = 0; i < TubeFilterItem.SIZE; i++) {
			int at = i;
			if (i < now.size()) inventory.setStack(i, new ItemStack(now.get(i)));
			ghost(inventory, i, playerX + i * 18, 22, (p, button, shift) -> set(at, getCursorStack()));
		}
		playerSlots(player);
	}

	private void set(int slot, ItemStack stack) {
		for (int i = 0; i < TubeFilterItem.SIZE; i++) if (i != slot && !stack.isEmpty() && inventory.getStack(i).isOf(stack.getItem())) return;
		inventory.setStack(slot, stack.isEmpty() ? ItemStack.EMPTY : new ItemStack(stack.getItem()));
		List<Item> items = new ArrayList<>();
		for (int i = 0; i < TubeFilterItem.SIZE; i++) if (!inventory.getStack(i).isOf(Items.AIR)) items.add(inventory.getStack(i).getItem());
		if (items.isEmpty()) filter.remove(ModComponents.FILTER); else filter.set(ModComponents.FILTER, List.copyOf(items));
	}

	/** Shift-click an item of yours to add it to the list. */
	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!player.getWorld().isClient && index >= machineSlots && slot.hasStack())
			for (int i = 0; i < TubeFilterItem.SIZE; i++) if (inventory.getStack(i).isEmpty()) { set(i, slot.getStack()); break; }
		return ItemStack.EMPTY;
	}

	@Override public boolean canUse(PlayerEntity player) { return held.getAsBoolean(); }
}
