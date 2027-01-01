package org.devines.paratech.thaumaturgy;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.Ticking;
import org.devines.paratech.mob.ModMobs;
import org.devines.paratech.mob.TypeBlueBeing;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * While it is active (the block's {@code LIT}), Type Blue Beings are after it. It calls all those around ({@link Tuning#BEING_CALL}), wherever they are from, and sends
 * one itself only when none has been after it for a minute, or at the start. Each one it sends begins a new {@link #wave}: a being of an earlier wave that turns up
 * after all (it was unloaded, say) has been replaced, and vanishes. That and sending none while any are left is what keeps them from piling up.
 */
public class ThaumaturgyExperimentBlockEntity extends BlockEntity implements Ticking {
	/** Ticks without a click after which the next one counts. */
	private static final int LET_GO = 20;
	private static final int TRIES = 32, UP_AND_DOWN = 8;
	/** Those after it, as of the last look. */
	private final List<TypeBlueBeing> after = new ArrayList<>();
	/** Ticks until the next being, and until the next look around. */
	private int wait, look;
	/** How many it has sent. */
	private int wave;
	private int sinceClick = LET_GO;

	public ThaumaturgyExperimentBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.THAUMATURGY_EXPERIMENT_BE, pos, state); }

	public boolean running() { return getCachedState().get(ThaumaturgyExperimentBlock.LIT); }
	public int wave() { return wave; }
	/** Ticks until the next one, counting only while there is none. */
	public int waiting() { return wait; }

	/** Whether this click is a new one, and not the button still held down. */
	boolean letGo() {
		boolean fresh = sinceClick >= LET_GO;
		sinceClick = 0;
		return fresh;
	}

	public void activate() { set(true); }

	/** What was put in is lost. */
	public void deactivate(ServerWorld world) {
		set(false);
		world.playSound(null, pos, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1, 0.7f);
	}

	private void set(boolean on) {
		after.clear();
		wait = look = 0;
		world.setBlockState(pos, getCachedState().with(ThaumaturgyExperimentBlock.LIT, on));
		markDirty();
	}

	@Override public void serverTick(ServerWorld world) { tick(world, world::shouldTickEntity); }

	/** {@code runs}: where creatures move. One put anywhere else would only stand there. */
	public void tick(ServerWorld world, Predicate<BlockPos> runs) {
		if (sinceClick < LET_GO) sinceClick++;
		// a peaceful world has no monsters: none would last a tick
		if (!running() || world.getDifficulty() == Difficulty.PEACEFUL) return;
		if (--look <= 0) {
			look = Tuning.BEING_CALL_INTERVAL;
			after.clear();
			for (TypeBlueBeing b : around(world)) if (b.call(this)) after.add(b);
		}
		after.removeIf(b -> !b.isAlive() || !b.isAfter(this));
		if (!after.isEmpty()) {
			if (wait != Tuning.BEING_RESPAWN) { wait = Tuning.BEING_RESPAWN; markDirty(); }
			return;
		}
		markDirty();
		if (--wait > 0 || around(world).size() >= Tuning.BEING_CROWD) return;
		TypeBlueBeing sent = send(world, runs);
		if (sent == null) return; // nowhere yet
		after.add(sent);
		wait = Tuning.BEING_RESPAWN;
	}

	/** The beings in range that have a mind to do anything, and those of its own that a fight has led further off. Only looks where creatures are loaded. */
	private List<TypeBlueBeing> around(ServerWorld world) {
		return world.getEntitiesByClass(TypeBlueBeing.class, new Box(pos).expand(2 * Tuning.BEING_CALL),
			b -> b.isAlive() && !b.isAiDisabled() && (b.isAfter(this) || b.squaredDistanceTo(pos.toCenterPos()) <= Tuning.BEING_CALL * Tuning.BEING_CALL));
	}

	/** Puts a being a bit away: on the ground if there is any around, or else straight into the rock (or the air), which it can phase through. */
	@Nullable
	private TypeBlueBeing send(ServerWorld world, Predicate<BlockPos> runs) {
		TypeBlueBeing b = ModMobs.TYPE_BLUE_BEING.create(world, SpawnReason.TRIGGERED);
		if (b == null) return null;
		Random random = world.getRandom();
		BlockPos any = null, ground = null;
		for (int i = 0; i < TRIES && ground == null; i++) {
			double angle = random.nextDouble() * 2 * Math.PI, away = Tuning.BEING_SPAWN_MIN + random.nextDouble() * (Tuning.BEING_SPAWN_MAX - Tuning.BEING_SPAWN_MIN);
			BlockPos column = pos.add((int) Math.round(Math.cos(angle) * away), 0, (int) Math.round(Math.sin(angle) * away));
			if (!runs.test(column)) continue;
			any = column;
			for (int up = 0; up <= UP_AND_DOWN && ground == null; up++) for (BlockPos at : new BlockPos[]{column.up(up), column.down(up)}) if (b.fits(at)) { ground = at; break; }
		}
		BlockPos at = ground != null ? ground : any;
		if (at == null) return null;
		b.refreshPositionAndAngles(at, random.nextFloat() * 360, 0);
		if (ground == null) b.setPhasing(true);
		if (!world.spawnEntity(b)) return null;
		wave++;
		b.follow(this, true);
		b.playAmbientSound();
		return b;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Wait", wait);
		nbt.putInt("Wave", wave);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		wait = nbt.getInt("Wait");
		wave = nbt.getInt("Wave");
	}
}
