package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.power.BatteryItem;
import org.devines.paratech.power.Power;
import org.devines.paratech.screen.EnergyScreenHandler;

/** Block power storage: soaks up what generators make, feeds machines, and charges and drains batteries. */
public class BatteryBankBlockEntity extends MachineBlockEntity implements Ticking {
	public static final int SLOT_CHARGE = 0, SLOT_DRAIN = 1;
	private int age;

	public BatteryBankBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.ELECTRONUM_BATTERY_BANK_BE, pos, state, 2, Role.BUFFER, state.getBlock() instanceof BatteryBankBlock bank ? bank.maxEnergy : Rf.BANK_MAX); }

	@Override
	public void serverTick(ServerWorld world) {
		if (++age % Rf.PULSE != 0) return;
		ItemStack drain = items.get(SLOT_DRAIN), charge = items.get(SLOT_CHARGE);
		if (drain.getItem() instanceof BatteryItem) {
			int n = receive(Math.min(Rf.BATTERY_PER_SECOND, BatteryItem.getEnergy(drain)));
			if (n > 0) BatteryItem.setEnergy(drain, BatteryItem.getEnergy(drain) - n);
		}
		if (charge.getItem() instanceof BatteryItem) {
			int n = Math.min(Math.min(Rf.BATTERY_PER_SECOND, energy), Rf.BATTERY_MAX - BatteryItem.getEnergy(charge));
			if (n > 0) { BatteryItem.setEnergy(charge, BatteryItem.getEnergy(charge) + n); setEnergy(energy - n); }
		}
		if (energy > 0) setEnergy(energy - Power.push(world, pos, energy, true));
	}

	@Override protected int guiValues() { return 2; }
	@Override protected int guiValue(int i) { return i == 0 ? energy : getMaxEnergy(); }
	@Override public boolean isValid(int slot, ItemStack stack) { return stack.getItem() instanceof BatteryItem; }
	/** Batteries go in either slot by what is left in them, and come out once done. */
	@Override public boolean canInsert(int slot, ItemStack stack, Direction dir) { return isValid(slot, stack) && (BatteryItem.getEnergy(stack) > 0) == (slot == SLOT_DRAIN); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return BatteryItem.getEnergy(stack) == (slot == SLOT_CHARGE ? Rf.BATTERY_MAX : 0); }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new EnergyScreenHandler(syncId, inv, this); }
}
