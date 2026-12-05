package org.devines.devinemod.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import org.devines.devinemod.ModScreens;
import org.devines.devinemod.item.LithiumBatteryItem;
import org.devines.devinemod.machine.BatteryBufferBlockEntity;

/** Data: 0 energy. */
public class BatteryBufferScreenHandler extends MachineScreenHandler {
	public static final int BATTERY_X = 80, BATTERY_Y = 35;

	public BatteryBufferScreenHandler(int syncId, PlayerInventory inv) {
		this(syncId, inv, new SimpleInventory(1) {
			@Override public boolean isValid(int slot, ItemStack stack) { return stack.getItem() instanceof LithiumBatteryItem; }
		}, new ArrayPropertyDelegate(1));
	}

	public BatteryBufferScreenHandler(int syncId, PlayerInventory inv, Inventory machine, PropertyDelegate data) {
		super(ModScreens.BATTERY_BUFFER, syncId, inv, machine, data);
		machineSlot(machine, BatteryBufferBlockEntity.SLOT_BATTERY, BATTERY_X, BATTERY_Y);
		addPlayerSlots(inv);
	}
}
