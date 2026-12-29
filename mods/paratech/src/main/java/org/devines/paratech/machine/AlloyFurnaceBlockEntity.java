package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.AlloyScreenHandler;

/** Alloying heated only by lava buckets. The heat keeps while there is nothing to do. */
public class AlloyFurnaceBlockEntity extends AlloyingBlockEntity {
	public static final int SLOT_FUEL = 3, SLOT_OUTPUT = 4, SLOTS = 5;
	private int heat;

	public AlloyFurnaceBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.ALLOY_FURNACE_BE, pos, state, SLOTS, SLOT_OUTPUT, Role.NONE, 0); }

	@Override
	protected boolean heat() {
		if (heat <= 0 && items.get(SLOT_FUEL).isOf(Items.LAVA_BUCKET)) {
			heat = Rf.LAVA_TICKS;
			items.set(SLOT_FUEL, new ItemStack(Items.BUCKET));
		}
		if (heat <= 0) { stop(); return false; }
		heat--;
		return true;
	}

	@Override protected int guiValues() { return 4; }
	@Override protected int guiValue(int i) { return switch (i) { case 1 -> progress; case 2 -> total; case 3 -> heat; default -> 0; }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new AlloyScreenHandler(syncId, inv, false, this, gui); }

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		if (slot == SLOT_FUEL) return stack.isOf(Items.LAVA_BUCKET) && items.get(SLOT_FUEL).isEmpty();
		return !stack.isOf(Items.LAVA_BUCKET) && super.isValid(slot, stack);
	}

	/** The alloy, and the empty bucket, from any side. */
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return super.canExtract(slot, stack, dir) || slot == SLOT_FUEL && !stack.isOf(Items.LAVA_BUCKET); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Heat", heat);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		heat = nbt.getInt("Heat");
	}
}
