package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.screen.PropertyDelegate;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.DamageMachineBlockEntity;

/** Nine slots of drops, and a button for the experience. Numbers: 0 energy, 1 ticks since the last blow, 2 of how many, 3 the {@link DamageMachineBlockEntity.Status}, 4 experience. */
public class DamageMachineScreenHandler extends ParaScreenHandler {
	public static final int TAKE_EXPERIENCE = 0;

	public DamageMachineScreenHandler(int syncId, PlayerInventory player) { this(syncId, player, new SimpleInventory(DamageMachineBlockEntity.SLOTS), numbers(5)); }

	public DamageMachineScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.DAMAGE_MACHINE, syncId, player, machine, data, 176, 178);
		for (int i = 0; i < DamageMachineBlockEntity.SLOTS; i++) outputSlot(i, 100 + i % 3 * 18, 18 + i / 3 * 18);
		playerSlots(player);
	}

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (id != TAKE_EXPERIENCE || !(inventory instanceof DamageMachineBlockEntity machine)) return false;
		machine.takeExperience(player);
		return true;
	}
}
