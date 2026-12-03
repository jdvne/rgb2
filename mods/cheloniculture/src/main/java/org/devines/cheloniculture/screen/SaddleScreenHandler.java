package org.devines.cheloniculture.screen;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.Saddles;
import org.jetbrains.annotations.Nullable;

/** A mount turtle's inventory, laid out like a horse's: the saddle slot top left, the player's inventory below. */
public class SaddleScreenHandler extends ScreenHandler {
	/** Null only on a client that cannot see the turtle. */
	@Nullable public final TurtleEntity turtle;
	private final SimpleInventory saddle = new SimpleInventory(1);

	public SaddleScreenHandler(int syncId, PlayerInventory playerInventory, @Nullable TurtleEntity turtle) {
		super(ModScreens.SADDLE, syncId);
		this.turtle = turtle;
		if (turtle != null && Saddles.isSaddled(turtle)) saddle.setStack(0, new ItemStack(Items.SADDLE));
		addSlot(new Slot(saddle, 0, 8, 18) {
			@Override public boolean canInsert(ItemStack stack) { return stack.isOf(Items.SADDLE) && !hasStack(); }
			@Override public int getMaxItemCount() { return 1; }
			@Override public Identifier getBackgroundSprite() { return Identifier.ofVanilla("container/slot/saddle"); }
			@Override
			public void markDirty() {
				super.markDirty();
				if (turtle != null && !turtle.getWorld().isClient) Saddles.set(turtle, hasStack());
			}
		});
		addPlayerSlots(playerInventory, 8, 84);
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		return turtle != null && Saddles.canSaddle(turtle) && player.canInteractWithEntity(turtle, 4.0);
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), copy = stack.copy();
		if (index == 0) {
			if (!insertItem(stack, 1, slots.size(), true)) return ItemStack.EMPTY;
		} else if (!insertItem(stack, 0, 1, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
		else slot.markDirty();
		return copy;
	}
}
