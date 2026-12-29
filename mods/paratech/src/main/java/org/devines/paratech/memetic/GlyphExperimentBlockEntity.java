package org.devines.paratech.memetic;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.Ticking;
import org.devines.paratech.world.GlyphFeature;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The chunks a Glyph Experiment has yet to do, nearest first, one a tick. It never loads or makes a chunk: those that aren't there go to the
 * back of the line, and once none has been there for {@link Tuning#EXPERIMENT_PATIENCE} ticks, the rest get no glyphs.
 */
public class GlyphExperimentBlockEntity extends BlockEntity implements Ticking {
	private final ArrayDeque<ChunkPos> left = new ArrayDeque<>();
	/** Ticks since the last chunk that was there. */
	private int idle;
	/** Glyphs so far, of class E and in all. */
	private int classE, made;

	public GlyphExperimentBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.GLYPH_EXPERIMENT_BE, pos, state); }

	/** All chunks in reach, nearest first. */
	public static List<ChunkPos> chunks(ChunkPos home) {
		int r = Tuning.EXPERIMENT_RADIUS;
		List<ChunkPos> all = new ArrayList<>();
		for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) if (x * x + z * z <= r * r) all.add(new ChunkPos(home.x + x, home.z + z));
		all.sort(Comparator.comparingInt(c -> c.getSquaredDistance(home)));
		return all;
	}

	public void start() {
		left.clear();
		left.addAll(chunks(new ChunkPos(pos)));
		idle = classE = made = 0;
		markDirty();
		light(true);
	}

	public boolean running() { return !left.isEmpty(); }
	public int percent() { int all = chunks(new ChunkPos(pos)).size(); return 100 * (all - left.size()) / all; }
	public int made() { return made; }
	public int classE() { return classE; }

	@Override
	public void serverTick(ServerWorld world) {
		if (left.isEmpty()) return;
		ChunkPos chunk = left.pop();
		if (ready(world, chunk)) {
			idle = 0;
			made += GlyphFeature.scatter(world, chunk, world.getRandom(), Tuning.EXPERIMENT_TRIES, Tuning.EXPERIMENT_TOP, this::kind, at -> GlyphFeature.chance(at.getY(), world.getBottomY(), Tuning.EXPERIMENT_TOP));
		} else if (++idle < Tuning.EXPERIMENT_PATIENCE) left.add(chunk);
		else left.clear();
		markDirty();
		if (!left.isEmpty()) return;
		light(false);
		world.playSound(null, pos, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.BLOCKS, 1, 0.6f);
		Paratech.LOGGER.info("glyph experiment at {} made {} glyphs, {} of class E", pos.toShortString(), made, classE);
	}

	private Block kind(Random random) {
		boolean e = random.nextFloat() < Tuning.EXPERIMENT_CLASS_E;
		if (e) classE++;
		List<Block> kinds = ModBlocks.glyphs(e ? 'E' : 'F');
		return kinds.get(random.nextInt(kinds.size()));
	}

	/** Whether the chunk is loaded, and those beside it, which a glyph's wall may be in. */
	private static boolean ready(ServerWorld world, ChunkPos c) {
		var chunks = world.getChunkManager();
		return chunks.getWorldChunk(c.x, c.z) != null && chunks.getWorldChunk(c.x - 1, c.z) != null && chunks.getWorldChunk(c.x + 1, c.z) != null && chunks.getWorldChunk(c.x, c.z - 1) != null && chunks.getWorldChunk(c.x, c.z + 1) != null;
	}

	private void light(boolean on) { if (world != null) world.setBlockState(pos, getCachedState().with(GlyphExperimentBlock.LIT, on)); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putLongArray("Left", left.stream().mapToLong(ChunkPos::toLong).toArray());
		nbt.putInt("Idle", idle);
		nbt.putInt("Made", made);
		nbt.putInt("ClassE", classE);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		left.clear();
		for (long c : nbt.getLongArray("Left")) left.add(new ChunkPos(c));
		idle = nbt.getInt("Idle");
		made = nbt.getInt("Made");
		classE = nbt.getInt("ClassE");
	}
}
