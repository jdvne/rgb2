package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.world.ServerWorld;
import org.devines.paratech.ModItems;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.FurnaceMachineBlockEntity;
import org.devines.paratech.machine.WorkBlockEntity;

/** The Handiwork Machine and, {@link #furnace}, the Furnace Machine. Numbers: 0 energy, 1 progress, 2 of how many ticks, 3 the {@link WorkBlockEntity.Status}. */
public class WorkScreenHandler extends ParaScreenHandler {
	public final boolean furnace;

	public WorkScreenHandler(int syncId, PlayerInventory player, boolean furnace) {
		this(syncId, player, furnace, new SimpleInventory(WorkBlockEntity.SLOTS) {
			@Override public boolean isValid(int slot, ItemStack stack) { return furnace ? FurnaceMachineBlockEntity.smelts(player.player.getWorld(), stack) : stack.isOf(ModItems.GUIDE_TO_HIDE_TANNING); }
		}, numbers(4));
	}

	public WorkScreenHandler(int syncId, PlayerInventory player, boolean furnace, Inventory machine, PropertyDelegate data) {
		super(furnace ? ModScreens.FURNACE_MACHINE : ModScreens.HANDIWORK_MACHINE, syncId, player, machine, data, 176, 166);
		this.furnace = furnace;
		machineSlot(WorkBlockEntity.SLOT_INPUT, 48, 30);
		machineSlot(new Slot(machine, WorkBlockEntity.SLOT_OUTPUT, 116, 30) {
			@Override public boolean canInsert(ItemStack stack) { return false; }

			@Override
			public void onTakeItem(PlayerEntity taker, ItemStack stack) {
				if (inventory instanceof FurnaceMachineBlockEntity be && taker.getWorld() instanceof ServerWorld world) be.dropExperience(world, taker.getPos());
				super.onTakeItem(taker, stack);
			}
		});
		playerSlots(player);
	}
}
