package org.devines.paratech.thaumaturgy;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.decoration.BlockAttachedEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.PersistentState;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The explosions under way in a world. The damage is done at once; the blocks go over the next ticks, a chunk section at a time from the
 * middle out, for {@link Tuning#BLAST_NANOS} a tick. What is left to do is saved with the world, and which blocks go depends only on the blast's seed
 * and their place, so it can stop anywhere, and doing a section twice does no harm. It never loads a chunk: the sections of those that aren't there wait until they are.
 */
public final class Blasts extends PersistentState {
	private static final Type<Blasts> TYPE = new Type<>(Blasts::new, Blasts::read, null);
	private static final String ID = "paratech_blasts";
	private static final RegistryKey<DamageType> DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id("thaumic_blast"));

	/** Blocks it leaves alone: everything made of Scrantonum. */
	public static final TagKey<Block> IMMUNE = TagKey.of(RegistryKeys.BLOCK, Paratech.id("thaumic_blast_immune"));

	/** One of them; {@code left} has its chunk sections, column by column, each from the bottom up. */
	private static final class Blast {
		final BlockPos center;
		final int radius;
		final long seed;
		final LongLinkedOpenHashSet left = new LongLinkedOpenHashSet();
		int removed, ticks, wait;
		long longest;

		Blast(BlockPos center, int radius, long seed) {
			this.center = center;
			this.radius = radius;
			this.seed = seed;
		}
	}

	private final List<Blast> all = new ArrayList<>();

	// ---- setting one off ----------------------------------------------------------------------------------------------

	/** Everything a Thaumaturgy Experiment 2 does when its time is up. */
	public static void detonate(ServerWorld world, BlockPos center) {
		world.removeBlockEntity(center);
		world.setBlockState(center, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		start(world, center, Tuning.BLAST_RADIUS);
		OrangeMote.spawn(world, center);
		PackCore.signal("paratech:thaumic_blast");
	}

	/** The explosion alone. */
	public static void start(ServerWorld world, BlockPos center, int radius) {
		Blast blast = new Blast(center.toImmutable(), radius, world.getRandom().nextLong());
		sections(world, blast);
		Blasts blasts = world.getPersistentStateManager().getOrCreate(TYPE, ID);
		blasts.all.add(blast);
		blasts.markDirty();
		show(world, center.toCenterPos(), radius);
		hurt(world, center.toCenterPos(), radius);
	}

	private static void sections(ServerWorld world, Blast blast) {
		BlockPos c = blast.center;
		int r = blast.radius, bottom = Math.max(world.getBottomY(), c.getY() - r) >> 4, top = Math.min(world.getTopYInclusive(), c.getY() + r) >> 4;
		List<ChunkPos> columns = new ArrayList<>();
		for (int x = c.getX() - r >> 4; x <= c.getX() + r >> 4; x++) for (int z = c.getZ() - r >> 4; z <= c.getZ() + r >> 4; z++) columns.add(new ChunkPos(x, z));
		columns.sort(Comparator.comparingDouble(p -> c.getSquaredDistance(p.getCenterAtY(c.getY()))));
		for (ChunkPos p : columns) for (int y = bottom; y <= top; y++)
			if (new Box(p.getStartX(), y << 4, p.getStartZ(), p.getEndX() + 1, (y << 4) + 16, p.getEndZ() + 1).squaredMagnitude(c.toCenterPos()) <= r * r) blast.left.add(ChunkSectionPos.asLong(p.x, y, p.z));
	}

	private static void show(ServerWorld world, Vec3d c, int radius) {
		world.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_GENERIC_EXPLODE.value(), SoundCategory.BLOCKS, 16, 0.5f);
		world.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.BLOCKS, 16, 0.5f);
		world.spawnParticles(ParticleTypes.FLASH, true, false, c.x, c.y, c.z, 1, 0, 0, 0, 0);
		Random random = world.getRandom();
		for (int i = 0; i < 48; i++) {
			Vec3d at = c.add(new Vec3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().multiply(radius * Math.cbrt(random.nextDouble())));
			world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, true, false, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
	}

	// ---- creatures and things -----------------------------------------------------------------------------------------

	/** Hurts whatever any part of is inside. Things that are as good as blocks (items lying about, frames and paintings) are simply gone, and so is what carts and boats hold. */
	private static void hurt(ServerWorld world, Vec3d center, int radius) {
		for (Entity e : world.getOtherEntities(null, Box.of(center, 2 * radius, 2 * radius, 2 * radius), e -> !(e instanceof EnderDragonPart) && e.getBoundingBox().squaredMagnitude(center) <= radius * radius)) {
			if (e instanceof ItemEntity || e instanceof ExperienceOrbEntity || e instanceof BlockAttachedEntity) { e.discard(); continue; }
			if (e instanceof Inventory held) held.clear();
			e.damage(world, world.getDamageSources().create(DAMAGE), Tuning.BLAST_DAMAGE);
		}
	}

	// ---- blocks -------------------------------------------------------------------------------------------------------

	public static void register() { ServerTickEvents.END_WORLD_TICK.register(Blasts::tick); }

	/** Whether any blocks here are still to go. */
	public static boolean active(ServerWorld world) {
		Blasts blasts = world.getPersistentStateManager().get(TYPE, ID);
		return blasts != null && !blasts.all.isEmpty();
	}

	/** For testing: as if the world had been saved and loaded. */
	public static void reload(ServerWorld world) {
		Blasts blasts = world.getPersistentStateManager().get(TYPE, ID);
		if (blasts != null) world.getPersistentStateManager().set(ID, read(blasts.writeNbt(new NbtCompound(), world.getRegistryManager()), world.getRegistryManager()));
	}

	public static void tick(ServerWorld world) { tick(world, Tuning.BLAST_NANOS); }

	/** For testing, with a budget of its own: with no limit, how many ticks a blast takes doesn't depend on how fast the computer is. */
	public static void tick(ServerWorld world, long nanos) {
		if (!active(world)) return;
		Blasts blasts = world.getPersistentStateManager().get(TYPE, ID);
		long start = System.nanoTime();
		for (Blast blast : blasts.all) if (System.nanoTime() - start < nanos) blasts.step(world, blast, start, nanos);
		blasts.all.removeIf(blast -> {
			if (!blast.left.isEmpty()) return false;
			blasts.markDirty();
			Paratech.LOGGER.info("thaumic blast at {}: {} blocks gone in {} ticks, the longest {} us", blast.center.toShortString(), blast.removed, blast.ticks, blast.longest / 1_000);
			return true;
		});
	}

	private void step(ServerWorld world, Blast blast, long start, long nanos) {
		if (blast.wait > 0) { blast.wait--; return; }
		int done = 0;
		long column = ChunkPos.MARKER;
		boolean ready = false;
		for (LongIterator i = blast.left.iterator(); i.hasNext() && done < Tuning.BLAST_SECTIONS && System.nanoTime() - start < nanos; ) {
			ChunkSectionPos section = ChunkSectionPos.from(i.nextLong());
			if (section.toChunkPos().toLong() != column) {
				column = section.toChunkPos().toLong();
				ready = ready(world, section.getX(), section.getZ());
			}
			if (!ready) continue;
			clear(world, blast, section);
			i.remove();
			done++;
		}
		if (done == 0) { blast.wait = Tuning.BLAST_RETRY; return; }
		blast.ticks++;
		blast.longest = Math.max(blast.longest, System.nanoTime() - start);
		markDirty();
	}

	/** Whether the chunk is loaded, and all those round it: some blocks look at their neighbors as they go, which would load them. */
	private static boolean ready(ServerWorld world, int x, int z) {
		for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if (world.getChunkManager().getWorldChunk(x + dx, z + dz) == null) return false;
		return true;
	}

	private static void clear(ServerWorld world, Blast blast, ChunkSectionPos section) {
		WorldChunk chunk = world.getChunkManager().getWorldChunk(section.getX(), section.getZ());
		boolean empty = chunk.getSection(chunk.sectionCoordToIndex(section.getY())).isEmpty(); // open sky: only the clouds to see to
		BlockPos c = blast.center;
		BlockPos.Mutable pos = new BlockPos.Mutable();
		int bottom = Math.max(section.getMinY(), world.getBottomY());
		for (int y = bottom; y <= section.getMaxY(); y++) for (int z = section.getMinZ(); z <= section.getMaxZ(); z++) for (int x = section.getMinX(); x <= section.getMaxX(); x++) {
			int dx = x - c.getX(), dy = y - c.getY(), dz = z - c.getZ();
			if (dx * dx + dy * dy + dz * dz > blast.radius * blast.radius) continue;
			BlockState now = residue(blast.seed, c, pos.set(x, y, z));
			if (empty && now.isAir()) continue;
			BlockState was = chunk.getBlockState(pos);
			if (was.isAir()) {
				if (now.isAir()) continue;
			} else {
				if (was.getHardness(world, pos) < 0 || was.isIn(IMMUNE) || roll(blast.seed, pos) >= Tuning.BLAST_SHARE) continue;
				blast.removed++;
			}
			replace(world, chunk, pos.toImmutable(), was, now);
		}
		world.spawnParticles(ParticleTypes.EXPLOSION, true, false, section.getMinX() + 8, section.getMinY() + 8, section.getMinZ() + 8, 4, 5, 5, 5, 0);
	}

	/** What is in a place that is empty after the blast: mostly air, or a cloud of residue. */
	public static BlockState residue(long seed, BlockPos center, BlockPos pos) {
		double roll = roll(~seed, pos);
		if (roll >= Tuning.RESIDUE_SHARE || center.getSquaredDistance(pos) <= Tuning.RESIDUE_CLEAR * Tuning.RESIDUE_CLEAR) return Blocks.AIR.getDefaultState();
		return (roll < Tuning.RESIDUE_SHARE / 2 ? ModBlocks.GLITCHED_RESIDUE : ModBlocks.THAUMIC_RESIDUE).getDefaultState();
	}

	/** From 0 to 1, always the same for a place in a blast. */
	private static double roll(long seed, BlockPos pos) {
		long h = pos.asLong() * 0x9E3779B97F4A7C15L ^ seed;
		h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
		return ((h ^ h >>> 31) >>> 11) * 0x1p-53;
	}

	/**
	 * The parts of {@code World.setBlockState} that are needed, and no others: no neighbor hears of it, so water and sand stay as they are until something touches them,
	 * and mobs don't think their paths over for every block. Its block entity goes first, so a container has nothing left to spill when its block does.
	 */
	private static void replace(ServerWorld world, WorldChunk chunk, BlockPos pos, BlockState was, BlockState now) {
		if (was.hasBlockEntity()) chunk.removeBlockEntity(pos);
		if (chunk.setBlockState(pos, now, true) == null) return;
		world.getChunkManager().markForUpdate(pos);
		world.getPathNodeTypeCache().invalidate(pos);
		world.onBlockChanged(pos, was, now);
	}

	// ---- saving -------------------------------------------------------------------------------------------------------

	private static Blasts read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		Blasts blasts = new Blasts();
		for (NbtElement e : nbt.getList("Blasts", NbtElement.COMPOUND_TYPE)) {
			NbtCompound one = (NbtCompound) e;
			Blast blast = new Blast(BlockPos.fromLong(one.getLong("Center")), one.getInt("Radius"), one.getLong("Seed"));
			for (long section : one.getLongArray("Left")) blast.left.add(section);
			blast.removed = one.getInt("Removed");
			blast.ticks = one.getInt("Ticks");
			blast.longest = one.getLong("Longest");
			blasts.all.add(blast);
		}
		return blasts;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		NbtList list = new NbtList();
		for (Blast blast : all) {
			NbtCompound one = new NbtCompound();
			one.putLong("Center", blast.center.asLong());
			one.putInt("Radius", blast.radius);
			one.putLong("Seed", blast.seed);
			one.putLongArray("Left", blast.left.toLongArray());
			one.putInt("Removed", blast.removed);
			one.putInt("Ticks", blast.ticks);
			one.putLong("Longest", blast.longest);
			list.add(one);
		}
		nbt.put("Blasts", list);
		return nbt;
	}
}
