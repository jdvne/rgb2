package org.devines.paratech.machine;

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
import org.devines.paratech.ModComponents;
import org.devines.paratech.power.Power;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Shared body of every Paratech machine: items, an RF store with a {@link Role}, saving, and the GUI numbers. */
public abstract class MachineBlockEntity extends BlockEntity implements SidedInventory, NamedScreenHandlerFactory {
	public enum Role { NONE, SOURCE, SINK, BUFFER }

	protected final DefaultedList<ItemStack> items;
	private final int maxEnergy;
	private final Role role;
	protected int energy;
	private final List<Runnable> listeners = new ArrayList<>();

	protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, Role role, int maxEnergy) {
		super(type, pos, state);
		this.items = DefaultedList.ofSize(slots, ItemStack.EMPTY);
		this.role = role;
		this.maxEnergy = maxEnergy;
	}

	// ---- power ---------------------------------------------------------------------------------------------------

	public Role role() { return role; }
	public int getEnergy() { return energy; }
	public int getMaxEnergy() { return maxEnergy; }

	public void setEnergy(int value) {
		int clamped = Math.clamp(value, 0, maxEnergy);
		if (clamped == energy) return;
		boolean wasLive = isLive();
		energy = clamped;
		markDirty();
		if (wasLive != isLive() && world != null && !world.isClient) Power.changed(world, pos);
	}

	/** Whether it takes power at all from this kind of source (it may still be full). */
	public boolean accepts(boolean fromBuffer) { return role == Role.SINK || role == Role.BUFFER && !fromBuffer; }

	/** Whether it has room for some from a source that isn't a buffer; the Rubies synergy asks before it gives a helping. */
	public boolean hungry() { return accepts(false) && energy < maxEnergy; }

	/** Take up to {@code amount} RF; returns how much fit. */
	public int receive(int amount) {
		int taken = Math.min(amount, maxEnergy - energy);
		if (taken > 0) setEnergy(energy + taken);
		return Math.max(0, taken);
	}

	/** Whether wires at this block should glow. */
	public boolean isLive() { return role == Role.BUFFER && energy > 0; }

	// ---- GUI numbers: properties travel as 16 bits, so each value takes two ------------------------------------------

	/** Values the GUI shows: 0 is energy, subclasses add more. */
	protected int guiValue(int index) { return energy; }

	protected int guiValues() { return 1; }

	public final PropertyDelegate gui = new PropertyDelegate() {
		@Override public int get(int i) { return i % 2 == 0 ? guiValue(i / 2) & 0x7FFF : guiValue(i / 2) >> 15; }
		@Override public void set(int i, int value) {}
		@Override public int size() { return guiValues() * 2; }
	};

	@Override public Text getDisplayName() { return getCachedState().getBlock().getName(); }

	/** Open screens redraw their previews when the machine changes. */
	public void addListener(Runnable r) { listeners.add(r); }
	public void removeListener(Runnable r) { listeners.remove(r); }

	@Override
	public void markDirty() {
		super.markDirty();
		for (Runnable r : List.copyOf(listeners)) r.run();
	}

	// ---- inventory -----------------------------------------------------------------------------------------------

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

	/** Whether {@link #store} fills this slot. */
	protected boolean stores(int slot) { return true; }

	/** Put these in the slots as far as they fit, or with {@code dry} only try. Returns what is left over, in proper stacks. */
	protected List<ItemStack> store(List<ItemStack> drops, boolean dry) {
		int[] slots = IntStream.range(0, items.size()).filter(this::stores).toArray();
		List<ItemStack> after = new ArrayList<>(IntStream.of(slots).mapToObj(i -> items.get(i).copy()).toList()), over = new ArrayList<>();
		for (ItemStack drop : drops) {
			ItemStack left = drop.copy();
			for (ItemStack in : after) if (!left.isEmpty() && ItemStack.areItemsAndComponentsEqual(in, left)) {
				int n = Math.clamp(in.getMaxCount() - in.getCount(), 0, left.getCount());
				in.increment(n);
				left.decrement(n);
			}
			for (int i = 0; i < after.size() && !left.isEmpty(); i++) if (after.get(i).isEmpty()) after.set(i, left.split(left.getMaxCount()));
			while (!left.isEmpty()) over.add(left.split(left.getMaxCount()));
		}
		if (!dry) for (int i = 0; i < slots.length; i++) items.set(slots[i], after.get(i));
		return over;
	}

	/** Whether what is in it drops when it is broken. */
	public boolean dropsItems() { return true; }

	@Override public boolean canPlayerUse(PlayerEntity player) { return Inventory.canPlayerUse(this, player); }
	@Override public void clear() { items.clear(); markDirty(); }
	@Override public int[] getAvailableSlots(Direction side) { return IntStream.range(0, items.size()).toArray(); }
	@Override public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) { return isValid(slot, stack); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return false; }

	// ---- the item form keeps its charge (loot tables copy paratech:energy) ---------------------------------------------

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

	@Override public void removeFromCopiedStackNbt(NbtCompound nbt) { nbt.remove("Energy"); }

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
