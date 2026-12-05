package org.devines.devinemod.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.Spu;
import org.devines.devinemod.item.LithiumBatteryItem;
import org.devines.devinemod.power.CopperWire;
import org.devines.devinemod.screen.SimpleGeneratorScreenHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Burns any furnace fuel into SPU (one per {@link Spu#GENERATOR_TICKS_PER_SPU} burn ticks), pushes it down copper dust
 * every second, and charges a lithium battery in its second slot. Stops taking new fuel while full.
 */
public class SimpleGeneratorBlockEntity extends MachineBlockEntity {
	public static final int SLOT_FUEL = 0, SLOT_BATTERY = 1;
	private int burnTime, fuelTime, progress;

	public SimpleGeneratorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.SIMPLE_GENERATOR_BE, pos, state, 2, Spu.GENERATOR_MAX);
	}

	@Override
	protected void serverTick(World world, BlockPos pos, BlockState state) {
		boolean wasBurning = burnTime > 0, wasLive = energy > 0;

		if (burnTime > 0 && energy < getMaxEnergy()) { // full: the burn pauses rather than wasting fuel
			burnTime--;
			if (++progress >= Spu.GENERATOR_TICKS_PER_SPU) {
				progress = 0;
				energy++;
			}
			markDirty();
		}
		ItemStack fuel = items.get(SLOT_FUEL);
		if (burnTime == 0 && energy < getMaxEnergy() && !fuel.isEmpty()) {
			int ticks = world.getFuelRegistry().getFuelTicks(fuel);
			if (ticks > 0) {
				burnTime = fuelTime = ticks;
				Item item = fuel.getItem();
				fuel.decrement(1);
				if (fuel.isEmpty()) items.set(SLOT_FUEL, item.getRecipeRemainder()); // lava bucket -> bucket
				markDirty();
			}
		}

		if (age % Spu.PULSE == 0 && energy > 0) {
			int given = CopperWire.push(world, pos, energy, Spu.WIRE_PER_SECOND, false);
			if (given > 0) { energy -= given; markDirty(); }
		}

		ItemStack battery = items.get(SLOT_BATTERY);
		if (age % Spu.PULSE == 0 && energy > 0 && battery.getItem() instanceof LithiumBatteryItem) {
			int add = Math.min(Math.min(Spu.BATTERY_PER_SECOND, energy), Spu.BATTERY_MAX - LithiumBatteryItem.getEnergy(battery));
			if (add > 0) {
				LithiumBatteryItem.setEnergy(battery, LithiumBatteryItem.getEnergy(battery) + add);
				energy -= add;
				markDirty();
			}
		}

		if (wasBurning != burnTime > 0) world.setBlockState(pos, state.with(SimpleGeneratorBlock.LIT, burnTime > 0), Block.NOTIFY_ALL);
		if (wasLive != energy > 0) CopperWire.sourceChanged(world, pos);
	}

	public boolean isBurning() { return burnTime > 0; }

	@Override
	protected int guiValue(int index) {
		return switch (index) {
			case 1 -> fuelTime > 0 ? burnTime * 1000 / fuelTime : 0; // flame left, per mille
			case 2 -> progress;                                         // burn ticks toward the next SPU
			default -> super.guiValue(index);
		};
	}

	@Override protected int guiValues() { return 3; }

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new SimpleGeneratorScreenHandler(syncId, inv, this, gui);
	}

	// hoppers: fuel and batteries in from the top and sides; empty buckets and full batteries out the bottom
	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return slot == SLOT_FUEL ? world != null && world.getFuelRegistry().isFuel(stack) : stack.getItem() instanceof LithiumBatteryItem;
	}

	@Override
	public int[] getAvailableSlots(Direction side) { return new int[]{SLOT_FUEL, SLOT_BATTERY}; }

	@Override
	public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) { return dir != Direction.DOWN && isValid(slot, stack); }

	@Override
	public boolean canExtract(int slot, ItemStack stack, Direction dir) {
		if (dir != Direction.DOWN) return false;
		return slot == SLOT_BATTERY ? LithiumBatteryItem.getEnergy(stack) >= Spu.BATTERY_MAX : !isValid(SLOT_FUEL, stack);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("BurnTime", burnTime);
		nbt.putInt("FuelTime", fuelTime);
		nbt.putInt("Progress", progress);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		burnTime = nbt.getInt("BurnTime");
		fuelTime = nbt.getInt("FuelTime");
		progress = nbt.getInt("Progress");
	}
}
