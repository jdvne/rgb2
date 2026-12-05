package org.devines.devinemod.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.Spu;
import org.devines.devinemod.item.LithiumBatteryItem;
import org.devines.devinemod.power.CopperEnergySink;
import org.devines.devinemod.power.CopperWire;
import org.devines.devinemod.screen.BatteryBufferScreenHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A big SPU store on the wire. It soaks up energy from generators (and from batteries put in its slot) and pushes it on
 * to machines, never to other buffers. Its front shows the charge in four bars.
 */
public class BatteryBufferBlockEntity extends MachineBlockEntity implements CopperEnergySink {
	public static final int SLOT_BATTERY = 0;

	public BatteryBufferBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.BATTERY_BUFFER_BE, pos, state, 1, Spu.BUFFER_MAX);
	}

	@Override
	protected void serverTick(World world, BlockPos pos, BlockState state) {
		boolean wasLive = energy > 0;
		ItemStack battery = items.get(SLOT_BATTERY);
		if (age % Spu.PULSE == 0 && battery.getItem() instanceof LithiumBatteryItem) {
			int take = Math.min(Math.min(Spu.BATTERY_PER_SECOND, LithiumBatteryItem.getEnergy(battery)), getMaxEnergy() - energy);
			if (take > 0) {
				LithiumBatteryItem.setEnergy(battery, LithiumBatteryItem.getEnergy(battery) - take);
				energy += take;
				markDirty();
			}
		}
		if (age % Spu.PULSE == 0 && energy > 0) {
			int given = CopperWire.push(world, pos, energy, Spu.WIRE_PER_SECOND, true);
			if (given > 0) { energy -= given; markDirty(); }
		}
		int charge = chargeBars();
		if (state.get(BatteryBufferBlock.CHARGE) != charge) world.setBlockState(pos, state.with(BatteryBufferBlock.CHARGE, charge), Block.NOTIFY_ALL);
		if (wasLive != energy > 0) CopperWire.sourceChanged(world, pos);
	}

	/** 0 when empty, else 1-4 bars (any charge shows at least one). */
	public int chargeBars() {
		return energy <= 0 ? 0 : Math.max(1, Math.min(4, (int) Math.ceil(energy * 4.0 / getMaxEnergy())));
	}

	@Override public boolean canReceiveCopperEnergy() { return energy < getMaxEnergy(); }
	@Override public void receiveCopperEnergy(int amount) { setEnergy(energy + amount); }
	@Override public boolean isBuffer() { return true; }
	@Override protected int guiValues() { return 1; }

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new BatteryBufferScreenHandler(syncId, inv, this, gui);
	}

	// hoppers: batteries in from the top and sides, empty ones out the bottom
	@Override public boolean isValid(int slot, ItemStack stack) { return stack.getItem() instanceof LithiumBatteryItem; }
	@Override public int[] getAvailableSlots(Direction side) { return new int[]{SLOT_BATTERY}; }
	@Override public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) { return dir != Direction.DOWN && isValid(slot, stack); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return dir == Direction.DOWN && LithiumBatteryItem.getEnergy(stack) == 0; }
}
