package org.devines.paratech.bridge;

import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.power.Power;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * A wire without the wire: what a source offers either end is handed at once to whatever takes power at the other, and the source
 * gives up that and the loss. So there is no limit to pass on, nothing waits in between, and banks still never feed banks.
 *
 * <p>Whole RF go in and out, and the loss is rarely whole, so {@link #owed} keeps what was paid for and hasn't come out yet, in
 * thousandths: over time exactly the stated share is lost. It holds a few RF, since some machines take no less than that at a time.
 */
public class PowerBridgeBlockEntity extends BridgeBlockEntity {
	/** One RF, in the unit of the loss. */
	private static final int WHOLE = 1_000;
	/** The bridges this one offer of power has crossed: it crosses none twice, however they are wired together. */
	@Nullable private static Set<BlockPos> crossed;

	/** On its way: from generators, then from banks (which may not go into other banks). Always less than {@link Rf#POWER_BRIDGE_HELD}, so no overflow. */
	private final long[] owed = new long[2];
	private final boolean[] offered = new boolean[2];
	/** Pulses since power last came out here, counting down: wires glow meanwhile. */
	private int glow;
	private int age;

	public PowerBridgeBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.POWER_BRIDGE_BE, pos, state, 0, 0, BridgeKind.POWER); }

	@Override
	public void serverTick(ServerWorld world) {
		if (++age % Rf.PULSE != 0) return;
		Bridges.of(world).known(pos, kind);
		for (int lane = 0; lane < 2; lane++) {
			// what is left over goes with the next offer; without one, by itself
			if (!offered[lane] && owed[lane] >= WHOLE) carry(world, 0, new Power.Flow(lane == 1, true));
			offered[lane] = false;
		}
		if (glow > 0 && --glow == 0) { markDirty(); Power.changed(world, pos); }
	}

	@Override public boolean accepts(boolean fromBuffer) { return world instanceof ServerWorld w && partner(w) != null; }

	/** Whether it is sure to take a small, fixed helping whole. */
	@Override public boolean hungry() { return accepts(false) && owed[lane(Power.flow())] <= Rf.POWER_BRIDGE_HELD * WHOLE / 2; }

	@Override
	public int receive(int amount) {
		if (amount <= 0 || !(world instanceof ServerWorld w)) return 0;
		Power.Flow flow = Power.flow();
		if (flow.pulse()) offered[lane(flow)] = true;
		return carry(w, amount, flow);
	}

	private static int lane(Power.Flow flow) { return flow.fromBuffer() ? 1 : 0; }

	/** Offer the other end's surroundings what {@code amount} comes to there; returns how much of it was used. */
	private int carry(ServerWorld world, int amount, Power.Flow flow) {
		if (!(partner(world) instanceof PowerBridgeBlockEntity to)) return 0;
		boolean first = crossed == null;
		if (first) crossed = new HashSet<>();
		try {
			if (!crossed.add(pos)) return 0;
			crossed.add(to.pos);
			int lane = lane(flow);
			long share = WHOLE - BridgeKind.loss(BridgeKind.distance(pos, to.pos)), before = owed[lane];
			if (share <= 0) return 0;
			int out = Math.toIntExact((amount * share + before) / WHOLE);
			long came = out == 0 ? 0 : (long) Power.push(world, to.pos, out, flow.fromBuffer(), flow.pulse()) * WHOLE;
			// the least that pays for what came out, and then what is on its way is topped up
			long used = Math.max(0, Math.ceilDiv(came - before, share));
			used += Math.min(amount - used, Math.max(0, (Rf.POWER_BRIDGE_HELD * WHOLE - (before + used * share - came)) / share));
			owed[lane] = before + used * share - came;
			if (used > 0 || came > 0) markDirty();
			if (came > 0) to.arrived(world);
			return (int) used;
		} finally {
			if (first) crossed = null;
		}
	}

	private void arrived(ServerWorld world) {
		boolean dark = glow == 0;
		glow = 3;
		if (dark) { markDirty(); Power.changed(world, pos); }
	}

	/** Thousandths of RF on their way from here. */
	public long owed() { return owed[0] + owed[1]; }

	@Override public boolean isLive() { return glow > 0; }
	@Override protected Status working() { return glow > 0 || world instanceof ServerWorld w && partner(w) instanceof PowerBridgeBlockEntity p && p.glow > 0 ? Status.WORKING : Status.READY; }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putLong("Owed", owed[0]);
		nbt.putLong("OwedFromBanks", owed[1]);
		nbt.putInt("Glow", glow);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		owed[0] = Math.clamp(nbt.getLong("Owed"), 0, Rf.POWER_BRIDGE_HELD * WHOLE);
		owed[1] = Math.clamp(nbt.getLong("OwedFromBanks"), 0, Rf.POWER_BRIDGE_HELD * WHOLE);
		glow = nbt.getInt("Glow");
	}
}
