package org.devines.paratech.power;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.PoweredBlock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/** Power through {@link ElectronumWireBlock}: any distance, no loss, up to {@link Rf#WIRE_PER_TICK} a tick for each run of wire. */
public final class ElectronumWire implements Power.Carrier {
	/** Another mod's machine at the end of a wire. */
	public interface Foreign { int give(ServerWorld world, BlockEntity to, int budget, boolean fromBuffer); }

	/** Blocks of other mods that wire joins, and how to feed them (the Rubies synergy adds both). */
	public static final List<Predicate<BlockState>> JOINS = new ArrayList<>();
	public static final List<Foreign> FOREIGN = new ArrayList<>();

	/** A run of wire, and the machines along it, nearest first. The run is named after its lowest-numbered block. */
	public record Run(long id, Set<BlockPos> machines) {}

	private static final class Used { long tick; final Map<Long, Integer> byRun = new HashMap<>(); }
	private static final Map<World, Used> USED = new WeakHashMap<>();

	public static boolean joins(BlockState state) {
		return state.getBlock() instanceof ElectronumWireBlock || state.getBlock() instanceof PoweredBlock || JOINS.stream().anyMatch(p -> p.test(state));
	}

	private static boolean isWire(World world, BlockPos pos) { return world.isPosLoaded(pos) && world.getBlockState(pos).getBlock() instanceof ElectronumWireBlock; }

	/** Every separate run of wire touching a source. */
	public static List<Run> runs(World world, BlockPos source) {
		List<Run> out = new ArrayList<>();
		Set<BlockPos> seen = new HashSet<>();
		for (Direction dir : Direction.values()) {
			BlockPos start = source.offset(dir);
			if (!isWire(world, start) || !seen.add(start)) continue;
			Set<BlockPos> machines = new LinkedHashSet<>();
			ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
			long id = start.asLong();
			while (!queue.isEmpty()) {
				BlockPos p = queue.poll();
				id = Math.min(id, p.asLong());
				for (Direction d : Direction.values()) {
					BlockPos n = p.offset(d);
					if (isWire(world, n)) { if (seen.size() < Rf.WIRE_MAX && seen.add(n)) queue.add(n); }
					else if (!n.equals(source) && world.isPosLoaded(n) && joins(world.getBlockState(n))) machines.add(n);
				}
			}
			out.add(new Run(id, machines));
		}
		return out;
	}

	@Override
	public int carry(ServerWorld world, BlockPos from, int budget, boolean fromBuffer) {
		Used used = USED.computeIfAbsent(world, w -> new Used());
		if (used.tick != world.getTime()) { used.tick = world.getTime(); used.byRun.clear(); }
		int given = 0;
		for (Run run : runs(world, from)) {
			int room = Math.min(budget - given, Rf.WIRE_PER_TICK - used.byRun.getOrDefault(run.id, 0)), moved = 0;
			for (BlockPos p : run.machines) {
				if (moved >= room) break;
				BlockEntity be = world.getBlockEntity(p);
				if (be instanceof MachineBlockEntity m) { if (m.accepts(fromBuffer)) moved += m.receive(room - moved); }
				else if (be != null) for (Foreign f : FOREIGN) moved += f.give(world, be, room - moved, fromBuffer);
			}
			used.byRun.merge(run.id, moved, Integer::sum);
			given += moved;
		}
		return given;
	}

	@Override public boolean everyTick() { return true; }
	@Override public void changed(World world, BlockPos pos) {}
}
