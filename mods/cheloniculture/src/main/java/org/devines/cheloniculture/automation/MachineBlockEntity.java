package org.devines.cheloniculture.automation;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.cheloniculture.item.TurtleCarrierItem;
import org.devines.cheloniculture.world.NestEggs;
import org.jetbrains.annotations.Nullable;

import java.util.stream.IntStream;

/** A machine that takes turtles from tubes or carriers and has a hopper-accessible inventory. */
public abstract class MachineBlockEntity extends SyncedBlockEntity implements TubePort, SidedInventory {
	protected final DefaultedList<ItemStack> items;

	protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots) {
		super(type, pos, state);
		items = DefaultedList.ofSize(slots, ItemStack.EMPTY);
	}

	public abstract void serverTick(ServerWorld world);

	/** Short status for the action bar. */
	public abstract Text status();

	/** Take one turtle out for an empty carrier, or null. */
	@Nullable public abstract StoredTurtle takeTurtle();

	/** Drop everything that is not in the item inventory (turtles, eggs, XP). */
	public abstract void onBroken(ServerWorld world);

	public boolean handles(ItemStack stack) { return stack.getItem() instanceof TurtleCarrierItem; }

	/** Right-click with a carrier: put its turtle in, or scoop one out into an empty one. */
	public void useItem(PlayerEntity player, ItemStack stack) {
		StoredTurtle held = TurtleCarrierItem.turtle(stack);
		if (held != null) {
			Cargo cargo = Cargo.of(held);
			if (priority(cargo) > 0) {
				receive(cargo);
				TurtleCarrierItem.set(stack, null);
				player.sendMessage(status(), true);
			} else {
				player.sendMessage(Text.translatable("message.cheloniculture.machine_refuses"), true);
			}
		} else {
			StoredTurtle out = takeTurtle();
			if (out != null) TurtleCarrierItem.set(stack, out);
			player.sendMessage(out != null ? status() : Text.translatable("message.cheloniculture.machine_no_turtle"), true);
		}
	}

	/** Right-click without a carrier. */
	public void use(PlayerEntity player) { player.sendMessage(status(), true); }

	/** Cargo that has to leave a broken block: turtles reappear alive, eggs become turtle egg items that keep their clutch. */
	public static void spill(ServerWorld world, BlockPos pos, Cargo cargo) {
		cargo.turtle().ifPresent(t -> t.spawn(world, pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5));
		cargo.clutch().ifPresent(c -> ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, NestEggs.of(c)));
	}

	/** Slots from 0 that {@link #store} may fill. */
	protected int storageSlots() { return items.size(); }

	/** Adds a stack to the inventory, only if all of it fits. */
	protected boolean store(ItemStack stack) {
		int room = 0;
		for (ItemStack s : items.subList(0, storageSlots())) {
			if (s.isEmpty()) room += stack.getMaxCount();
			else if (ItemStack.areItemsAndComponentsEqual(s, stack)) room += s.getMaxCount() - s.getCount();
		}
		if (room < stack.getCount()) return false;
		ItemStack left = stack.copy();
		for (int i = 0; i < storageSlots() && !left.isEmpty(); i++) {
			ItemStack s = items.get(i);
			if (!s.isEmpty() && ItemStack.areItemsAndComponentsEqual(s, left)) {
				int n = Math.min(left.getCount(), s.getMaxCount() - s.getCount());
				s.increment(n);
				left.decrement(n);
			}
		}
		for (int i = 0; i < storageSlots() && !left.isEmpty(); i++) if (items.get(i).isEmpty()) items.set(i, left.split(left.getMaxCount()));
		markDirty();
		return true;
	}

	// ---- inventory ------------------------------------------------------------------------------------------------

	@Override public int size() { return items.size(); }
	@Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
	@Override public ItemStack getStack(int slot) { return items.get(slot); }
	@Override public ItemStack removeStack(int slot, int amount) { ItemStack s = Inventories.splitStack(items, slot, amount); markDirty(); return s; }
	@Override public ItemStack removeStack(int slot) { return Inventories.removeStack(items, slot); }
	@Override public void setStack(int slot, ItemStack stack) { items.set(slot, stack); markDirty(); }
	@Override public boolean canPlayerUse(PlayerEntity player) { return net.minecraft.inventory.Inventory.canPlayerUse(this, player); }
	@Override public void clear() { items.clear(); }
	@Override public int[] getAvailableSlots(Direction side) { return IntStream.range(0, items.size()).toArray(); }
	@Override public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) { return isValid(slot, stack); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return true; }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		Inventories.writeNbt(nbt, items, registries);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		items.clear();
		Inventories.readNbt(nbt, items, registries);
	}
}
