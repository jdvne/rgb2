package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

import java.util.function.BooleanSupplier;
import java.util.function.IntFunction;

/**
 * Base for Paratech's screens: machine slots first, then the player's inventory at {@link #playerX}, {@link #playerY}. Besides
 * real slots there are {@link Ghost} ones, which only show an item: their clicks run on the server alone and the result
 * syncs back.
 */
public abstract class ParaScreenHandler extends ScreenHandler {
	/** What a click on a ghost slot does; the cursor stack is {@link #getCursorStack}. */
	public interface GhostClick { void click(PlayerEntity player, int button, boolean shift); }

	public static final class Ghost extends Slot {
		private final GhostClick click;
		private final BooleanSupplier shown;

		Ghost(Inventory inv, int index, int x, int y, GhostClick click, BooleanSupplier shown) { super(inv, index, x, y); this.click = click; this.shown = shown; }

		@Override public boolean isEnabled() { return shown.getAsBoolean(); }

		@Override public boolean canInsert(ItemStack stack) { return false; }
		@Override public boolean canTakeItems(PlayerEntity player) { return false; }
	}

	protected final Inventory inventory;
	protected final PropertyDelegate data;
	protected int machineSlots;
	public final int width, height, playerX, playerY;

	protected ParaScreenHandler(ScreenHandlerType<?> type, int syncId, PlayerInventory player, Inventory inventory, PropertyDelegate data, int width, int height) {
		super(type, syncId);
		this.inventory = inventory;
		this.data = data;
		this.width = width;
		this.height = height;
		playerX = (width - 162) / 2 + 1;
		playerY = height - 82;
		addProperties(data);
		inventory.onOpen(player.player);
	}

	/** Client-side stand-in for {@code n} machine numbers (each travels as two properties). */
	protected static PropertyDelegate numbers(int n) { return new ArrayPropertyDelegate(n * 2); }

	/** Machine number {@code i}, put back together. */
	public int get(int i) { return data.get(i * 2) & 0x7FFF | data.get(i * 2 + 1) << 15; }

	// ---- slots ---------------------------------------------------------------------------------------------------

	protected Slot machineSlot(Slot slot) { machineSlots++; return addSlot(slot); }

	/** A slot that takes what the machine accepts there. */
	protected Slot machineSlot(int index, int x, int y) {
		return machineSlot(new Slot(inventory, index, x, y) {
			@Override public boolean canInsert(ItemStack stack) { return inventory.isValid(getIndex(), stack); }
		});
	}

	protected Slot outputSlot(int index, int x, int y) {
		return machineSlot(new Slot(inventory, index, x, y) { @Override public boolean canInsert(ItemStack stack) { return false; } });
	}

	protected void ghost(Inventory shown, int index, int x, int y, GhostClick click) { ghost(shown, index, x, y, click, () -> true); }

	/** One that is only there while {@code when} says so. */
	protected void ghost(Inventory shown, int index, int x, int y, GhostClick click, BooleanSupplier when) { machineSlot(new Ghost(shown, index, x, y, click, when)); }

	protected void playerSlots(PlayerInventory player) {
		for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(player, col + row * 9 + 9, playerX + col * 18, playerY + row * 18));
		for (int col = 0; col < 9; col++) addSlot(new Slot(player, col, playerX + col * 18, playerY + 58));
	}

	public int machineSlots() { return machineSlots; }

	/** Read-only inventory whose stacks are worked out on demand (the server's side of ghost slots). */
	protected static Inventory view(int size, IntFunction<ItemStack> stacks) {
		return new SimpleInventory(size) { @Override public ItemStack getStack(int slot) { return stacks.apply(slot); } };
	}

	@Override
	public void onSlotClick(int index, int button, SlotActionType action, PlayerEntity player) {
		if (index >= 0 && index < slots.size() && slots.get(index) instanceof Ghost g) {
			if (!player.getWorld().isClient && g.isEnabled() && (action == SlotActionType.PICKUP || action == SlotActionType.QUICK_MOVE)) g.click.click(player, button, action == SlotActionType.QUICK_MOVE);
			return;
		}
		super.onSlotClick(index, button, action, player);
	}

	@Override public boolean canInsertIntoSlot(ItemStack stack, Slot slot) { return !(slot instanceof Ghost) && super.canInsertIntoSlot(stack, slot); }

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack() || slot instanceof Ghost) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), original = stack.copy();
		if (index < machineSlots) {
			if (!insertItem(stack, machineSlots, slots.size(), true)) return ItemStack.EMPTY;
			slot.onQuickTransfer(stack, original);
		} else {
			boolean moved = false;
			for (int i = 0; i < machineSlots && !stack.isEmpty(); i++) if (slots.get(i).canInsert(stack) && insertItem(stack, i, i + 1, false)) moved = true;
			if (!moved) return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY); else slot.markDirty();
		if (stack.getCount() == original.getCount()) return ItemStack.EMPTY;
		slot.onTakeItem(player, stack);
		return original;
	}

	@Override public boolean canUse(PlayerEntity player) { return inventory.canPlayerUse(player); }

	@Override
	public void onClosed(PlayerEntity player) {
		super.onClosed(player);
		inventory.onClose(player);
	}
}
