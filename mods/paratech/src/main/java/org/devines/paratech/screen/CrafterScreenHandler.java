package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import org.devines.paratech.ModScreens;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.jetbrains.annotations.Nullable;

/** The ghost pattern on the left, the stock in the middle, what it makes and the outputs on the right. Numbers: 0 energy, 1 progress. */
public class CrafterScreenHandler extends ParaScreenHandler {
	public final boolean reconstitutes;
	public final int cells;
	/** Pixel positions the screen draws around. */
	public final int gridX, stockX, outX, topY;
	/** The reconstitution machine's data slot stands on its own, left of the recipe as in the table. */
	public static final int DATA_X = 30;

	public CrafterScreenHandler(int syncId, PlayerInventory player, boolean reconstitutes) {
		this(syncId, player, reconstitutes, null, new SimpleInventory(cells(reconstitutes) + 3), numbers(2));
	}

	public CrafterScreenHandler(int syncId, PlayerInventory player, CrafterBlockEntity machine) { this(syncId, player, machine.reconstitutes, machine, machine, machine.gui); }

	private static int cells(boolean reconstitutes) { return reconstitutes ? ReconstitutionTableBlockEntity.CELLS : 9; }

	private CrafterScreenHandler(int syncId, PlayerInventory player, boolean recon, @Nullable CrafterBlockEntity be, Inventory machine, PropertyDelegate data) {
		super(recon ? ModScreens.RECONSTITUTION_MACHINE : ModScreens.CRAFTING_MACHINE, syncId, player, machine, data, recon ? 242 : 182, recon ? 216 : 200);
		reconstitutes = recon;
		cells = cells(recon);
		topY = 28;
		stockX = recon ? 152 : 90;
		outX = stockX + 64;
		gridX = recon ? 56 : 28;
		int left = recon ? gridX + 18 : gridX, gridY = recon ? topY + 18 : topY;
		Inventory shown = be == null ? new SimpleInventory(cells + 1) : view(cells + 1, i -> i < cells ? be.getPattern(i) : be.result());
		for (int i = 0; i < cells; i++) {
			int cell = i;
			ghost(shown, i, left + ReconstitutionTableScreenHandler.cellX(i) * 18, gridY + ReconstitutionTableScreenHandler.cellY(i) * 18, (p, button, shift) -> {
				if (be != null) be.setPattern(cell, getCursorStack());
			});
		}
		ghost(shown, cells, outX, topY, (p, button, shift) -> {});
		for (int i = 0; i < cells; i++) machineSlot(new Slot(machine, i, stockX + i % 3 * 18, topY + i / 3 * 18) {
			/** The client can't see the pattern's rules except through the ghost beside it. */
			@Override public boolean canInsert(ItemStack stack) { return stack.isOf(shown.getStack(getIndex()).getItem()) && !stack.isEmpty(); }
		});
		outputSlot(cells, outX, topY + 35);
		outputSlot(cells + 1, outX, topY + 57);
		if (recon) machineSlot(new Slot(machine, cells + 2, DATA_X, topY + 36) {
			@Override public boolean canInsert(ItemStack stack) { return stack.getItem() instanceof DataToolItem; }
		});
		playerSlots(player);
	}

	/** Stock slots come after the ghosts and their result. */
	public boolean isStock(Slot slot) { return slot.id > cells && slot.id <= 2 * cells; }

	/** The item a stock slot takes: the one its cell of the recipe shows. */
	public ItemStack wanted(Slot stock) { return slots.get(stock.id - cells - 1).getStack(); }
}
