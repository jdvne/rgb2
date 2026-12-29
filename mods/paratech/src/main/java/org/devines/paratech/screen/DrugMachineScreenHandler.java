package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import org.devines.paratech.ModScreens;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.machine.DrugMachineBlockEntity;

/** The Drug Machine. Numbers: 0 energy, 1 progress, 2 of how many ticks, 3 the {@link DrugMachineBlockEntity.Status}, 4 droplets in the tank, 5 of which fluid (raw id). */
public class DrugMachineScreenHandler extends ParaScreenHandler {
	public DrugMachineScreenHandler(int syncId, PlayerInventory player) {
		this(syncId, player, new SimpleInventory(DrugMachineBlockEntity.SLOTS) {
			// so that shift-clicking looks right before the server has its say
			@Override public boolean isValid(int slot, ItemStack stack) {
				return switch (slot) {
					case DrugMachineBlockEntity.SLOT_FLUID -> DrugMachineBlockEntity.holdsFluid(stack);
					case DrugMachineBlockEntity.SLOT_BOTTLE -> stack.isOf(Items.GLASS_BOTTLE);
					case DrugMachineBlockEntity.SLOT_DATA -> stack.getItem() instanceof DataToolItem;
					default -> slot < DrugMachineBlockEntity.INPUTS;
				};
			}
		}, numbers(6));
	}

	public DrugMachineScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.DRUG_MACHINE, syncId, player, machine, data, 176, 178);
		// what has a slot of its own goes there first, when shift-clicked
		machineSlot(new Slot(machine, DrugMachineBlockEntity.SLOT_FLUID, 46, 17) {
			@Override public boolean canInsert(ItemStack stack) { return inventory.isValid(getIndex(), stack); }
			@Override public int getMaxItemCount() { return 1; }
		});
		machineSlot(DrugMachineBlockEntity.SLOT_BOTTLE, 46, 53);
		machineSlot(DrugMachineBlockEntity.SLOT_DATA, 105, 56);
		for (int i = 0; i < DrugMachineBlockEntity.INPUTS; i++) machineSlot(i, 72, 17 + 18 * i);
		outputSlot(DrugMachineBlockEntity.SLOT_OUTPUT, 140, 33);
		playerSlots(player);
	}
}
