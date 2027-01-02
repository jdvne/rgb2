package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.Rf;
import org.jetbrains.annotations.Nullable;

/**
 * One slot in, one slot out, and RF every tick it works: the Furnace Machine and the Handiwork Machine, which differ in the
 * {@link #job} they see in the input. Short of power it waits, and keeps its progress like the other machines.
 */
public abstract class WorkBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen. */
	public enum Status { WORKING, NOTHING, POWER, FULL }

	/** What the input becomes, and in how many ticks. */
	protected record Job(ItemStack result, int ticks) {}

	public static final int SLOT_INPUT = 0, SLOT_OUTPUT = 1, SLOTS = 2;
	private final int perTick;
	private int progress, total;
	/** Ticks since it last had power. */
	private int cold;
	private Status status = Status.NOTHING;
	/** What it is working on; something else in its place starts over. Unknown after loading, when the saved progress stands. */
	@Nullable private Item working;

	protected WorkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int perTick, int maxEnergy) {
		super(type, pos, state, slots, Role.SINK, maxEnergy);
		this.perTick = perTick;
	}

	/** What to do with this input, or null for nothing. */
	@Nullable protected abstract Job job(ServerWorld world, ItemStack input);

	/** The result is in the output; use up what it took. */
	protected abstract void finished(ItemStack input);

	public Status status() { return status; }

	@Override
	public void serverTick(ServerWorld world) {
		ItemStack input = items.get(SLOT_INPUT);
		if (working != input.getItem()) {
			if (working != null) progress = 0;
			working = input.getItem();
		}
		Job job = input.isEmpty() ? null : job(world, input);
		BlockState state = getCachedState();
		boolean lit = false;
		if (job == null) { status = Status.NOTHING; progress = 0; }
		else if (!fits(job.result)) status = Status.FULL;
		else if (energy < perTick) {
			status = Status.POWER;
			lit = state.get(AlloyFurnaceBlock.LIT) && ++cold <= Rf.PULSE; // power comes once a second: too little of it shouldn't make the light flicker
		} else {
			status = Status.WORKING;
			lit = true;
			cold = 0;
			total = job.ticks;
			setEnergy(energy - perTick);
			if (++progress >= total) {
				progress = 0;
				ItemStack out = items.get(SLOT_OUTPUT);
				if (out.isEmpty()) items.set(SLOT_OUTPUT, job.result.copy()); else out.increment(job.result.getCount());
				finished(input);
			}
			markDirty();
		}
		if (state.get(AlloyFurnaceBlock.LIT) != lit) world.setBlockState(pos, state.with(AlloyFurnaceBlock.LIT, lit));
	}

	private boolean fits(ItemStack result) {
		ItemStack out = items.get(SLOT_OUTPUT);
		return out.isEmpty() || ItemStack.areItemsAndComponentsEqual(out, result) && out.getCount() + result.getCount() <= out.getMaxCount();
	}

	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == SLOT_OUTPUT; }
	@Override protected int guiValues() { return 4; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> progress; case 2 -> total; default -> status.ordinal(); }; }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Progress", progress); nbt.putInt("Total", total);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		progress = nbt.getInt("Progress"); total = nbt.getInt("Total");
	}
}
