package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.PropertyDelegate;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.AlloyFurnaceBlockEntity;
import org.devines.paratech.machine.AlloyMachineBlockEntity;

/** The Alloy Furnace and, {@link #powered}, the Alloy Machine. Numbers: 0 energy, 1 progress, 2 of how many ticks, 3 heat left (furnace only). */
public class AlloyScreenHandler extends ParaScreenHandler {
	public final boolean powered;

	public AlloyScreenHandler(int syncId, PlayerInventory player, boolean powered) {
		this(syncId, player, powered, new SimpleInventory(powered ? AlloyMachineBlockEntity.SLOTS : AlloyFurnaceBlockEntity.SLOTS) {
			@Override public boolean isValid(int slot, ItemStack stack) { return powered || (slot == AlloyFurnaceBlockEntity.SLOT_FUEL) == stack.isOf(Items.LAVA_BUCKET); }
		}, numbers(powered ? 3 : 4));
	}

	public AlloyScreenHandler(int syncId, PlayerInventory player, boolean powered, Inventory machine, PropertyDelegate data) {
		super(powered ? ModScreens.ALLOY_MACHINE : ModScreens.ALLOY_FURNACE, syncId, player, machine, data, 176, 166);
		this.powered = powered;
		for (int i = 0; i < AlloyFurnaceBlockEntity.INPUTS; i++) machineSlot(i, 30 + i * 18, powered ? 36 : 20);
		if (!powered) machineSlot(AlloyFurnaceBlockEntity.SLOT_FUEL, 48, 56);
		outputSlot(powered ? AlloyMachineBlockEntity.SLOT_OUTPUT : AlloyFurnaceBlockEntity.SLOT_OUTPUT, 130, 36);
		playerSlots(player);
	}
}
