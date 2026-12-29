package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.power.Power;
import org.devines.paratech.screen.EnergyScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One block of a spawner generator. Blocks that touch form one generator: whichever member's pulse comes first pools the power
 * of them all, pushes it out of every member, shares out what is left, and resets the others' pulses, so a big generator
 * is walked once a second, not once per block.
 */
public class SpawnerGeneratorBlockEntity extends MachineBlockEntity implements Ticking {
	/** More than fills a spawner's whole space (9 x 3 x 9). */
	private static final int MAX_CLUSTER = 512;
	private int pulse = 1;
	@Nullable private BlockPos spawner;

	public SpawnerGeneratorBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.SPAWNER_GENERATOR_BE, pos, state, 0, Role.SOURCE, Rf.SPAWNER_MAX); }

	@Override
	public void serverTick(ServerWorld world) {
		if (isLive()) energy = Math.min(getMaxEnergy(), energy + Rf.SPAWNER_PER_TICK);
		if (--pulse > 0) return;
		List<SpawnerGeneratorBlockEntity> all = cluster(world);
		int pool = 0;
		for (SpawnerGeneratorBlockEntity be : all) {
			be.pulse = Rf.PULSE;
			be.checkSpawner(world);
			pool += be.energy;
		}
		int left = pool;
		for (SpawnerGeneratorBlockEntity be : all) if (left > 0) left -= Power.push(world, be.pos, left, false);
		if (left == pool) return;
		for (SpawnerGeneratorBlockEntity be : all) {
			be.energy = Math.min(left, be.getMaxEnergy());
			left -= be.energy;
			be.markDirty();
		}
	}

	private List<SpawnerGeneratorBlockEntity> cluster(ServerWorld world) {
		List<SpawnerGeneratorBlockEntity> out = new ArrayList<>(List.of(this));
		Set<BlockPos> seen = new HashSet<>(Set.of(pos));
		ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(pos));
		while (!queue.isEmpty() && out.size() < MAX_CLUSTER) {
			BlockPos p = queue.poll();
			for (Direction d : Direction.values()) {
				BlockPos n = p.offset(d);
				if (seen.add(n) && world.isPosLoaded(n) && world.getBlockEntity(n) instanceof SpawnerGeneratorBlockEntity be) { out.add(be); queue.add(n); }
			}
		}
		return out;
	}

	private void checkSpawner(ServerWorld world) {
		if (spawner == null || !world.isPosLoaded(spawner) || !world.getBlockState(spawner).isOf(Blocks.SPAWNER)) {
			spawner = null;
			int r = Rf.SPAWNER_RANGE;
			for (BlockPos p : BlockPos.iterate(pos.add(-r, -1, -r), pos.add(r, 1, r)))
				if (world.isPosLoaded(p) && world.getBlockState(p).isOf(Blocks.SPAWNER)) { spawner = p.toImmutable(); break; }
		}
		if (getCachedState().get(SpawnerGeneratorBlock.ACTIVE) == (spawner != null)) return;
		world.setBlockState(pos, getCachedState().with(SpawnerGeneratorBlock.ACTIVE, spawner != null));
		Power.changed(world, pos);
	}

	@Override public boolean isLive() { return getCachedState().get(SpawnerGeneratorBlock.ACTIVE); }
	@Override protected int guiValues() { return 3; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> isLive() ? Rf.SPAWNER_PER_TICK : 0; default -> getMaxEnergy(); }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new EnergyScreenHandler(syncId, inv, this); }
}
