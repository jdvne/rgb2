package org.devines.devinemod.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import org.devines.devinemod.ModScreens;
import org.devines.devinemod.item.LithiumBatteryItem;
import org.devines.devinemod.machine.SimpleGeneratorBlockEntity;

/** Data: 0 energy, 1 flame left (per mille), 2 burn ticks toward the next SPU. */
public class SimpleGeneratorScreenHandler extends MachineScreenHandler {
	public static final int FUEL_X = 56, FUEL_Y = 35, BATTERY_X = 116, BATTERY_Y = 35;

	public SimpleGeneratorScreenHandler(int syncId, PlayerInventory inv) {
		this(syncId, inv, new SimpleInventory(2) {
			// client copy: the real check (fuel registry) runs on the server
			@Override public boolean isValid(int slot, ItemStack stack) { return slot == 0 ? !(stack.getItem() instanceof LithiumBatteryItem) : stack.getItem() instanceof LithiumBatteryItem; }
		}, new ArrayPropertyDelegate(3));
	}

	public SimpleGeneratorScreenHandler(int syncId, PlayerInventory inv, Inventory machine, PropertyDelegate data) {
		super(ModScreens.SIMPLE_GENERATOR, syncId, inv, machine, data);
		machineSlot(machine, SimpleGeneratorBlockEntity.SLOT_FUEL, FUEL_X, FUEL_Y);
		machineSlot(machine, SimpleGeneratorBlockEntity.SLOT_BATTERY, BATTERY_X, BATTERY_Y);
		addPlayerSlots(inv);
	}
}
