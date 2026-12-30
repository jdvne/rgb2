package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * The items of the filled floors, from when each was crafted on its own. No longer made anywhere, and kept registered so
 * stacks in old chests load: in a player's inventory a stack turns into as many plain floors plus their solid filling.
 */
public class OldFloorItem extends BlockItem {
	public OldFloorItem(Block block, Settings settings) { super(block, settings); }

	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (world.isClient || !(entity instanceof PlayerEntity player)) return;
		FloorFilling filling = FloorFilling.of(getBlock());
		PlayerInventory inventory = player.getInventory();
		for (int i = 0; i < inventory.size(); i++) { // slot counts from 0 again for the off hand
			if (inventory.getStack(i) != stack) continue;
			int n = stack.getCount();
			inventory.setStack(i, stack.copyComponentsToNewStack(ModAutomation.NURSERY_FLOOR, n));
			if (filling != null && !filling.fluid) inventory.offerOrDrop(new ItemStack(filling.item, n));
			return;
		}
	}
}
