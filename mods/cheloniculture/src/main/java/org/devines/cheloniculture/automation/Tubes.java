package org.devines.cheloniculture.automation;

import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Routing through connected tubes of one size. */
public final class Tubes {
	static final int MAX_SEARCH = 512;

	/** Where the next move goes: along the tube, into a machine, or out of an open tube end. */
	public enum Kind { ALONG, MACHINE, OUT }

	/** The next step from a tube toward the nearest destination, and how many moves away that destination is. */
	public record Step(Direction direction, Kind kind, int distance) {}

	/** What a tube can deliver to at this position: a machine, or the tank any of whose blocks this is. */
	@Nullable
	static TubePort portAt(ServerWorld world, BlockPos pos) {
		if (world.getBlockEntity(pos) instanceof TubePort port) return port;
		return TankParts.controllerFor(world, pos);
	}

	/** The way out of an open end (a tube joined on only one side), or null if this tube is not an end. */
	@Nullable
	private static Direction openEnd(ServerWorld world, BlockPos pos) {
		if (!(world.getBlockState(pos).getBlock() instanceof TubeBlock tube)) return null;
		Direction joined = null;
		for (Direction d : Direction.values()) {
			if (tube.link(world.getBlockState(pos.offset(d))) == TubeBlock.Link.NONE) continue;
			if (joined != null) return null;
			joined = d;
		}
		return joined == null ? null : joined.getOpposite();
	}

	/**
	 * The shortest way wins. Destinations are machines that will take the cargo and, for turtles (never eggs), open tube
	 * ends. At equal distance a machine beats an open end, then the keener machine (a tank over a gate).
	 */
	@Nullable
	public static Step route(ServerWorld world, BlockPos start, Cargo cargo) {
		Map<BlockPos, Direction> firstStep = new HashMap<>();
		Map<BlockPos, Integer> depth = new HashMap<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		firstStep.put(start, null);
		depth.put(start, 0);
		queue.add(start);
		Step best = null;
		int bestPriority = -1;
		while (!queue.isEmpty() && firstStep.size() <= MAX_SEARCH) {
			BlockPos pos = queue.poll();
			int distance = depth.get(pos) + 1;
			if (best != null && distance > best.distance()) break;
			boolean here = pos.equals(start);
			for (Direction d : Direction.values()) {
				BlockPos n = pos.offset(d);
				if (!world.isChunkLoaded(n)) continue;
				Direction first = here ? d : firstStep.get(pos);
				if (isTube(world.getBlockState(n), cargo.small())) {
					if (!firstStep.containsKey(n)) { firstStep.put(n, first); depth.put(n, distance); queue.add(n); }
				} else if (portAt(world, n) instanceof TubePort port) {
					int p = port.priority(cargo);
					if (p > 0 && p > bestPriority) { bestPriority = p; best = new Step(first, here ? Kind.MACHINE : Kind.ALONG, distance); }
				}
			}
			Direction out = cargo.turtle().isPresent() ? openEnd(world, pos) : null;
			if (out != null && best == null) {
				bestPriority = 0;
				best = new Step(here ? out : firstStep.get(pos), here ? Kind.OUT : Kind.ALONG, distance);
			}
		}
		return best;
	}

	/** Does the tube line from {@code start} reach any machine meant for this cargo, full or not, or an open end for a turtle? */
	private static boolean leadsToward(ServerWorld world, BlockPos start, Cargo cargo) {
		ArrayDeque<BlockPos> queue = new ArrayDeque<>(List.of(start));
		Set<BlockPos> seen = new HashSet<>(queue);
		while (!queue.isEmpty() && seen.size() <= MAX_SEARCH) {
			BlockPos pos = queue.poll();
			if (cargo.turtle().isPresent() && openEnd(world, pos) != null) return true;
			for (Direction d : Direction.values()) {
				BlockPos n = pos.offset(d);
				if (!world.isChunkLoaded(n)) continue;
				if (isTube(world.getBlockState(n), cargo.small())) {
					if (seen.add(n)) queue.add(n);
				} else if (portAt(world, n) instanceof TubePort port && port.suits(cargo)) {
					return true;
				}
			}
		}
		return false;
	}

	public static boolean isTube(BlockState state, boolean small) {
		return state.getBlock() instanceof TubeBlock t && t.small == small;
	}

	public static boolean hasTube(ServerWorld world, BlockPos machine, boolean small) {
		for (Direction d : Direction.values()) if (isTube(world.getBlockState(machine.offset(d)), small)) return true;
		return false;
	}

	/** Is there a tube line at this machine that this cargo could ever leave by? The line that only brings eggs in is none for a hatchling. */
	public static boolean wayOut(ServerWorld world, BlockPos machine, Cargo cargo) {
		for (Direction d : Direction.values()) if (isTube(world.getBlockState(machine.offset(d)), cargo.small()) && leadsToward(world, machine.offset(d), cargo)) return true;
		return false;
	}

	public static boolean send(ServerWorld world, BlockPos machine, Cargo cargo) { return send(world, List.of(machine), cargo); }

	/**
	 * Push cargo from a machine (any of its blocks) into the attached tube with the shortest way on. False = hold on to
	 * it. A turtle goes into a tube even with nowhere to go yet, and waits there, provided the line reaches a machine that takes
	 * its kind (so a hatchling never backs into the egg line); eggs need a destination.
	 */
	public static boolean send(ServerWorld world, List<BlockPos> machine, Cargo cargo) {
		TubeBlockEntity best = null, spare = null;
		Direction bestSide = null, spareSide = null;
		int bestDistance = Integer.MAX_VALUE;
		for (BlockPos from : machine) {
			for (Direction d : Direction.values()) {
				BlockPos p = from.offset(d);
				if (!isTube(world.getBlockState(p), cargo.small()) || !(world.getBlockEntity(p) instanceof TubeBlockEntity tube)) continue;
				Step step = route(world, p, cargo);
				if (step != null && step.distance() < bestDistance) { best = tube; bestSide = d; bestDistance = step.distance(); }
				else if (step == null && spare == null && tube.cargo() == null && leadsToward(world, p, cargo)) { spare = tube; spareSide = d; }
			}
		}
		if (best == null && cargo.turtle().isPresent()) { best = spare; bestSide = spareSide; }
		if (best == null || best.cargo() != null) return false;
		best.head(bestSide, Direction.NORTH);
		best.put(cargo);
		return true;
	}

	private Tubes() {}
}
