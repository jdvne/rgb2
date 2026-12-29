package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.GuideItem;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.WorkScreenHandler;
import org.jetbrains.annotations.Nullable;

/** Does by machine what a player does by holding a button down. For now that is one thing: reading Guide to Hide Tanning Vol. 3. */
public class HandiworkMachineBlockEntity extends WorkBlockEntity {
	public HandiworkMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.HANDIWORK_MACHINE_BE, pos, state, Rf.HANDIWORK_PER_TICK, Rf.HANDIWORK_MAX); }

	/** A new manual task goes here and in {@link #isValid}. */
	@Nullable
	@Override
	protected Job job(ServerWorld world, ItemStack input) { return input.isOf(ModItems.GUIDE_TO_HIDE_TANNING) ? new Job(GuideItem.nugget(), Rf.GUIDE_TICKS) : null; }

	/** The book is only read. */
	@Override protected void finished(ItemStack input) {}

	@Override public boolean isValid(int slot, ItemStack stack) { return slot == SLOT_INPUT && stack.isOf(ModItems.GUIDE_TO_HIDE_TANNING); }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new WorkScreenHandler(syncId, inv, false, this, gui); }
}
