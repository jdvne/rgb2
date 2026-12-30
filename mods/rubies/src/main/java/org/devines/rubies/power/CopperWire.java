package org.devines.rubies.power;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.rubies.Spu;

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
 *   <li>The glow is recomputed at the end of the world tick around whatever changed: no farther than a source reaches, so
 *       what a change costs doesn't grow with the network. A chunk that loads counts as a change to the dust in it.</li>
 * </ul>
 */
public final class CopperWire {
	/** Dust around which the glow needs recomputing, per world (see {@link #flush}). */
	private static final Map<World, Set<BlockPos>> DIRTY = new WeakHashMap<>();

	/** Whether the chunk is there to be read. {@code isPosLoaded} is already true for one still on its way, and reading that waits for it. */
	static boolean loaded(BlockView world, BlockPos pos) {
		return !(world instanceof World w) || !w.isOutOfHeightLimit(pos)
			&& w.getChunkManager().getWorldChunk(ChunkSectionPos.getSectionCoord(pos.getX()), ChunkSectionPos.getSectionCoord(pos.getZ())) != null;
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
	 * Offer every machine up to {@code perSink} RF, nearest first, while {@code budget} lasts. Buffers only get energy from
	 * non-buffers. Each machine that gets power throws a spark. Returns how much was taken, to the last RF.
	 */
	public static int push(World world, BlockPos source, int budget, int perSink, boolean fromBuffer) {
		if (budget <= 0) return 0;
		int given = 0;
		for (BlockPos m : reach(world, source).machines()) {
			if (given >= budget) break;
			BlockEntity be = world.getBlockEntity(m);
			if (!(be instanceof CopperEnergySink sink) || (fromBuffer && sink.isBuffer())) continue;
			int taken = sink.receiveCopperEnergy(Math.min(perSink, budget - given));
			if (taken <= 0) continue;
			given += taken;
			if (world instanceof ServerWorld sw) sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, m.getX() + 0.5, m.getY() + 1.05, m.getZ() + 0.5, 3, 0.25, 0.02, 0.25, 0.02);
		}
		return given;
	}

	/** A source turned live or dead: the wire at it relights. Not a block update, which would load the chunk next door. */
	public static void sourceChanged(World world, BlockPos source) {
		for (BlockPos p : dustAround(world, source)) markDirty(world, p);
	}

	/** Dust in a chunk was saved with the glow of a moment when more or less of its network was loaded. */
	public static void chunkLoaded(ServerWorld world, WorldChunk chunk) {
		ChunkSection[] sections = chunk.getSectionArray();
		for (int i = 0; i < sections.length; i++) {
			if (sections[i].isEmpty() || !sections[i].hasAny(s -> s.getBlock() instanceof CopperDustBlock)) continue;
			BlockPos corner = chunk.getPos().getBlockPos(0, chunk.sectionIndexToCoord(i) << 4, 0);
			for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++)
				if (sections[i].getBlockState(x, y, z).getBlock() instanceof CopperDustBlock) markDirty(world, corner.add(x, y, z));
		}
	}

	/** Ask for the glow around {@code dust} to be recomputed at the end of this tick. */
	static void markDirty(World world, BlockPos dust) {
		if (world.isClient) return;
		DIRTY.computeIfAbsent(world, w -> new LinkedHashSet<>()).add(dust.toImmutable());
	}

	/** Recompute the glow around everything marked this tick. Runs at the end of each world tick; tests call it to settle. */
	public static void flush(World world) {
		Set<BlockPos> dirty = DIRTY.remove(world);
		if (dirty == null) return;
		// a change can matter to dust a source's reach away, and whatever lights that dust is at most as far again
		Map<BlockPos, Integer> near = new LinkedHashMap<>();
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		for (BlockPos p : dirty) if (isDust(world, p) && near.putIfAbsent(p, 0) == null) queue.add(p);
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			int h = near.get(p);
			if (h < 2 * Spu.WIRE_RANGE) for (BlockPos n : links(world, p)) if (near.putIfAbsent(n, h + 1) == null) queue.add(n);
		}
		Map<BlockPos, Integer> power = new HashMap<>();
		for (BlockPos p : near.keySet()) if (touchesLiveSource(world, p)) { power.put(p, Spu.WIRE_RANGE); queue.add(p); }
		while (!queue.isEmpty()) {
			BlockPos p = queue.poll();
			int next = power.get(p) - 1;
			if (next > 0) for (BlockPos n : links(world, p)) if (near.containsKey(n) && power.putIfAbsent(n, next) == null) queue.add(n);
		}
		for (var e : near.entrySet()) {
			if (e.getValue() > Spu.WIRE_RANGE) continue;
			BlockState s = world.getBlockState(e.getKey());
			int level = Math.min(15, power.getOrDefault(e.getKey(), 0));
			// FORCE_STATE: a glow changes nothing for its neighbors, and telling them would load the chunk past the last one
			if (s.get(CopperDustBlock.POWER) != level) world.setBlockState(e.getKey(), s.with(CopperDustBlock.POWER, level), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		}
	}

	private static boolean touchesLiveSource(World world, BlockPos dust) {
		for (BlockPos t : touching(dust)) {
			if (!loaded(world, t)) continue;
			BlockState s = world.getBlockState(t);
			if (s.getBlock() instanceof CopperPowerSource src && src.isCopperLive(world, t, s)) return true;
		}
		return false;
	}

	private CopperWire() {}
}
