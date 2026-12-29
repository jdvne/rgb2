package org.devines.paratech.storage;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.CombinedStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.text.Text;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.screen.StorageScreenHandler;
import org.devines.paratech.world.MicroFactoryLayout;

import java.util.ArrayList;
import java.util.List;

/** The slot, catalog and barrel containers: counted entries rather than stacks, open to hoppers and tubes on every side. */
public class StorageBlockEntity extends BlockEntity implements NamedScreenHandlerFactory {
	public final StorageBlock.Kind kind;
	public final List<Entry> entries = new ArrayList<>();
	public final CombinedStorage<ItemVariant, Entry> storage = new CombinedStorage<>(entries);

	/** What the sides of the block show: every item it has any of. On the client this is all it knows of the contents. */
	private List<ItemStack> shown = List.of();

	public StorageBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.STORAGE_BE, pos, state);
		kind = state.getBlock() instanceof StorageBlock b ? b.kind : StorageBlock.Kind.SLOT;
		for (int i = 0; i < kind.entries; i++) entries.add(new Entry());
	}

	public final class Entry extends SingleVariantStorage<ItemVariant> {
		@Override protected ItemVariant getBlankVariant() { return ItemVariant.blank(); }
		@Override protected long getCapacity(ItemVariant v) { return (long) kind.stacks * Math.min(64, v.isBlank() ? 64 : v.toStack().getMaxCount()); }
		@Override protected boolean canInsert(ItemVariant v) { return !kind.manual || !variant.isBlank(); }

		@Override
		public long extract(ItemVariant v, long max, TransactionContext tx) {
			long n = super.extract(v, max, tx);
			if (n > 0 && kind.manual) variant = v; // stays set when it runs out
			return n;
		}

		@Override protected void onFinalCommit() { markDirty(); refreshShown(); }

		public ItemStack icon() { return variant.toStack(); }

		private long insertNow(ItemVariant v, long n) {
			try (Transaction tx = Transaction.openOuter()) { long in = insert(v, n, tx); tx.commit(); return in; }
		}

		private long extractNow(long n) {
			if (amount == 0) return 0;
			try (Transaction tx = Transaction.openOuter()) { long out = extract(variant, n, tx); tx.commit(); return out; }
		}

		/** Set what an empty entry takes. False if it holds items, or another entry is already set to it. */
		public boolean assign(ItemVariant v) {
			if (amount > 0) return variant.equals(v);
			if (!v.isBlank() && entries.stream().anyMatch(e -> e != this && e.variant.equals(v))) return false;
			variant = v;
			markDirty();
			refreshShown();
			return true;
		}

		/** Put (some of) a stack in by hand, setting an empty entry to it. Returns how many went in. */
		public int put(ItemStack stack, int count) {
			ItemVariant v = ItemVariant.of(stack);
			return assign(v) ? (int) insertNow(v, count) : 0;
		}

		/** Take up to {@code count} out by hand (never more than a stack). */
		public ItemStack take(int count) {
			ItemVariant v = variant;
			int n = (int) extractNow(Math.min(count, v.isBlank() ? 0 : v.toStack().getMaxCount()));
			return n == 0 ? ItemStack.EMPTY : v.toStack(n);
		}
	}

	/** Shift-clicked in: like automation, so a catalog only takes items it is set to. Returns how many went in. */
	public int quickInsert(ItemStack stack) {
		try (Transaction tx = Transaction.openOuter()) {
			long n = storage.insert(ItemVariant.of(stack), stack.getCount(), tx);
			tx.commit();
			return (int) n;
		}
	}

	/** Fill it during worldgen, when there is no world yet to tell. */
	public void stock(List<MicroFactoryLayout.Stock> stock) {
		for (int i = 0; i < Math.min(stock.size(), entries.size()); i++) {
			entries.get(i).variant = ItemVariant.of(stock.get(i).item());
			entries.get(i).amount = stock.get(i).count();
		}
		shown = held(entries);
		markDirty();
	}

	// ---- the item on the sides --------------------------------------------------------------------------------------

	public List<ItemStack> shown() { return shown; }

	private static List<ItemStack> held(List<Entry> entries) { return entries.stream().filter(e -> e.amount > 0).map(Entry::icon).toList(); }

	private void refreshShown() {
		if (world == null || world.isClient) return;
		List<ItemStack> now = held(entries);
		boolean same = now.size() == shown.size();
		for (int i = 0; same && i < now.size(); i++) same = ItemStack.areItemsAndComponentsEqual(now.get(i), shown.get(i));
		if (same) return;
		shown = now;
		world.updateListeners(pos, getCachedState(), getCachedState(), Block.NOTIFY_LISTENERS);
	}

	@Override public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }

	@Override
	public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
		NbtCompound nbt = new NbtCompound();
		NbtList list = new NbtList();
		for (ItemStack s : shown) list.add(s.toNbt(registries));
		nbt.put("Shown", list);
		return nbt;
	}

	/** Everything in it, in whole stacks. */
	public List<ItemStack> contents() {
		List<ItemStack> all = new ArrayList<>();
		for (Entry e : entries) for (long left = e.amount; left > 0; left -= 64) all.add(e.variant.toStack((int) Math.min(64, left)));
		return all;
	}

	void scatter() {
		if (world == null || world.isClient) return;
		for (Entry e : entries) for (ItemStack s = e.take(64); !s.isEmpty(); s = e.take(64)) ItemScatterer.spawn(world, pos.getX(), pos.getY(), pos.getZ(), s);
	}

	@Override public Text getDisplayName() { return getCachedState().getBlock().getName(); }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new StorageScreenHandler(syncId, inv, this); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		NbtList list = new NbtList();
		for (int i = 0; i < entries.size(); i++) {
			if (entries.get(i).variant.isBlank()) continue;
			NbtCompound e = new NbtCompound();
			SingleVariantStorage.writeNbt(entries.get(i), ItemVariant.CODEC, e, registries);
			e.putInt("Index", i);
			list.add(e);
		}
		nbt.put("Entries", list);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		if (nbt.contains("Shown")) {
			shown = nbt.getList("Shown", NbtElement.COMPOUND_TYPE).stream().flatMap(e -> ItemStack.fromNbt(registries, e).stream()).toList();
			return;
		}
		for (Entry e : entries) { e.variant = ItemVariant.blank(); e.amount = 0; }
		for (NbtElement t : nbt.getList("Entries", NbtElement.COMPOUND_TYPE)) {
			NbtCompound e = (NbtCompound) t;
			int i = e.getInt("Index");
			if (i >= 0 && i < entries.size()) SingleVariantStorage.readNbt(entries.get(i), ItemVariant.CODEC, ItemVariant::blank, e, registries);
		}
		shown = held(entries);
	}
}
