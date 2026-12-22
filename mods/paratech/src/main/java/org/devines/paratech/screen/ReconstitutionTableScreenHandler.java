package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModScreens;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.jetbrains.annotations.Nullable;

/** The data slot, the 3x3 grid with its four corners, and a result that is made when taken. */
public class ReconstitutionTableScreenHandler extends ParaScreenHandler {
	public static final int GRID_X = 58, GRID_Y = 37, DATA_X = 12, OUT_X = 148;
	private final SimpleInventory result = new SimpleInventory(1);
	@Nullable private final ReconstitutionTableBlockEntity table;
	private final Runnable refresh = this::refresh;

	public ReconstitutionTableScreenHandler(int syncId, PlayerInventory player) {
		this(syncId, player, new SimpleInventory(ReconstitutionTableBlockEntity.SLOTS) {
			@Override public boolean isValid(int slot, ItemStack stack) { return slot != ReconstitutionTableBlockEntity.SLOT_DATA || stack.getItem() instanceof DataToolItem; }
		}, numbers(1));
	}

	public ReconstitutionTableScreenHandler(int syncId, PlayerInventory player, Inventory machine, PropertyDelegate data) {
		super(ModScreens.RECONSTITUTION_TABLE, syncId, player, machine, data, 176, 202);
		table = machine instanceof ReconstitutionTableBlockEntity be ? be : null;
		machineSlot(new Slot(machine, ReconstitutionTableBlockEntity.SLOT_DATA, DATA_X, GRID_Y + 18) {
			@Override public boolean canInsert(ItemStack stack) { return stack.getItem() instanceof DataToolItem; }
		});
		for (int i = 0; i < ReconstitutionTableBlockEntity.CELLS; i++) machineSlot(i, GRID_X + cellX(i) * 18, GRID_Y + cellY(i) * 18);
		machineSlot(new Slot(result, 0, OUT_X, GRID_Y + 18) {
			@Override public boolean canInsert(ItemStack stack) { return false; }
			@Override public void onTakeItem(PlayerEntity player, ItemStack stack) {
				if (table != null) {
					for (ItemStack s : table.consume()) player.getInventory().offerOrDrop(s);
					PackCore.signal("paratech:reconstituted");
				}
				stack.onCraftByPlayer(player.getWorld(), player, stack.getCount());
				super.onTakeItem(player, stack);
				refresh();
			}
		});
		playerSlots(player);
		if (table != null) { table.addListener(refresh); refresh(); }
	}

	/** Column of a cell relative to the 3x3 grid (0-2, corners at -1 and 3). */
	static int cellX(int cell) { return cell < 9 ? cell % 3 : (cell - 9) % 2 == 0 ? -1 : 3; }
	static int cellY(int cell) { return cell < 9 ? cell / 3 : cell < 11 ? -1 : 3; }

	private void refresh() { if (table != null) result.setStack(0, table.preview()); }

	@Override
	public void onClosed(PlayerEntity player) {
		super.onClosed(player);
		if (table != null) table.removeListener(refresh);
	}
}
