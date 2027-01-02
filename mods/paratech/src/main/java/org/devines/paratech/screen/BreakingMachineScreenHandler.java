package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.BreakingMachineBlockEntity;
import org.devines.paratech.tube.TubeFilterItem;

import java.util.List;

import static org.devines.paratech.machine.BreakingMachineBlockEntity.SLOT_FILTER;

/**
 * Nine slots of drops and one for a tube filter. While that is in, nine ghost slots show its list and change it, and a button turns the list round.
 * Numbers: 0 energy, 1 progress, 2 of how many ticks, 3 the {@link BreakingMachineBlockEntity.Status}, 4 whether the list is a blacklist.
 */
public class BreakingMachineScreenHandler extends ParaScreenHandler {
	public static final int SWITCH_LIST = 0;

	public BreakingMachineScreenHandler(int syncId, PlayerInventory player) {
		this(syncId, player, new SimpleInventory(BreakingMachineBlockEntity.SIZE) { @Override public boolean isValid(int slot, ItemStack stack) { return stack.getItem() instanceof TubeFilterItem; } }, numbers(5));
	}

	public BreakingMachineScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.BREAKING_MACHINE, syncId, player, machine, data, 176, 200);
		for (int i = 0; i < BreakingMachineBlockEntity.SLOTS; i++) outputSlot(i, 100 + i % 3 * 18, 18 + i / 3 * 18);
		machineSlot(new Slot(machine, SLOT_FILTER, 30, 35) {
			@Override public boolean canInsert(ItemStack stack) { return inventory.isValid(SLOT_FILTER, stack); }
			@Override public int getMaxItemCount() { return 1; }
		});
		Inventory list = player.player.getWorld().isClient ? new SimpleInventory(TubeFilterItem.SIZE) : view(TubeFilterItem.SIZE, this::listed);
		for (int i = 0; i < TubeFilterItem.SIZE; i++) {
			int at = i;
			ghost(list, i, playerX + i * 18, 86, (p, button, shift) -> set(at, getCursorStack().getItem()), this::filtered);
		}
		playerSlots(player);
	}

	/** Whether there is a filter in it. */
	public boolean filtered() { return !inventory.getStack(SLOT_FILTER).isEmpty(); }
	public boolean blacklist() { return get(4) != 0; }

	private ItemStack listed(int i) {
		List<Item> list = TubeFilterItem.list(inventory.getStack(SLOT_FILTER));
		return i < list.size() ? new ItemStack(list.get(i)) : ItemStack.EMPTY;
	}

	private void set(int at, Item item) {
		TubeFilterItem.set(inventory.getStack(SLOT_FILTER), at, item);
		inventory.markDirty();
	}

	/** Shift-click an item of yours to add it to the list, as in the filter's own screen. */
	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		if (index < machineSlots || !filtered()) return super.quickMove(player, index);
		if (!player.getWorld().isClient && slots.get(index).hasStack()) set(TubeFilterItem.SIZE, slots.get(index).getStack().getItem());
		return ItemStack.EMPTY;
	}

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (id != SWITCH_LIST || !filtered() || !(inventory instanceof BreakingMachineBlockEntity machine)) return false;
		machine.setBlacklist(!machine.blacklist());
		return true;
	}
}
