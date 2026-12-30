package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.gen.chunk.NoiseChunkGenerator;
import net.minecraft.world.gen.chunk.VerticalBlockSample;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;
import org.devines.paratech.Paratech;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.BuiltStructure;
import org.devines.paratech.world.ChamberLayout;
import org.devines.paratech.world.ChamberRock;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** The self test's part for where sealed chambers go: inside the rock. */
final class ChamberChecks {
	/** What the outside of a chamber touches: how many blocks in all, and how many of them are air, water and lava. */
	record Touch(int all, int air, int water, int lava) {
		double open() { return (double) (air + water + lava) / all; }
		Touch and(Touch o) { return new Touch(all + o.all, air + o.air, water + o.water, lava + o.lava); }
	}

	/** Chambers planned for each seed. */
	private static final int SITES = 5;

	static Touch touch(BlockBox room, Function<BlockPos, BlockState> world) {
		int all = 0, air = 0, water = 0, lava = 0;
		for (BlockPos p : BlockPos.iterate(room.getMinX() - 1, room.getMinY() - 1, room.getMinZ() - 1, room.getMaxX() + 1, room.getMaxY() + 1, room.getMaxZ() + 1)) {
			int out = (p.getX() < room.getMinX() || p.getX() > room.getMaxX() ? 1 : 0) + (p.getY() < room.getMinY() || p.getY() > room.getMaxY() ? 1 : 0) + (p.getZ() < room.getMinZ() || p.getZ() > room.getMaxZ() ? 1 : 0);
			if (out != 1) continue; // inside, or only at an edge
			BlockState state = world.apply(p);
			all++;
			if (state.isAir()) air++;
			else if (state.getBlock() instanceof FluidBlock) { if (state.isOf(Blocks.LAVA)) lava++; else water++; }
		}
		return new Touch(all, air, water, lava);
	}

	/** The chamber world seed {@code seed} would put in this chunk, by the generator's own rules; makes no chunks. */
	@Nullable
	static BuiltPiece planned(ServerWorld world, RegistryEntry<Structure> chamber, NoiseConfig noise, long seed, ChunkPos chunk) {
		var generator = world.getChunkManager().getChunkGenerator();
		StructureStart start = chamber.value().createStructureStart(chamber, world.getRegistryKey(), world.getRegistryManager(), generator, generator.getBiomeSource(), noise,
			world.getStructureTemplateManager(), seed, chunk, 0, world, chamber.value().getValidBiomes()::contains);
		return start.hasChildren() && start.getChildren().getFirst() instanceof BuiltPiece piece ? piece : null;
	}

	/** The rock the generator's noise makes there, before anything is carved. */
	static Function<BlockPos, BlockState> noise(ServerWorld world, NoiseConfig noise) {
		Map<Long, VerticalBlockSample> columns = new HashMap<>();
		return p -> columns.computeIfAbsent(ChunkPos.toLong(p.getX(), p.getZ()), k -> world.getChunkManager().getChunkGenerator().getColumnSample(p.getX(), p.getZ(), world, noise)).getState(p.getY());
	}

	static void run(ServerWorld world, BlockPos spot, BiConsumer<Boolean, String> check) {
		skin(world, spot.withY(290), check); // over the rigs
		sites(world, check);
	}

	/** One hung in the sky, with a little water and lava against it: the skin closes it in, unevenly, and leaves the chamber alone. */
	private static void skin(ServerWorld world, BlockPos sky, BiConsumer<Boolean, String> check) {
		BuiltPiece piece = new BuiltPiece(BuiltStructure.Kind.SEALED_CHAMBER, sky, BlockRotation.CLOCKWISE_90, 42);
		BlockBox room = piece.room(), all = room.expand(ChamberRock.SKIN + 1);
		piece.build(world, all);
		world.setBlockState(new BlockPos(sky.getX(), room.getMinY() - 1, sky.getZ()), Blocks.LAVA.getDefaultState(), Block.FORCE_STATE);
		world.setBlockState(new BlockPos(sky.getX(), room.getMaxY() + 1, sky.getZ()), Blocks.WATER.getDefaultState(), Block.FORCE_STATE);
		check.accept(touch(room, world::getBlockState).open() == 1, "a chamber in the sky is all in the open");
		ChamberRock.cover(world, all, room, 42);
		check.accept(touch(room, world::getBlockState).open() == 0, "the skin of rock closes it in, lava and water too");
		int thin = 0, thick = 0, far = 0;
		for (BlockPos p : BlockPos.iterate(all.getMinX(), sky.getY() + 4, sky.getZ(), all.getMaxX(), sky.getY() + 4, sky.getZ())) if (!room.contains(p) && !world.getBlockState(p).isAir()) far++;
		for (BlockPos p : BlockPos.iterate(room.getMinX(), room.getMaxY() + 3, room.getMinZ(), room.getMaxX(), room.getMaxY() + 3, room.getMaxZ())) if (world.getBlockState(p).isAir()) thin++; else thick++;
		check.accept(far >= 2 && far <= 2 * ChamberRock.SKIN && thin > 0 && thick > 0, "it is one to three blocks thick, uneven: " + far + ", " + thin + ", " + thick);
		boolean whole = ChamberLayout.blocks(42).entrySet().stream().allMatch(e -> world.getBlockState(piece.toWorld(e.getKey())).isOf(e.getValue().getBlock()));
		check.accept(whole, "and the chamber is as it was");
		for (BlockPos p : BlockPos.iterate(all.getMinX(), all.getMinY(), all.getMinZ(), all.getMaxX(), all.getMaxY(), all.getMaxZ())) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	/** Where this world and another seed would put them, by the generator's own rules and against its own noise; makes no chunks. */
	private static void sites(ServerWorld world, BiConsumer<Boolean, String> check) {
		if (!(world.getChunkManager().getChunkGenerator() instanceof NoiseChunkGenerator generator)) return;
		long start = System.nanoTime();
		var chamber = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(RegistryKey.of(RegistryKeys.STRUCTURE, Paratech.id("sealed_chamber")));
		var placement = (RandomSpreadStructurePlacement) world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET).get(Paratech.id("sealed_chambers")).placement();
		Touch sum = new Touch(0, 0, 0, 0);
		double worst = 0;
		int found = 0, cells = 0;
		for (long seed : new long[]{world.getSeed(), world.getSeed() + 1}) {
			NoiseConfig noise = NoiseConfig.create(generator.getSettings().value(), world.getRegistryManager().getOrThrow(RegistryKeys.NOISE_PARAMETERS), seed);
			for (int i = 0, here = 0; i < 900 && here < SITES; i++) {
				cells++;
				BuiltPiece piece = planned(world, chamber, noise, seed, placement.getStartChunk(seed, i % 30 * placement.getSpacing(), i / 30 * placement.getSpacing()));
				if (piece == null) continue;
				here++;
				found++;
				Touch touch = touch(piece.room(), noise(world, noise));
				sum = sum.and(touch);
				worst = Math.max(worst, touch.open());
			}
		}
		check.accept(found == 2 * SITES, "there are places for sealed chambers, found " + found + " in " + cells);
		check.accept(sum.open() < 0.03 && worst < 0.15, "they are set into the rock: " + sum + ", the worst " + worst);
		Paratech.LOGGER.info("{} sealed chambers planned in {} cells: {}, {} of their outside open, {} the worst ({} ms)", found, cells, sum, sum.open(), worst, (System.nanoTime() - start) / 1_000_000);
	}

	/** The generated one: nothing outside it is open, and it is where the rules say, which is also where the finder looks. */
	static void generated(ServerWorld world, BuiltPiece piece, BiConsumer<Boolean, String> check) {
		Touch touch = touch(piece.room(), world::getBlockState);
		check.accept(touch.open() < 0.01, "rock all round the nearest chamber: " + touch);
		var chamber = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(RegistryKey.of(RegistryKeys.STRUCTURE, Paratech.id("sealed_chamber")));
		BuiltPiece planned = planned(world, chamber, world.getChunkManager().getNoiseConfig(), world.getSeed(), new ChunkPos(piece.origin()));
		check.accept(planned != null && planned.origin().equals(piece.origin()), "it is where the rules put it");
	}

	private ChamberChecks() {}
}
