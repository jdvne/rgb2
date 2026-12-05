package org.devines.devinemod.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import org.devines.devinemod.ModScreens;
import org.devines.devinemod.machine.BurrMillBlockEntity;

/** Data: 0 energy, 1 grind progress, 2 grind time. */
public class BurrMillScreenHandler extends MachineScreenHandler {
	public static final int IN_X = 56, OUT_X = 116, SLOT_Y = 35;

	public BurrMillScreenHandler(int syncId, PlayerInventory inv) {
		this(syncId, inv, new SimpleInventory(2) {
			@Override public boolean isValid(int slot, net.minecraft.item.ItemStack stack) { return slot == BurrMillBlockEntity.SLOT_INPUT; }
		}, new ArrayPropertyDelegate(3));
	}

	public BurrMillScreenHandler(int syncId, PlayerInventory inv, Inventory machine, PropertyDelegate data) {
		super(ModScreens.BURR_MILL, syncId, inv, machine, data);
		machineSlot(machine, BurrMillBlockEntity.SLOT_INPUT, IN_X, SLOT_Y);
		outputSlot(machine, BurrMillBlockEntity.SLOT_OUTPUT, OUT_X, SLOT_Y);
		addPlayerSlots(inv);
	}
}
