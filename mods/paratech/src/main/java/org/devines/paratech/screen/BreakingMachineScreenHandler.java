package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.screen.PropertyDelegate;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.BreakingMachineBlockEntity;

/** Nine slots of drops. Numbers: 0 energy, 1 progress, 2 of how many ticks, 3 the {@link BreakingMachineBlockEntity.Status}. */
public class BreakingMachineScreenHandler extends ParaScreenHandler {
	public BreakingMachineScreenHandler(int syncId, PlayerInventory player) { this(syncId, player, new SimpleInventory(BreakingMachineBlockEntity.SLOTS), numbers(4)); }

	public BreakingMachineScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.BREAKING_MACHINE, syncId, player, machine, data, 176, 178);
		for (int i = 0; i < BreakingMachineBlockEntity.SLOTS; i++) outputSlot(i, 100 + i % 3 * 18, 18 + i / 3 * 18);
		playerSlots(player);
	}
}
