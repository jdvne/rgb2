package org.devines.cheloniculture.automation;

import net.minecraft.block.BlockState;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.item.TurtleCarrierItem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Releases one queued adult every {@link #RELEASE_TICKS}, while it touches water. Pearls pile up inside; XP is stored and
 * paid out when a player takes something from the GUI, like a furnace. Hoppers feed filled carriers in from the top and
 * sides and pull pearls and emptied carriers out of the bottom.
 */
public class TideGateBlockEntity extends MachineBlockEntity {
	public static final int RELEASE_TICKS = 200, QUEUE = 8;
	public static final int SLOT_INPUT = 0, SLOT_PEARLS = 1, SLOT_SPENT = 2;

	private List<StoredTurtle> queue = new ArrayList<>();
	private int progress;
	private int storedXp;

	public TideGateBlockEntity(BlockPos pos, BlockState state) { super(ModAutomation.TIDE_GATE_BE, pos, state, 3); }

	/** GUI numbers: release progress (permille), in water, stored XP. */
	private final PropertyDelegate data = MachineScreenHandler.properties(3, i -> switch (i) {
		case 0 -> progress * 1000 / RELEASE_TICKS;
		case 1 -> inWater() ? 1 : 0;
		default -> Math.min(storedXp, Short.MAX_VALUE);
	});

	public int queued() { return queue.size(); }
	public List<StoredTurtle> queue() { return queue; }
	public int storedXp() { return storedXp; }

	public boolean inWater() {
		for (Direction d : Direction.values()) if (world.getFluidState(pos.offset(d)).getFluid().matchesType(Fluids.WATER)) return true;
		return false;
	}

	@Override
	public void serverTick(ServerWorld world) {
		// unload a carrier fed in by a hopper or by hand, then move it out of the way
		StoredTurtle fed = TurtleCarrierItem.turtle(items.get(SLOT_INPUT));
		if (fed != null && gateAccepts(fed) && queue.size() < QUEUE) {
			queue.add(fed);
			TurtleCarrierItem.set(items.get(SLOT_INPUT), null);
			sync();
		}
		ItemStack in = items.get(SLOT_INPUT);
		if (in.getItem() instanceof TurtleCarrierItem && TurtleCarrierItem.turtle(in) == null && items.get(SLOT_SPENT).isEmpty()) {
			items.set(SLOT_SPENT, in);
			items.set(SLOT_INPUT, ItemStack.EMPTY);
			markDirty();
		}
		if (queue.isEmpty() || !inWater()) { progress = 0; return; }
		if (++progress >= RELEASE_TICKS && releaseNext(world)) progress = 0;
	}

	/** False if the pearl has nowhere to go: the turtle then waits. */
	public boolean releaseNext(ServerWorld world) {
		if (queue.isEmpty()) return false;
		Release r = Release.reward(queue.get(0).genome());
		if (r.pearls() > 0) {
			ItemStack out = items.get(SLOT_PEARLS);
			if (out.isEmpty()) items.set(SLOT_PEARLS, new ItemStack(ModItems.PEARL, r.pearls()));
			else if (out.isOf(ModItems.PEARL) && out.getCount() + r.pearls() <= out.getMaxCount()) out.increment(r.pearls());
			else return false;
		}
		storedXp += r.xp();
		queue.remove(0);
		world.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 20, 0.3, 0.2, 0.3, 0.1);
		world.spawnParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 30, 0.4, 0.1, 0.4, 0.1);
		world.playSound(null, pos, SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.BLOCKS, 0.4f, 1.4f);
		sync();
		return true;
	}

	/** Tagged and named turtles are keepers; the gate never takes them. */
	private static boolean gateAccepts(StoredTurtle t) { return !t.baby() && !t.tagged(); }

	@Override public boolean suits(Cargo cargo) { return cargo.turtle().isPresent() && gateAccepts(cargo.turtle().get()); }

	@Override
	public int priority(Cargo cargo) {
		return cargo.turtle().isPresent() && gateAccepts(cargo.turtle().get()) && queue.size() < QUEUE ? 1 : 0;
	}

	@Override
	public void receive(Cargo cargo) {
		queue.add(cargo.turtle().orElseThrow());
		sync();
	}

	@Override
	@Nullable
	public StoredTurtle takeTurtle() {
		if (queue.isEmpty()) return null;
		StoredTurtle t = queue.remove(queue.size() - 1);
		sync();
		return t;
	}

	public void payXp(ServerWorld world, Vec3d at) {
		if (storedXp <= 0) return;
		ExperienceOrbEntity.spawn(world, at, storedXp);
		storedXp = 0;
		markDirty();
	}

	@Override
	public void use(PlayerEntity player) {
		MachineScreenHandler.open(player, this, ModScreens.TIDE_GATE, data, Text.translatable("block.cheloniculture.tide_gate"));
	}

	@Override
	public Text status() {
		return Text.translatable(inWater() ? "message.cheloniculture.gate_status" : "message.cheloniculture.gate_dry", queue.size(), storedXp);
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		if (slot != SLOT_INPUT) return false;
		StoredTurtle t = TurtleCarrierItem.turtle(stack);
		return t != null && gateAccepts(t);
	}

	private static final int[] IN = {SLOT_INPUT}, OUT = {SLOT_PEARLS, SLOT_SPENT};

	/** Hoppers: full carriers in from the top and sides, pearls and emptied carriers out of the bottom. */
	@Override public int[] getAvailableSlots(Direction side) { return side == Direction.DOWN ? OUT : IN; }

	@Override
	public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot != SLOT_INPUT; }

	@Override
	public void onBroken(ServerWorld world) {
		for (StoredTurtle t : queue) spill(world, pos, Cargo.of(t));
		queue.clear();
		payXp(world, Vec3d.ofCenter(pos));
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		putList(nbt, "Queue", StoredTurtle.CODEC, queue, registries);
		nbt.putInt("Xp", storedXp);
		nbt.putInt("Progress", progress);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		queue = getList(nbt, "Queue", StoredTurtle.CODEC, registries);
		storedXp = nbt.getInt("Xp");
		progress = nbt.getInt("Progress");
	}
}
