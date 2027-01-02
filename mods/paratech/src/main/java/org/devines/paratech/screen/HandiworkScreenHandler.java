package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;
import org.devines.paratech.ModItems;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.HandiworkMachineBlockEntity;

import static org.devines.paratech.machine.HandiworkMachineBlockEntity.OUTPUTS;
import static org.devines.paratech.machine.HandiworkMachineBlockEntity.SLOT_OFF_HAND;
import static org.devines.paratech.machine.WorkBlockEntity.SLOT_INPUT;
import static org.devines.paratech.machine.WorkBlockEntity.SLOT_OUTPUT;

/**
 * One slot in and one out; external, there are an off hand and eight more out. Numbers: 0 energy, 1 progress, 2 of how many ticks, 3 the
 * {@code WorkBlockEntity.Status} or, external, the {@link HandiworkMachineBlockEntity.Click}, 4 the two settings as bits.
 */
public class HandiworkScreenHandler extends ParaScreenHandler {
	public static final int SWITCH_MODE = 0, SWITCH_SIGNAL = 1;

	public HandiworkScreenHandler(int syncId, PlayerInventory player) { this(syncId, player, new SimpleInventory(HandiworkMachineBlockEntity.SIZE), numbers(5)); }

	public HandiworkScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.HANDIWORK_MACHINE, syncId, player, machine, data, 176, 178);
		machineSlot(new Slot(machine, SLOT_INPUT, 46, 36) { @Override public boolean canInsert(ItemStack stack) { return external() || stack.isOf(ModItems.GUIDE_TO_HIDE_TANNING); } });
		for (int i = 0; i < OUTPUTS; i++) {
			int cell = i == 0 ? 4 : i <= 4 ? i - 1 : i; // the first, the only one when internal, is in the middle
			boolean always = i == 0;
			machineSlot(new Slot(machine, SLOT_OUTPUT + i, 100 + cell % 3 * 18, 18 + cell / 3 * 18) {
				@Override public boolean canInsert(ItemStack stack) { return false; }
				@Override public boolean isEnabled() { return always || external() || hasStack(); }
			});
		}
		machineSlot(new Slot(machine, SLOT_OFF_HAND, 26, 36) {
			@Override public boolean canInsert(ItemStack stack) { return external(); }
			@Override public boolean isEnabled() { return external() || hasStack(); }
			@Override public Identifier getBackgroundSprite() { return PlayerScreenHandler.EMPTY_OFF_HAND_SLOT_TEXTURE; }
		});
		playerSlots(player);
	}

	public boolean external() { return (get(4) & 1) != 0; }
	public boolean onSignal() { return (get(4) & 2) != 0; }

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (!(inventory instanceof HandiworkMachineBlockEntity machine)) return false;
		if (id == SWITCH_MODE) machine.setExternal(!machine.external());
		else if (id == SWITCH_SIGNAL && machine.external()) machine.setOnSignal(!machine.onSignal());
		else return false;
		return true;
	}
}
