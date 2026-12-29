package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;

/** Four slots of cogs, which take no more than the experiment still needs. Numbers: 0 energy, 1 to 3 cogs processed of each kind, 4 {@link Processed#ticks}, 5 the stage. */
public class ProcessingExperimentScreenHandler extends ParaScreenHandler {
	/** Left edge of each slot, and the middle of each kind's slots. */
	private static final int[] SLOT_X = {42, 60, 97, 134};
	public static final int[] KIND_X = {59, 105, 142};
	public static final int SLOT_Y = 20;

	public ProcessingExperimentScreenHandler(int syncId, PlayerInventory player) { this(syncId, player, new SimpleInventory(ProcessingExperimentBlockEntity.SLOTS), numbers(6)); }

	public ProcessingExperimentScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.PROCESSING_EXPERIMENT, syncId, player, machine, data, 176, 178);
		for (int s = 0; s < ProcessingExperimentBlockEntity.SLOTS; s++) {
			int kind = ProcessingExperimentBlockEntity.kind(s);
			machineSlot(new Slot(machine, s, SLOT_X[s], SLOT_Y) {
				@Override public boolean canInsert(ItemStack stack) { return stack.isOf(ProcessingExperimentBlockEntity.cog(kind)) && room(kind) > 0; }
				@Override public int getMaxItemCount(ItemStack stack) { return Math.min(super.getMaxItemCount(stack), getStack().getCount() + room(kind)); }
			});
		}
		playerSlots(player);
	}

	/** How many more of this kind it takes; worked out from the slots and numbers, so the client knows too. */
	public int room(int kind) {
		int held = 0;
		for (int s = 0; s < ProcessingExperimentBlockEntity.SLOTS; s++) if (ProcessingExperimentBlockEntity.kind(s) == kind) held += inventory.getStack(s).getCount();
		return Math.max(0, ProcessingExperimentBlockEntity.quota(kind) - get(1 + kind) - held);
	}

	public Processed processed() { return new Processed(get(1), get(2), get(3), get(4)); }
	public boolean holdsCogs() { return !inventory.isEmpty(); }
}
