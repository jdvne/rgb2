package org.devines.paratech.tube;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.Ticking;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** Holds a tube's filters (one per side, one for the tube) and does the pulling for its extracting ends. Items move at once. */
public class TubeBlockEntity extends BlockEntity implements Ticking {
	private static final int WHOLE = 6;
	private final DefaultedList<ItemStack> filters = DefaultedList.ofSize(7, ItemStack.EMPTY);
	private int age;

	public TubeBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.ITEM_TUBE_BE, pos, state); }

	@Override
	public void serverTick(ServerWorld world) {
		if (++age % Rf.TUBE_INTERVAL != 0) return;
		for (Direction d : Direction.values()) if (state(world).get(TubeBlock.ENDS.get(d)) == TubeEnd.EXTRACT) extract(world, d);
	}

	/** The real state: the cached one is out of date after {@link TubeBlock#onBlockAdded} joins a tube up as it is placed. */
	private BlockState state(World world) { return world.getBlockState(pos).getBlock() instanceof TubeBlock ? world.getBlockState(pos) : getCachedState(); }

	private void extract(ServerWorld world, Direction side) {
		BlockPos at = pos.offset(side);
		Storage<ItemVariant> source = world.isPosLoaded(at) ? ItemStorage.SIDED.find(world, at, side.getOpposite()) : null;
		if (source == null) return;
		Set<ItemVariant> kinds = new LinkedHashSet<>();
		for (StorageView<ItemVariant> v : source.nonEmptyViews()) kinds.add(v.getResource());
		long budget = Rf.TUBE_ITEMS;
		for (ItemVariant v : kinds) {
			if (TubeFilterItem.passes(filters.get(side.getId()), v.getItem())) budget -= send(world, source, at, v, budget);
			if (budget <= 0) return;
		}
	}

	/**
	 * Walk the network from this tube through tubes whose filter lets the item by, and fill the containers met: first those behind
	 * a filter that names the item, then the nearest.
	 */
	private long send(ServerWorld world, Storage<ItemVariant> source, BlockPos sourcePos, ItemVariant v, long budget) {
		if (!TubeFilterItem.passes(filters.get(WHOLE), v.getItem())) return 0;
		long sent = 0;
		Set<BlockPos> seen = new HashSet<>(Set.of(pos)), named = new HashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>(Set.of(pos));
		while (!queue.isEmpty() && sent < budget) {
			BlockPos p = queue.poll();
			BlockState tube = world.getBlockState(p);
			if (!(tube.getBlock() instanceof TubeBlock)) continue;
			for (Direction d : Direction.values()) {
				BlockPos n = p.offset(d);
				TubeEnd end = tube.get(TubeBlock.ENDS.get(d));
				if (end == TubeEnd.NONE || end == TubeEnd.EXTRACT || !world.isPosLoaded(n)) continue;
				if (end == TubeEnd.TUBE) {
					if (seen.size() < Rf.TUBE_MAX && seen.add(n) && world.getBlockEntity(n) instanceof TubeBlockEntity t && TubeFilterItem.passes(t.filters.get(WHOLE), v.getItem())) {
						if (!named.contains(p) && TubeFilterItem.list(t.filters.get(WHOLE)).isEmpty()) queue.addLast(n);
						else { named.add(n); queue.addFirst(n); }
					}
				} else if (!n.equals(sourcePos)) {
					sent += StorageUtil.move(source, ItemStorage.SIDED.find(world, n, d.getOpposite()), v::equals, budget - sent, null);
					if (sent >= budget) break;
				}
			}
		}
		return sent;
	}

	// ---- filters -------------------------------------------------------------------------------------------------

	/** Fit a filter on an end, or (null) on the whole tube. Returns the one it replaces. */
	public ItemStack setFilter(@Nullable Direction end, ItemStack filter) {
		int i = end == null ? WHOLE : end.getId();
		ItemStack old = filters.set(i, filter);
		markDirty();
		boolean any = filters.stream().anyMatch(s -> !s.isEmpty());
		if (world != null && state(world).get(TubeBlock.FILTERED) != any) world.setBlockState(pos, state(world).with(TubeBlock.FILTERED, any));
		return old;
	}

	/** Take the filter of the end clicked; without one there, the tube's own, else any other. */
	ItemStack takeFilter(Direction clicked) {
		if (!filters.get(clicked.getId()).isEmpty()) return setFilter(clicked, ItemStack.EMPTY);
		if (!filters.get(WHOLE).isEmpty()) return setFilter(null, ItemStack.EMPTY);
		for (Direction d : Direction.values()) if (!filters.get(d.getId()).isEmpty()) return setFilter(d, ItemStack.EMPTY);
		return ItemStack.EMPTY;
	}

	void scatter() { if (world != null) ItemScatterer.spawn(world, pos, filters); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		Inventories.writeNbt(nbt, filters, registries);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		filters.clear();
		Inventories.readNbt(nbt, filters, registries);
	}
}
