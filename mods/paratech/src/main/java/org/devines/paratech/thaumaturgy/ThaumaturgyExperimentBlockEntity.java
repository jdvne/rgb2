package org.devines.paratech.thaumaturgy;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.Ticking;
import org.devines.paratech.mob.ModMobs;
import org.devines.paratech.mob.TypeBlueBeing;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Predicate;

/**
 * While it is active (the block's {@code LIT}), one Type Blue Being is after it. It knows that one by its id alone: whenever that being isn't
 * around, dead or gone some other way, a minute's wait runs, and then there is a new one. Should the old one turn up after all, it finds
 * that it has been replaced and vanishes, so there are never two.
 */
public class ThaumaturgyExperimentBlockEntity extends BlockEntity implements Ticking {
	/** Ticks without a click after which the next one counts. */
	private static final int LET_GO = 20;
	private static final int TRIES = 32, UP_AND_DOWN = 8;
	@Nullable private UUID being;
	/** Ticks until the next being. */
	private int wait;
	private int sinceClick = LET_GO;

	public ThaumaturgyExperimentBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.THAUMATURGY_EXPERIMENT_BE, pos, state); }

	public boolean running() { return getCachedState().get(ThaumaturgyExperimentBlock.LIT); }
	/** Whether this is the one it sent for last. */
	public boolean isBeing(Entity entity) { return entity.getUuid().equals(being); }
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
		being = null;
		wait = 0;
		world.setBlockState(pos, getCachedState().with(ThaumaturgyExperimentBlock.LIT, on));
		markDirty();
	}

	@Override public void serverTick(ServerWorld world) { tick(world, world::shouldTickEntity); }

	/** {@code runs}: where creatures move. One put anywhere else would only stand there. */
	public void tick(ServerWorld world, Predicate<BlockPos> runs) {
		if (sinceClick < LET_GO) sinceClick++;
		// a peaceful world has no monsters: none would last a tick
		if (!running() || world.getDifficulty() == Difficulty.PEACEFUL) return;
		Entity known = being == null ? null : world.getEntity(being);
		if (known != null && known.isAlive()) {
			if (wait != Tuning.BEING_RESPAWN) { wait = Tuning.BEING_RESPAWN; markDirty(); }
			return;
		}
		markDirty();
		if (--wait > 0) return;
		TypeBlueBeing sent = send(world, runs);
		if (sent == null) return; // nowhere yet
		being = sent.getUuid();
		wait = Tuning.BEING_RESPAWN;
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
		b.setHome(pos);
		if (ground == null) b.setPhasing(true);
		if (!world.spawnEntity(b)) return null;
		b.playAmbientSound();
		return b;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		if (being != null) nbt.putUuid("Being", being);
		nbt.putInt("Wait", wait);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		being = nbt.containsUuid("Being") ? nbt.getUuid("Being") : null;
		wait = nbt.getInt("Wait");
	}
}
