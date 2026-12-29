package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.memetic.GlyphExperimentBlock;
import org.devines.paratech.memetic.GlyphExperimentBlockEntity;
import org.devines.paratech.world.GlyphFeature;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The self test's part for the glyph experiment. */
final class GlyphExperimentSelftest {
	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		Rig r = rig.apply("glyph_experiment", 0);
		ItemStack made = r.be(4, -1, 0, ReconstitutionTableBlockEntity.class).preview();
		check.accept(made.isOf(ModBlocks.GLYPH_EXPERIMENT.asItem()), "the glyph experiment's recipe needs no data, got " + made);
		FakePlayer player = new MemeticSelftest.Patient(world);
		check.accept(!r.be(4, 1, 0, GlyphExperimentBlockEntity.class).running(), "it does nothing by itself");
		// over spawn, where there are caves and chunks
		BlockPos at = world.getSpawnPos().withY(245);
		world.setBlockState(at, ModBlocks.GLYPH_EXPERIMENT.getDefaultState());
		GlyphExperimentBlockEntity machine = (GlyphExperimentBlockEntity) world.getBlockEntity(at);
		// the chunks round it that are loaded, and what is in them already
		List<ChunkPos> reach = GlyphExperimentBlockEntity.chunks(new ChunkPos(machine.getPos()));
		check.accept(reach.size() > 150 && reach.getFirst().equals(new ChunkPos(machine.getPos())), "a large circle of chunks, " + reach.size());
		for (ChunkPos c : reach.subList(0, 45)) world.getChunk(c.x, c.z);
		Set<BlockPos> before = new HashSet<>(glyphs(world, reach));
		int loaded = world.getChunkManager().getLoadedChunkCount();

		player.experienceLevel = Tuning.EXPERIMENT_LEVELS - 1;
		GlyphExperimentBlock.use(world, machine, player);
		check.accept(!machine.running() && player.experienceLevel == 9, "nine levels aren't enough");
		player.experienceLevel = 12;
		GlyphExperimentBlock.use(world, machine, player);
		check.accept(machine.running() && player.experienceLevel == 2 && lit(world, at), "it takes ten, and lights up");
		player.experienceLevel = 12;
		GlyphExperimentBlock.use(world, machine, player);
		check.accept(player.experienceLevel == 12, "not twice at once");
		for (int i = 0; i < 10; i++) machine.serverTick(world);
		GlyphExperimentBlockEntity back = new GlyphExperimentBlockEntity(machine.getPos(), machine.getCachedState());
		back.read(machine.createNbt(world.getRegistryManager()), world.getRegistryManager());
		check.accept(back.running() && back.percent() == machine.percent() && back.made() == machine.made() && machine.percent() > 0, "it goes on after a restart");
		int ticks = 10;
		while (machine.running() && ticks < 9_999) { machine.serverTick(world); ticks++; }
		check.accept(ticks <= reach.size() + 25 * Tuning.EXPERIMENT_PATIENCE && !machine.running() && !lit(world, at), "it ends, chunks there or not, after " + ticks + " ticks");
		check.accept(world.getChunkManager().getLoadedChunkCount() == loaded, "and loads no chunk");

		int count = 0, e = 0, low = 0;
		boolean walls = true, deep = true;
		int middle = (world.getBottomY() + Tuning.EXPERIMENT_TOP) / 2;
		for (BlockPos p : glyphs(world, reach)) {
			if (before.contains(p)) continue;
			BlockState state = world.getBlockState(p);
			count++;
			if (((GlyphBlock) state.getBlock()).hazard.hazardClass == 'E') e++;
			if (p.getY() < middle) low++;
			walls &= GlyphFeature.wall(world.getBlockState(p.offset(state.get(GlyphBlock.FACING).getOpposite())));
			deep &= p.getY() < 63;
			world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		Paratech.LOGGER.info("glyph experiment: {} glyphs, {} of class E, {} of them low, in {} ticks", count, e, low, ticks);
		check.accept(count == machine.made() && e == machine.classE() && count > 10, "it makes glyphs, " + count + " of " + machine.made());
		check.accept(walls && deep, "only on stone and deepslate, and below y 63");
		check.accept(e < count / 2, "few of them class E, " + e + " of " + count);

		int bottom = world.getBottomY();
		check.accept(GlyphFeature.chance(bottom, bottom, 63) > 5 * GlyphFeature.chance(62, bottom, 63), "ever more of them deeper down");
		player.getAbilities().creativeMode = true;
		player.experienceLevel = 0;
		GlyphExperimentBlock.use(world, machine, player);
		check.accept(machine.running() && player.experienceLevel == 0, "it can be used again, and for nothing in creative");
		player.getAbilities().creativeMode = false;
		world.setBlockState(at, Blocks.AIR.getDefaultState());
	}

	private static boolean lit(ServerWorld world, BlockPos at) { return world.getBlockState(at).get(GlyphExperimentBlock.LIT); }

	private static List<BlockPos> glyphs(ServerWorld world, List<ChunkPos> chunks) {
		return chunks.stream().flatMap(c -> GlyphBlock.near(world, c.getCenterAtY(0).toCenterPos(), 1).stream()).distinct().toList();
	}

	private GlyphExperimentSelftest() {}
}
