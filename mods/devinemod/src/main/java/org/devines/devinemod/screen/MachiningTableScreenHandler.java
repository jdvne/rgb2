package org.devines.devinemod.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import org.devines.devinemod.ModScreens;
import org.devines.devinemod.machine.MachiningTableBlockEntity;
import org.devines.devinemod.recipe.MachiningInput;
import org.jetbrains.annotations.Nullable;

/** The 4x2 grid (kept in the table) and a result slot that shows the craft and makes it when taken. Data: 0 energy. */
public class MachiningTableScreenHandler extends MachineScreenHandler {
	public static final int GRID_X = 29, GRID_Y = 17, OUT_X = 133, OUT_Y = 26;
	private final SimpleInventory result = new SimpleInventory(1);
	@Nullable private final MachiningTableBlockEntity table;
	private final Runnable refresh = this::refresh;

	public MachiningTableScreenHandler(int syncId, PlayerInventory inv) {
		this(syncId, inv, new SimpleInventory(MachiningTableBlockEntity.GRID), new ArrayPropertyDelegate(1));
	}

	public MachiningTableScreenHandler(int syncId, PlayerInventory inv, Inventory machine, PropertyDelegate data) {
		super(ModScreens.MACHINING_TABLE, syncId, inv, machine, data);
		this.table = machine instanceof MachiningTableBlockEntity be ? be : null;
		for (int row = 0; row < MachiningInput.HEIGHT; row++)
			for (int col = 0; col < MachiningInput.WIDTH; col++)
				machineSlot(machine, row * MachiningInput.WIDTH + col, GRID_X + col * 18, GRID_Y + row * 18);
		addMachineSlot(new Slot(result, 0, OUT_X, OUT_Y) {
			@Override public boolean canInsert(ItemStack stack) { return false; }
			@Override public void onTakeItem(PlayerEntity player, ItemStack stack) {
				if (table != null) table.craft();
				stack.onCraftByPlayer(player.getWorld(), player, stack.getCount());
				super.onTakeItem(player, stack);
				refresh();
			}
		});
		addPlayerSlots(inv);
		if (table != null) { table.addListener(refresh); refresh(); }
	}

	private void refresh() {
		if (table != null) result.setStack(0, table.preview());
	}

	@Override
	public void onClosed(PlayerEntity player) {
		super.onClosed(player);
		if (table != null) table.removeListener(refresh);
	}
}
