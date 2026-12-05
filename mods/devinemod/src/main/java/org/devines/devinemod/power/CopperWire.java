package org.devines.devinemod.power;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.devines.devinemod.Spu;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The copper dust network rules, shared by the glow (dust POWER) and the energy pushes so both always agree.
 *
 * <ul>
 *   <li>Dust links to dust beside it, dust on top of the block beside it (climbing, unless a solid block sits over
 *       this dust), and dust at the foot of the block beside it (dropping, if that side is open). Like redstone.
 *       Links are symmetric: climbing uses the same "can dust lie on it" test as placing dust does.</li>
 *   <li>A dust touches the blocks on its four sides and the block it lies on. Machines it touches join the network.</li>
 *   <li>A source's network starts at the dust touching it (hop 1) and reaches {@link Spu#WIRE_RANGE} hops.</li>
 *   <li>Nothing here loads chunks: dust and machines in unloaded chunks are simply not part of the network.</li>
 *   <li>The glow is recomputed once per network per tick, at the end of the world tick, for whatever changed.</li>
 * </ul>
 */
public final class CopperWire {
	/** Networks bigger than this are cut off, so a giant dust field can't stall a tick. */
	private static final int MAX_NETWORK = 4096;
	/** Dust whose network needs its glow recomputed, per world (see {@link #flush}). */
	private static final Map<World, Set<BlockPos>> DIRTY = new WeakHashMap<>();

	private static boolean loaded(BlockView world, BlockPos pos) {
		return !(world instanceof World w) || w.isPosLoaded(pos);
	}

	public static boolean isDust(BlockView world, BlockPos pos) {
		return loaded(world, pos) && world.getBlockState(pos).getBlock() instanceof CopperDustBlock;
	}

	private static boolean solid(BlockView world, BlockPos pos) {
		return world.getBlockState(pos).isSolidBlock(world, pos);
	}

	/** Whether dust can lie on top of the block at {@code pos} (a full top face, or a hopper, like redstone). */
	public static boolean canHoldDust(BlockView world, BlockPos pos) {
		BlockState s = world.getBlockState(pos);
		return s.isSideSolidFullSquare(world, pos, Direction.UP) || s.isOf(Blocks.HOPPER);
	}

	/** Dust linked to the dust at {@code pos}. */
	public static List<BlockPos> links(BlockView world, BlockPos pos) {
		List<BlockPos> out = new ArrayList<>(4);
		boolean openAbove = !solid(world, pos.up());
		for (Direction dir : Direction.Type.HORIZONTAL) {
			BlockPos side = pos.offset(dir);
			if (!loaded(world, side)) continue;
			if (isDust(world, side)) { out.add(side); continue; }
			if (openAbove && canHoldDust(world, side) && isDust(world, side.up())) out.add(side.up());
			if (!solid(world, side) && isDust(world, side.down())) out.add(side.down());
		}
		return out;
	}

	/** Every place a dust at {@code pos} could link to, whether or not the link holds right now (for refreshing after a removal). */
	static List<BlockPos> possibleLinks(BlockPos pos) {
		List<BlockPos> out = new ArrayList<>(12);
		for (Direction dir : Direction.Type.HORIZONTAL) {
			BlockPos side = pos.offset(dir);
			out.add(side);
			out.add(side.up());
			out.add(side.down());
		}
		return out;
	}

	/** Blocks a dust touches: its four sides and the block under it. */
	public static List<BlockPos> touching(BlockPos dust) {
		List<BlockPos> out = new ArrayList<>(5);
		for (Direction dir : Direction.Type.HORIZONTAL) out.add(dust.offset(dir));
		out.add(dust.down());
		return out;
	}

	/** Dust touching a machine: on its four sides or lying on top of it. */
	public static List<BlockPos> dustAround(BlockView world, BlockPos machine) {
		List<BlockPos> out = new ArrayList<>(5);
		for (Direction dir : Direction.Type.HORIZONTAL) if (isDust(world, machine.offset(dir))) out.add(machine.offset(dir));
		if (isDust(world, machine.up())) out.add(machine.up());
		return out;
	}

	private static boolean isMachine(World world, BlockPos pos) {
		return loaded(world, pos) && world.getBlockState(pos).getBlock() instanceof CopperConnectable;
	}

	/** What a source reaches: wire hops per dust, and the machines along it (nearest first; adjacent ones count too). */
	public record Reach(Map<BlockPos, Integer> dust, Set<BlockPos> machines) {}

	public static Reach reach(World world, BlockPos source) {
		Map<BlockPos, Integer> hops = new LinkedHashMap<>();
		Set<BlockPos> machines = new LinkedHashSet<>();
		for (Direction dir : Direction.values()) if (isMachine(world, source.offset(dir))) machines.add(source.offset(dir));
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		for (BlockPos d : dustAround(world, source)) { hops.put(d, 1); queue.add(d); }
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			int h = hops.get(p);
			for (BlockPos t : touching(p)) if (!t.equals(source) && isMachine(world, t)) machines.add(t);
			if (h >= Spu.WIRE_RANGE) continue;
			for (BlockPos n : links(world, p)) if (!hops.containsKey(n)) { hops.put(n, h + 1); queue.add(n); }
		}
		machines.remove(source);
		return new Reach(hops, machines);
	}

	/**
	 * Give {@code perSink} SPU to every machine that wants it, nearest first, while {@code budget} lasts. Buffers only
	 * get energy from non-buffers. Each machine that gets power throws a spark. Returns how much was handed out.
	 */
	public static int push(World world, BlockPos source, int budget, int perSink, boolean fromBuffer) {
		if (budget <= 0) return 0;
		int given = 0;
		for (BlockPos m : reach(world, source).machines()) {
			if (budget - given < perSink) break;
			BlockEntity be = world.getBlockEntity(m);
			if (!(be instanceof CopperEnergySink sink) || (fromBuffer && sink.isBuffer()) || !sink.canReceiveCopperEnergy()) continue;
			sink.receiveCopperEnergy(perSink);
			given += perSink;
			if (world instanceof ServerWorld sw) sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, m.getX() + 0.5, m.getY() + 1.05, m.getZ() + 0.5, 3, 0.25, 0.02, 0.25, 0.02);
		}
		return given;
	}

	/** A source turned live or dead: wake the dust touching it so the wire relights. */
	public static void sourceChanged(World world, BlockPos source) {
		world.updateNeighbors(source, world.getBlockState(source).getBlock());
	}

	/** Ask for the glow of the network around {@code dust} to be recomputed at the end of this tick. */
	static void markDirty(World world, BlockPos dust) {
		if (world.isClient) return;
		DIRTY.computeIfAbsent(world, w -> new LinkedHashSet<>()).add(dust.toImmutable());
	}

	/** Recompute the glow of every network marked this tick (once each). Runs at the end of each world tick; tests call it to settle. */
	public static void flush(World world) {
		Set<BlockPos> dirty = DIRTY.remove(world);
		if (dirty == null) return;
		Set<BlockPos> done = new java.util.HashSet<>();
		for (BlockPos p : dirty) if (!done.contains(p)) done.addAll(refresh(world, p));
	}

	/** Recompute the glow of the whole network containing the dust at {@code start}; returns the network. */
	private static Set<BlockPos> refresh(World world, BlockPos start) {
		if (world.isClient || !isDust(world, start)) return Set.of();
		Set<BlockPos> net = new LinkedHashSet<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		net.add(start);
		queue.add(start);
		while (!queue.isEmpty() && net.size() < MAX_NETWORK) {
			for (BlockPos n : links(world, queue.poll())) if (net.add(n)) queue.add(n);
		}
		queue.clear();
		Map<BlockPos, Integer> power = new HashMap<>();
		for (BlockPos p : net) {
			int level = 0;
			for (BlockPos t : touching(p)) {
				if (!loaded(world, t)) continue;
				BlockState s = world.getBlockState(t);
				if (s.getBlock() instanceof CopperPowerSource src && src.isCopperLive(world, t, s)) { level = Spu.WIRE_RANGE; break; }
			}
			power.put(p, level);
			if (level > 0) queue.add(p);
		}
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			int next = power.get(p) - 1;
			if (next <= 0) continue;
			for (BlockPos n : links(world, p)) {
				Integer cur = power.get(n);
				if (cur != null && cur < next) { power.put(n, next); queue.add(n); }
			}
		}
		for (BlockPos p : net) {
			BlockState s = world.getBlockState(p);
			int level = Math.min(15, power.get(p));
			if (s.getBlock() instanceof CopperDustBlock && s.get(CopperDustBlock.POWER) != level) {
				world.setBlockState(p, s.with(CopperDustBlock.POWER, level), Block.NOTIFY_LISTENERS);
			}
		}
		return net;
	}

	private CopperWire() {}
}
