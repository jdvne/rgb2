package org.devines.paratech.machine;

import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.base.FilteringStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.minecraft.block.BlockState;
import net.minecraft.component.ComponentMap;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.ProcessingExperimentBlock.Stage;
import org.devines.paratech.screen.ProcessingExperimentScreenHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Takes in 100 iron, 10 carbon steel and 1 scrantonum cog, one a second, then works on for 100 seconds. After that it is a
 * source of T1 Processing data for as long as it has power. Never holds more cogs than it still needs. Its progress goes
 * with the item when it is broken.
 */
public class ProcessingExperimentBlockEntity extends MachineBlockEntity implements Ticking {
	/** Two slots of iron cogs, since a hundred don't fit in one; then carbon steel and scrantonum. */
	public static final int SLOTS = 4, KINDS = 3;
	private Processed done = Processed.NONE;
	/** Ticks since it last had power. */
	private int dark;

	public ProcessingExperimentBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.PROCESSING_EXPERIMENT_BE, pos, state, SLOTS, Role.SINK, Rf.EXPERIMENT_MAX); }

	// ---- cogs ----------------------------------------------------------------------------------------------------

	/** The kind of cog a slot takes: 0 iron, 1 carbon steel, 2 scrantonum. */
	public static int kind(int slot) { return Math.max(0, slot - 1); }
	public static Item cog(int kind) { return switch (kind) { case 0 -> ModItems.IRON_COG; case 1 -> ModItems.CARBON_STEEL_COG; default -> ModItems.SCRANTONUM_COG; }; }
	public static int quota(int kind) { return Processed.ALL.of(kind); }

	/** How many more of this kind fit, on top of those processed and those waiting. */
	public int room(int kind) {
		int held = 0;
		for (int s = 0; s < SLOTS; s++) if (kind(s) == kind) held += items.get(s).getCount();
		return Math.max(0, quota(kind) - done.of(kind) - held);
	}

	@Override public boolean isValid(int slot, ItemStack stack) { return stack.isOf(cog(kind(slot))) && room(kind(slot)) > 0; }

	/** What tubes put cogs into. A plain inventory's would take a whole stack at once, past the quota. */
	public Storage<ItemVariant> storage(@Nullable Direction side) {
		return new FilteringStorage<>(InventoryStorage.of(this, side)) {
			@Override
			public long insert(ItemVariant cog, long amount, TransactionContext transaction) {
				for (int k = 0; k < KINDS; k++) if (cog.isOf(cog(k)) && room(k) > 0) return super.insert(cog, Math.min(amount, room(k)), transaction);
				return 0;
			}
		};
	}

	// ---- working -------------------------------------------------------------------------------------------------

	public Processed processed() { return done; }

	/** Start it anywhere in its run, for rigs and tests. */
	public void setProcessed(Processed to) { done = to; markDirty(); }

	/** The next slot with a cog to take in, or -1. */
	private int next() {
		for (int s = 0; s < SLOTS; s++) if (!items.get(s).isEmpty() && done.of(kind(s)) < quota(kind(s))) return s;
		return -1;
	}

	private boolean power() {
		if (energy < Rf.EXPERIMENT_PER_TICK) { dark++; return false; }
		dark = 0;
		setEnergy(energy - Rf.EXPERIMENT_PER_TICK);
		return true;
	}

	@Override
	public void serverTick(ServerWorld world) {
		Stage was = getCachedState().get(ProcessingExperimentBlock.STAGE), on, off;
		boolean runs = false;
		if (done.complete()) {
			on = Stage.SOURCE;
			off = Stage.DORMANT;
			runs = power();
		} else {
			on = Stage.WORKING;
			off = Stage.IDLE;
			int slot = done.allCogs() ? -1 : next();
			if (done.allCogs() || slot >= 0) {
				runs = power();
				if (runs) work(slot);
			} else dark = Rf.PULSE + 1;
		}
		// power comes once a second: too little of it shouldn't make the stage flicker
		Stage now = runs || was == on && dark <= Rf.PULSE ? on : off;
		if (was != now) world.setBlockState(pos, getCachedState().with(ProcessingExperimentBlock.STAGE, now));
	}

	private void work(int slot) {
		done = done.tick();
		if (slot >= 0 && done.ticks() >= Rf.EXPERIMENT_COG_TICKS) {
			items.get(slot).decrement(1);
			done = done.cog(kind(slot));
		}
		markDirty();
	}

	@Override protected int guiValues() { return 6; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1, 2, 3 -> done.of(i - 1); case 4 -> done.ticks(); default -> getCachedState().get(ProcessingExperimentBlock.STAGE).ordinal(); }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new ProcessingExperimentScreenHandler(syncId, inv, this, gui); }

	// ---- saving: in the world, and on the item (loot table) -----------------------------------------------------------

	@Override
	protected void readComponents(ComponentsAccess components) {
		super.readComponents(components);
		done = components.getOrDefault(ModComponents.PROCESSED, Processed.NONE);
	}

	@Override
	protected void addComponents(ComponentMap.Builder builder) {
		super.addComponents(builder);
		if (!done.equals(Processed.NONE)) builder.add(ModComponents.PROCESSED, done);
	}

	@Override public void removeFromCopiedStackNbt(NbtCompound nbt) { super.removeFromCopiedStackNbt(nbt); nbt.remove("Processed"); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.put("Processed", Processed.CODEC.encodeStart(NbtOps.INSTANCE, done).getOrThrow());
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		done = Processed.CODEC.parse(NbtOps.INSTANCE, nbt.getCompound("Processed")).result().orElse(Processed.NONE);
	}
}
