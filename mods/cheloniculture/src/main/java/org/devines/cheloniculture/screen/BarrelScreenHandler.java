package org.devines.cheloniculture.screen;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.behavior.Barrel;
import org.devines.cheloniculture.behavior.Storage;
import org.jetbrains.annotations.Nullable;

/**
 * A barrel turtle: one item and how many of it there are. Slot 0 only shows the item, and its clicks run on the server alone.
 * With a stack held, left-click puts it in and right-click one of it; with nothing held, left-click takes a stack and
 * right-click half of one. Shift-click moves stacks between it and the player.
 */
public class BarrelScreenHandler extends ScreenHandler {
	public static final int SLOT_X = 80, SLOT_Y = 20, PLAYER_Y = 66;

	/** Null on the client. */
	@Nullable private final TurtleEntity turtle;
	/** Watches over who has it open; null on the client. */
	@Nullable private final Inventory chest;
	private final PropertyDelegate data;

	/** Client: the item and the numbers come from the server. */
	public BarrelScreenHandler(int syncId, PlayerInventory player) { this(syncId, player, null, null, new SimpleInventory(1), new ArrayPropertyDelegate(2)); }

	/** Server. */
	public BarrelScreenHandler(int syncId, PlayerInventory player, TurtleEntity turtle) {
		this(syncId, player, turtle, Storage.view(turtle), new SimpleInventory(1) {
			@Override public ItemStack getStack(int slot) { return Barrel.item(turtle); }
		}, new PropertyDelegate() {
			@Override public int get(int i) { return i == 0 ? Barrel.count(turtle) : Barrel.capacity(turtle); }
			@Override public void set(int i, int value) {}
			@Override public int size() { return 2; }
		});
	}

	private BarrelScreenHandler(int syncId, PlayerInventory player, @Nullable TurtleEntity turtle, @Nullable Inventory chest, Inventory shown, PropertyDelegate data) {
		super(ModScreens.BARREL, syncId);
		this.turtle = turtle;
		this.chest = chest;
		this.data = data;
		addSlot(new Slot(shown, 0, SLOT_X, SLOT_Y) {
			@Override public boolean canInsert(ItemStack stack) { return false; }
			@Override public boolean canTakeItems(PlayerEntity p) { return false; }
		});
		addPlayerSlots(player, 8, PLAYER_Y);
		addProperties(data);
		if (chest != null) chest.onOpen(player.player);
	}

	public int count() { return data.get(0); }

	public int capacity() { return data.get(1); }

	/** Whether its turtle is still there. After that nothing may move, or items could be copied. */
	private boolean live(PlayerEntity player) { return turtle != null && canUse(player); }

	@Override
	public void onSlotClick(int index, int button, SlotActionType action, PlayerEntity player) {
		if (index != 0) {
			super.onSlotClick(index, button, action, player);
			return;
		}
		if (!live(player)) return;
		if (action == SlotActionType.QUICK_MOVE) {
			ItemStack out = Barrel.take(turtle, Integer.MAX_VALUE);
			insertItem(out, 1, slots.size(), true);
			Barrel.insert(turtle, out, out.getCount()); // what the player had no room for
		} else if (action == SlotActionType.PICKUP) {
			ItemStack held = getCursorStack();
			if (!held.isEmpty()) {
				held.decrement(Barrel.insert(turtle, held, button == 1 ? 1 : held.getCount()));
			} else {
				int stack = Math.min(count(), Barrel.item(turtle).getMaxCount());
				setCursorStack(Barrel.take(turtle, button == 1 ? (stack + 1) / 2 : stack));
			}
		}
	}

	@Override public boolean canInsertIntoSlot(ItemStack stack, Slot slot) { return slot.id != 0 && super.canInsertIntoSlot(stack, slot); }

	/** Shift-click on one of the player's own slots. */
	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (index > 0 && slot.hasStack() && live(player)) {
			slot.getStack().decrement(Barrel.insert(turtle, slot.getStack(), slot.getStack().getCount()));
			slot.markDirty();
		}
		return ItemStack.EMPTY;
	}

	@Override public boolean canUse(PlayerEntity player) { return chest == null || chest.canPlayerUse(player); }

	@Override
	public void onClosed(PlayerEntity player) {
		super.onClosed(player);
		if (chest != null) chest.onClose(player);
	}
}
