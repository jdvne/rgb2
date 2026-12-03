package org.devines.cheloniculture.screen;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerState;
import org.jetbrains.annotations.Nullable;

/** The mining turtle's controls: pickaxe slot, cargo, and buttons (sent as screen button clicks). */
public class MinerScreenHandler extends ScreenHandler {
	public static final int TOOL_Y = 84, CARGO_Y = 104, CHEST_ROWS_Y = 122, PLAYER_Y = 188;

	@Nullable private final TurtleEntity turtle;
	/** width, length, depth, running, status, heading, task */
	private final PropertyDelegate numbers;

	/** Client side: contents and numbers arrive by sync. */
	public MinerScreenHandler(int syncId, PlayerInventory player) {
		this(syncId, player, null, new SimpleInventory(MinerState.SLOTS), new ArrayPropertyDelegate(7));
	}

	public MinerScreenHandler(int syncId, PlayerInventory player, TurtleEntity turtle) {
		this(syncId, player, turtle, live(Miner.state(turtle)), numbers(Miner.state(turtle)));
	}

	private MinerScreenHandler(int syncId, PlayerInventory player, @Nullable TurtleEntity turtle, Inventory cargo, PropertyDelegate numbers) {
		super(ModScreens.MINER, syncId);
		this.turtle = turtle;
		this.numbers = numbers;
		// slots are added in inventory order so a slot's index matches its inventory index
		addSlot(new Slot(cargo, 0, 8, TOOL_Y) {
			@Override public boolean canInsert(ItemStack stack) { return stack.isIn(ItemTags.PICKAXES); }
			@Override public int getMaxItemCount() { return 1; }
			@Override public Identifier getBackgroundSprite() { return Identifier.ofVanilla("container/slot/pickaxe"); }
		});
		for (int i = 1; i < MinerState.CHEST_SLOT; i++) addSlot(new Slot(cargo, i, 8 + (i - 1) * 18, CARGO_Y));
		addSlot(new Slot(cargo, MinerState.CHEST_SLOT, 30, TOOL_Y) {
			@Override public boolean canInsert(ItemStack stack) { return stack.isOf(Items.CHEST); }
			@Override public Identifier getBackgroundSprite() { return Identifier.of("cheloniculture", "container/slot/chest"); }
			@Override public int getMaxItemCount() { return 1; }
			@Override public boolean canTakeItems(PlayerEntity p) {
				for (int i = MinerState.BASE_SLOTS; i < MinerState.SLOTS; i++) if (!cargo.getStack(i).isEmpty()) return false; // empty the chest first
				return true;
			}
		});
		for (int i = MinerState.BASE_SLOTS; i < MinerState.SLOTS; i++) {
			int k = i - MinerState.BASE_SLOTS;
			addSlot(new Slot(cargo, i, 8 + k % 9 * 18, CHEST_ROWS_Y + k / 9 * 18) {
				@Override public boolean isEnabled() { return chested(); }
				@Override public boolean canInsert(ItemStack stack) { return chested(); }
			});
		}
		addPlayerSlots(player, 8, PLAYER_Y);
		addProperties(numbers);
	}

	/** A view straight onto the turtle's items, so the screen follows the quarry as it fills up. */
	private static Inventory live(MinerState s) {
		return new SimpleInventory(MinerState.SLOTS) {
			@Override public ItemStack getStack(int i) { return s.items.get(i); }
			@Override public void setStack(int i, ItemStack stack) { s.items.set(i, stack); }
			@Override public ItemStack removeStack(int i, int n) { return s.items.get(i).split(n); }
			@Override public ItemStack removeStack(int i) { return s.items.set(i, ItemStack.EMPTY); }
			@Override public boolean isEmpty() { return s.items.stream().allMatch(ItemStack::isEmpty); }
		};
	}

	private static PropertyDelegate numbers(MinerState s) {
		return new PropertyDelegate() {
			@Override public int get(int i) {
				return switch (i) { case 0 -> s.width; case 1 -> s.length; case 2 -> s.depth; case 3 -> s.phase != MinerState.IDLE ? 1 : 0; case 4 -> s.status; case 5 -> s.heading; default -> s.task; };
			}
			@Override public void set(int i, int value) {}
			@Override public int size() { return 7; }
		};
	}

	public boolean chested() { return slots.get(MinerState.CHEST_SLOT).hasStack(); }

	public int number(int i) { return numbers.get(i); }

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (turtle != null) Miner.press(turtle, id);
		return true;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		// generous range: the turtle drives away while the screen is open
		return turtle == null || turtle.isAlive() && player.squaredDistanceTo(turtle) < 48 * 48;
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), copy = stack.copy();
		if (index < MinerState.SLOTS) {
			if (!insertItem(stack, MinerState.SLOTS, slots.size(), true)) return ItemStack.EMPTY;
		} else if (!insertItem(stack, 0, MinerState.SLOTS, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
		else slot.markDirty();
		return copy;
	}
}
