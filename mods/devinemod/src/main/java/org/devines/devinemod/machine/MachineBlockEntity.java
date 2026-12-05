package org.devines.devinemod.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.component.ComponentMap;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.devinemod.ModComponents;
import org.devines.devinemod.power.CopperPowerSource;
import org.devines.devinemod.power.CopperWire;
import org.jetbrains.annotations.Nullable;

/**
 * Shared body of every SPU machine: an item inventory, an energy store, its own tick counter (so fast-forwarding a
 * machine also fast-forwards its wire pushes), saving, and the GUI data channel. Subclasses add {@link #serverTick}.
 */
public abstract class MachineBlockEntity extends BlockEntity implements SidedInventory, NamedScreenHandlerFactory {
	protected final DefaultedList<ItemStack> items;
	private final int maxEnergy;
	protected int energy;
	/** Ticks this machine has run, for periodic work. */
	protected long age;

	protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int maxEnergy) {
		super(type, pos, state);
		this.items = DefaultedList.ofSize(slots, ItemStack.EMPTY);
		this.maxEnergy = maxEnergy;
	}

	public static <T extends MachineBlockEntity> void tick(World world, BlockPos pos, BlockState state, T be) {
		if (world.isClient) return;
		be.age++;
		be.serverTick(world, pos, state);
	}

	protected abstract void serverTick(World world, BlockPos pos, BlockState state);

	/** Run this machine {@code ticks} times right now (debug fast-forward). */
	public void fastForward(int ticks) {
		if (world == null) return;
		for (int i = 0; i < ticks; i++) tick(world, pos, world.getBlockState(pos), this);
	}

	public int getEnergy() { return energy; }

	public int getMaxEnergy() { return maxEnergy; }

	public void setEnergy(int value) {
		int clamped = Math.clamp(value, 0, maxEnergy);
		if (clamped == energy) return;
		boolean wasLive = energy > 0;
		energy = clamped;
		markDirty();
		if (wasLive != energy > 0 && world != null && !world.isClient && getCachedState().getBlock() instanceof CopperPowerSource)
			CopperWire.sourceChanged(world, pos);
	}

	/** Values the GUI shows: index 0 is energy, subclasses add more. */
	protected int guiValue(int index) { return index == 0 ? energy : 0; }

	protected abstract int guiValues();

	public final PropertyDelegate gui = new PropertyDelegate() {
		@Override public int get(int index) { return guiValue(index); }
		@Override public void set(int index, int value) {}
		@Override public int size() { return guiValues(); }
	};

	@Override
	public Text getDisplayName() { return getCachedState().getBlock().getName(); }

	// ---- inventory ------------------------------------------------------------------------------------------------

	@Override public int size() { return items.size(); }
	@Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
	@Override public ItemStack getStack(int slot) { return items.get(slot); }

	@Override
	public ItemStack removeStack(int slot, int amount) {
		ItemStack out = Inventories.splitStack(items, slot, amount);
		if (!out.isEmpty()) markDirty();
		return out;
	}

	@Override
	public ItemStack removeStack(int slot) {
		ItemStack out = Inventories.removeStack(items, slot);
		if (!out.isEmpty()) markDirty();
		return out;
	}

	@Override
	public void setStack(int slot, ItemStack stack) {
		items.set(slot, stack);
		stack.capCount(getMaxCount(stack));
		markDirty();
	}

	@Override public boolean canPlayerUse(PlayerEntity player) { return Inventory.canPlayerUse(this, player); }
	@Override public void clear() { items.clear(); markDirty(); }

	// hoppers: none by default; machines open the slots that make sense
	@Override public int[] getAvailableSlots(Direction side) { return new int[0]; }
	@Override public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) { return isValid(slot, stack); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return true; }

	// ---- the item form keeps its charge (loot table copies devinemod:energy) ----------------------------------------

	@Override
	protected void readComponents(ComponentsAccess components) {
		super.readComponents(components);
		energy = Math.clamp(components.getOrDefault(ModComponents.ENERGY, 0), 0, maxEnergy);
	}

	@Override
	protected void addComponents(ComponentMap.Builder builder) {
		super.addComponents(builder);
		if (energy > 0) builder.add(ModComponents.ENERGY, energy);
	}

	@Override
	public void removeFromCopiedStackNbt(NbtCompound nbt) {
		nbt.remove("Energy");
	}

	// ---- saving ---------------------------------------------------------------------------------------------------

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Energy", energy);
		Inventories.writeNbt(nbt, items, registries);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		energy = Math.clamp(nbt.getInt("Energy"), 0, maxEnergy);
		items.clear();
		Inventories.readNbt(nbt, items, registries);
	}
}
