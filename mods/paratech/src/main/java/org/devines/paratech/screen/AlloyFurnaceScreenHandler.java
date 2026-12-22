package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.PropertyDelegate;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.AlloyFurnaceBlockEntity;

/** Numbers: 1 progress, 2 of how many ticks, 3 heat left. */
public class AlloyFurnaceScreenHandler extends ParaScreenHandler {
	public AlloyFurnaceScreenHandler(int syncId, PlayerInventory player) {
		this(syncId, player, new SimpleInventory(AlloyFurnaceBlockEntity.SLOTS) {
			@Override public boolean isValid(int slot, ItemStack stack) { return (slot == AlloyFurnaceBlockEntity.SLOT_FUEL) == stack.isOf(Items.LAVA_BUCKET); }
		}, numbers(4));
	}

	public AlloyFurnaceScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.ALLOY_FURNACE, syncId, player, machine, data, 176, 166);
		for (int i = 0; i < AlloyFurnaceBlockEntity.INPUTS; i++) machineSlot(i, 30 + i * 18, 20);
		machineSlot(AlloyFurnaceBlockEntity.SLOT_FUEL, 48, 56);
		outputSlot(AlloyFurnaceBlockEntity.SLOT_OUTPUT, 130, 36);
		playerSlots(player);
	}
}
