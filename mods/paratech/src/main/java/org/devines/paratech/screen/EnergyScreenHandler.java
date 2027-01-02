package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.BatteryBankBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.power.BatteryItem;

/** Generators (numbers: 0 energy, 1 RF made per tick, 2 the most it stores) and the battery banks (0 energy, 1 the most it stores; and two battery slots). */
public class EnergyScreenHandler extends ParaScreenHandler {
	public final boolean bank;

	public EnergyScreenHandler(int syncId, PlayerInventory player, boolean bank) {
		this(syncId, player, bank, new SimpleInventory(bank ? 2 : 0) {
			@Override public boolean isValid(int slot, ItemStack stack) { return stack.getItem() instanceof BatteryItem; }
		}, numbers(bank ? 2 : 3));
	}

	public EnergyScreenHandler(int syncId, PlayerInventory player, MachineBlockEntity machine) { this(syncId, player, machine instanceof BatteryBankBlockEntity, machine, machine.gui); }

	private EnergyScreenHandler(int syncId, PlayerInventory player, boolean bank, Inventory machine, PropertyDelegate data) {
		super(bank ? ModScreens.BATTERY_BANK : ModScreens.GENERATOR, syncId, player, machine, data, 176, 166);
		this.bank = bank;
		if (bank) {
			machineSlot(BatteryBankBlockEntity.SLOT_DRAIN, 44, 48);
			machineSlot(BatteryBankBlockEntity.SLOT_CHARGE, 116, 48);
		}
		playerSlots(player);
	}
}
