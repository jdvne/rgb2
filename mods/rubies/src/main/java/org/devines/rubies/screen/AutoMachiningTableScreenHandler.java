package org.devines.rubies.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.devines.rubies.ModScreens;
import org.devines.rubies.machine.AutoMachiningTableBlockEntity;
import org.devines.rubies.recipe.MachiningInput;
import org.jetbrains.annotations.Nullable;

/**
 * The pattern and what it makes on top, the stock and the products below. Data: 0 energy, 1 progress. Pattern cells are {@link Ghost}
 * slots, which only show an item: a click sets one to what the cursor holds, on the server alone, and the result syncs back.
 */
public class AutoMachiningTableScreenHandler extends MachineScreenHandler {
	public static final int GRID = AutoMachiningTableBlockEntity.GRID, GRID_X = 29, PATTERN_Y = 27, STOCK_Y = 77, OUT_X = 133, LEFTOVER_X = 152, PLAYER_Y = 130;
	@Nullable private final AutoMachiningTableBlockEntity table;

	/** A slot that stands for an item and holds none. */
	public static final class Ghost extends Slot {
		private Ghost(Inventory shown, int index, int x, int y) { super(shown, index, x, y); }

		@Override public boolean canInsert(ItemStack stack) { return false; }
		@Override public boolean canTakeItems(PlayerEntity player) { return false; }
	}

	public AutoMachiningTableScreenHandler(int syncId, PlayerInventory inv) {
		this(syncId, inv, null, new SimpleInventory(AutoMachiningTableBlockEntity.SLOTS), new ArrayPropertyDelegate(2));
	}

	public AutoMachiningTableScreenHandler(int syncId, PlayerInventory inv, AutoMachiningTableBlockEntity table) { this(syncId, inv, table, table, table.gui); }

	private AutoMachiningTableScreenHandler(int syncId, PlayerInventory inv, @Nullable AutoMachiningTableBlockEntity table, Inventory machine, PropertyDelegate data) {
		super(ModScreens.AUTO_MACHINING_TABLE, syncId, inv, machine, data);
		this.table = table;
		Inventory shown = table == null ? new SimpleInventory(GRID + 1) : new SimpleInventory(GRID + 1) {
			@Override public ItemStack getStack(int slot) { return slot < GRID ? table.getPattern(slot) : table.result(); }
		};
		for (int i = 0; i < GRID; i++) addMachineSlot(new Ghost(shown, i, cellX(i), PATTERN_Y + i / MachiningInput.WIDTH * 18));
		addMachineSlot(new Ghost(shown, GRID, OUT_X, PATTERN_Y + 9));
		for (int i = 0; i < GRID; i++) addMachineSlot(new Slot(machine, i, cellX(i), STOCK_Y + i / MachiningInput.WIDTH * 18) {
			/** By the pattern cell, which the client knows too. */
			@Override public boolean canInsert(ItemStack stack) { return !stack.isEmpty() && stack.isOf(shown.getStack(getIndex()).getItem()); }
		});
		outputSlot(machine, AutoMachiningTableBlockEntity.SLOT_OUTPUT, OUT_X, STOCK_Y + 9);
		outputSlot(machine, AutoMachiningTableBlockEntity.SLOT_LEFTOVER, LEFTOVER_X, STOCK_Y + 9);
		addPlayerSlots(inv, PLAYER_Y);
	}

	private static int cellX(int i) { return GRID_X + i % MachiningInput.WIDTH * 18; }

	/** The item a stock slot takes (empty: none, its cell is blank), or null if {@code slot} isn't one. */
	@Nullable
	public ItemStack wanted(Slot slot) { return slot.id > GRID && slot.id <= 2 * GRID ? slots.get(slot.id - GRID - 1).getStack() : null; }

	@Override
	public void onSlotClick(int index, int button, SlotActionType action, PlayerEntity player) {
		if (index >= 0 && index < slots.size() && slots.get(index) instanceof Ghost) {
			if (table != null && index < GRID && (action == SlotActionType.PICKUP || action == SlotActionType.QUICK_MOVE)) table.setPattern(index, getCursorStack());
			return;
		}
		super.onSlotClick(index, button, action, player);
	}

	@Override public boolean canInsertIntoSlot(ItemStack stack, Slot slot) { return !(slot instanceof Ghost) && super.canInsertIntoSlot(stack, slot); }

	@Override public ItemStack quickMove(PlayerEntity player, int index) { return slots.get(index) instanceof Ghost ? ItemStack.EMPTY : super.quickMove(player, index); }

	/** The number of the "button" that puts {@code item} in pattern cell {@code cell} (air clears it); how a recipe viewer sets the pattern. */
	public static int button(int cell, Item item) { return Registries.ITEM.getRawId(item) * GRID + cell; }

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (table == null || id < 0 || id / GRID >= Registries.ITEM.size()) return false;
		ItemStack stack = new ItemStack(Registries.ITEM.get(id / GRID));
		if (!ItemStack.areItemsEqual(stack, table.getPattern(id % GRID))) table.setPattern(id % GRID, stack);
		return true;
	}
}
