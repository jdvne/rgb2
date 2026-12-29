package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.PlacingMachineBlockEntity;

/** Nine slots of blocks and buckets to place, and one for the empty buckets. Numbers: 0 energy, 1 progress, 2 the {@link PlacingMachineBlockEntity.Status}. */
public class PlacingMachineScreenHandler extends ParaScreenHandler {
	public PlacingMachineScreenHandler(int syncId, PlayerInventory player) {
		this(syncId, player, new SimpleInventory(PlacingMachineBlockEntity.SLOTS) {
			@Override public boolean isValid(int slot, ItemStack stack) { return slot < PlacingMachineBlockEntity.INPUTS && PlacingMachineBlockEntity.places(stack); }
		}, numbers(3));
	}

	public PlacingMachineScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.PLACING_MACHINE, syncId, player, machine, data, 176, 178);
		for (int i = 0; i < PlacingMachineBlockEntity.INPUTS; i++) machineSlot(i, 44 + i % 3 * 18, 18 + i / 3 * 18);
		outputSlot(PlacingMachineBlockEntity.SLOT_BUCKETS, 146, 36);
		playerSlots(player);
	}
}
