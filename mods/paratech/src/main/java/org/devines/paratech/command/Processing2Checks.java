package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.Mekhanite;
import org.devines.paratech.machine.ProcessingExperiment2Block;
import org.devines.paratech.machine.ProcessingExperiment2Block.Stage;
import org.devines.paratech.machine.ProcessingExperiment2Block.Used;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity.Result;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity.Shown;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity.Status;
import org.devines.paratech.machine.ProcessingStructure;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The part of {@link Selftest} for Processing Experiment 2: building it, and what it makes. */
final class Processing2Checks {
	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		answers(check);
		building(rig.apply("processing_2", 0), check);
		Mekhanite mekhanite = Mekhanite.of(world.getServer());
		int made = mekhanite.made();
		try { working(rig.apply("processing_2_built", 0), mekhanite, check); } finally { mekhanite.setMade(made); } // the world this runs in goes on as it was
	}

	/** Which block is the right one: a pure function of the seed and the number made, never the same twice running, and any of them in time. */
	private static void answers(BiConsumer<Boolean, String> check) {
		int size = Mekhanite.POOL.size();
		check.accept(size == 15 && new HashSet<>(Mekhanite.POOL).size() == 15, "fifteen blocks can be the right one");
		Set<Integer> first = new HashSet<>();
		int bad = 0;
		for (long seed = 0; seed < 500; seed++) {
			Set<Integer> seen = new HashSet<>();
			int before = -1;
			for (int made = 0; made < 150; made++) {
				int now = Mekhanite.answer(seed, made);
				if (now == before || now < 0 || now >= size || now != Mekhanite.answer(seed, made)) bad++;
				if (made == 0) first.add(now);
				seen.add(before = now);
			}
			if (seen.size() < size) bad++;
		}
		check.accept(bad == 0 && first.size() == size, "the right block follows from the seed, changes every time, and is each of them in time: " + bad + " wrong, " + first.size() + " to begin with");
		check.accept(Mekhanite.place(Blocks.WAXED_OXIDIZED_COPPER.getDefaultState()) == Mekhanite.place(Blocks.COPPER_BLOCK.getDefaultState()) && Mekhanite.place(Blocks.RAW_IRON_BLOCK.getDefaultState()) == -1, "a Block of Copper is one however weathered");
	}

	private static Stage stage(Rig r) { return r.get(4, 0, 0).get(ProcessingExperiment2Block.STAGE); }

	private static void building(Rig r, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		BlockPos at = r.at(4, 0, 0);
		FakePlayer player = FakePlayer.get(world);
		ProcessingExperiment2BlockEntity be = r.be(4, 0, 0, ProcessingExperiment2BlockEntity.class);
		check.accept(ProcessingExperiment2Block.use(world, at, player) == Used.BLUEPRINT && ProcessingExperiment2Block.use(world, at, player) == Used.WRONG && ProcessingExperiment2Block.use(world, at, player) == Used.BLUEPRINT,
			"on its own, it shows the blueprint, then says what is wrong, and so on");
		check.accept(!be.accepts(false) && !be.hungry(), "on its own it takes no power");
		for (Direction door : Direction.Type.HORIZONTAL) {
			List<ProcessingStructure.Spot> spots = ProcessingStructure.spots(door);
			check.accept(spots.size() == 25 && count(spots, ProcessingStructure.Part.CUT_COPPER) == 20 && count(spots, ProcessingStructure.Part.FRAME) == 4 && count(spots, ProcessingStructure.Part.TRAPDOOR) == 1, "20 cut copper, 4 frames and a trapdoor");
			Rigs.processing2(world, at, door);
			Used used = ProcessingExperiment2Block.use(world, at, player);
			check.accept(used == Used.FORMED && stage(r) == Stage.FORMED && r.get(4, 0, 0).get(ProcessingExperiment2Block.DOOR) == door, "with the trapdoor " + door.asString() + " it is built, got " + used);
			check.accept(r.be(4, 0, 0, ProcessingExperiment2BlockEntity.class).accepts(true), "then it takes power");
			for (ProcessingStructure.Spot s : spots) {
				BlockPos p = at.add(s.offset());
				BlockState was = world.getBlockState(p);
				world.setBlockState(p, Blocks.AIR.getDefaultState());
				Rig.fastForward(world, at, 2, 1);
				boolean fell = stage(r) == Stage.LOOSE && ProcessingStructure.mistakes(world, at, door) == 1;
				world.setBlockState(p, was);
				ProcessingExperiment2Block.form(world, at, door);
				Rig.fastForward(world, at, 2, 1);
				check.accept(fell && stage(r) == Stage.FORMED, "it stops without the " + s.part() + " at " + s.offset() + ", and nothing else goes");
			}
		}
		// weathered and waxed copper does as well, other things don't
		Direction door = r.forward.getOpposite();
		Rigs.processing2(world, at, door);
		BlockPos corner = at.add(1, 0, 1), way = at.up().offset(door);
		world.setBlockState(corner, Blocks.WAXED_WEATHERED_CUT_COPPER.getDefaultState());
		world.setBlockState(way, Blocks.OXIDIZED_COPPER_TRAPDOOR.getDefaultState());
		check.accept(ProcessingStructure.mistakes(world, at, door) == 0, "weathered and waxed copper fits");
		for (Block b : new Block[]{Blocks.COPPER_BLOCK, Blocks.CUT_COPPER_SLAB, Blocks.CUT_COPPER_STAIRS, ModBlocks.IRON_GEARBOX_FRAME}) {
			world.setBlockState(corner, b.getDefaultState());
			check.accept(ProcessingStructure.mistakes(world, at, door) == 1, b + " doesn't");
		}
	}

	private static int count(List<ProcessingStructure.Spot> spots, ProcessingStructure.Part part) { return (int) spots.stream().filter(s -> s.part() == part).count(); }

	/** Put a block in, with this much power, and wait for twice the time it takes. */
	private static BlockState put(Rig r, ProcessingExperiment2BlockEntity be, BlockState in, int energy) {
		be.setEnergy(0);
		r.world.setBlockState(r.at(4, 0, 1), Blocks.AIR.getDefaultState());
		Rig.fastForward(r.world, r.at(4, 0, 0), 2, 1);
		be.setEnergy(energy);
		r.world.setBlockState(r.at(4, 0, 1), in);
		Rig.fastForward(r.world, r.at(4, 0, 0), 2, 2 * Rf.PROCESSING_2_TICKS);
		return r.get(4, 0, 1);
	}

	/** What players' games are told: little, seldom, and what came out only once it has. */
	private static void shown(Rig r, ProcessingExperiment2BlockEntity be, Mekhanite mekhanite, BiConsumer<Boolean, String> check) {
		put(r, be, Blocks.AIR.getDefaultState(), 0);
		int sent = 0;
		Shown last = be.shown();
		for (int i = 1; i <= 400; i++) {
			be.setEnergy(Rf.PROCESSING_2_COST / 400 * i);
			Rig.fastForward(r.world, r.at(4, 0, 0), 2, 1);
			if (!be.shown().equals(last)) sent++;
			last = be.shown();
		}
		check.accept(sent == ProcessingExperiment2BlockEntity.FILL_STEPS && last.fill() == ProcessingExperiment2BlockEntity.FILL_STEPS && last.began() == -1, "filling up is sent in " + ProcessingExperiment2BlockEntity.FILL_STEPS + " steps, got " + sent + " and " + last);

		Block right = mekhanite.answer(r.world.getServer()), wrong = Mekhanite.POOL.stream().filter(b -> b != right).findFirst().orElseThrow();
		Block[] in = {right, wrong, Blocks.DIRT};
		Result[] out = {Result.MEKHANITE, Result.SCRAP, Result.NOTHING};
		Result before = last.result();
		for (int k = 0; k < in.length; k++) {
			put(r, be, Blocks.AIR.getDefaultState(), 0);
			be.setEnergy(Rf.PROCESSING_2_COST);
			r.world.setBlockState(r.at(4, 0, 1), in[k].getDefaultState());
			Rig.fastForward(r.world, r.at(4, 0, 0), 2, 1); // it sees the block
			sent = 0;
			last = be.shown();
			boolean early = false;
			for (int i = 0; i < 2 * Rf.PROCESSING_2_TICKS; i++) {
				Rig.fastForward(r.world, r.at(4, 0, 0), 2, 1);
				Shown now = be.shown();
				if (!now.equals(last)) sent++;
				if (now.began() >= 0 && now.result() != before) early = true;
				last = now;
			}
			check.accept(sent == 2 && !early && last.equals(new Shown(0, -1, out[k], r.world.getTime())), in[k] + " is sent as begun and as done, and what came out only then, got " + sent + " and " + last);
			before = last.result();
		}
		Set<String> keys = be.toInitialChunkDataNbt(r.world.getRegistryManager()).getKeys();
		check.accept(keys.equals(Set.of("Fill", "Began", "Result", "Finished")), "nothing else is sent, got " + keys);
		ProcessingExperiment2BlockEntity copy = new ProcessingExperiment2BlockEntity(be.getPos(), be.getCachedState());
		copy.read(be.toInitialChunkDataNbt(r.world.getRegistryManager()), r.world.getRegistryManager());
		check.accept(copy.shown().equals(be.shown()), "a player's game reads back what was sent, got " + copy.shown());
	}

	private static void working(Rig r, Mekhanite mekhanite, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		ProcessingExperiment2BlockEntity be = r.be(4, 0, 0, ProcessingExperiment2BlockEntity.class);
		Rig.fastForward(world, r.at(4, 0, 0), 2, 2 * Rf.PROCESSING_2_TICKS);
		check.accept(stage(r) == Stage.CHARGED && be.getEnergy() == Rf.PROCESSING_2_COST && r.get(4, 0, 1).isAir() && be.status() == Status.EMPTY, "powered from below, it fills up and waits for a block, got " + stage(r) + " with " + be.getEnergy());
		r.set(4, 0, -1, Blocks.SMOOTH_STONE); // from here on power is given by hand
		shown(r, be, mekhanite, check);

		for (int round = 0; round < 3; round++) {
			mekhanite.setMade(round);
			Block right = mekhanite.answer(world.getServer());
			for (Block b : Mekhanite.POOL) if (b != right) {
				BlockState out = put(r, be, b.getDefaultState(), Rf.PROCESSING_2_COST);
				check.accept(out.isOf(ModBlocks.ENCODED_SCRAP) && be.getEnergy() == 0 && mekhanite.made() == round, Registries.BLOCK.getId(b) + " becomes scrap for 100,000 RF, got " + out);
			}
			BlockState out = put(r, be, right.getDefaultState(), Rf.PROCESSING_2_COST);
			check.accept(out.isOf(ModBlocks.MEKHANITE_BLOCK) && be.getEnergy() == 0 && mekhanite.made() == round + 1 && mekhanite.answer(world.getServer()) != right, "the right block becomes Mekhanite, and another is right from then on, got " + out);
		}
		be.setEnergy(Rf.PROCESSING_2_COST);
		Rig.fastForward(world, r.at(4, 0, 0), 2, 2 * Rf.PROCESSING_2_TICKS);
		check.accept(r.get(4, 0, 1).isOf(ModBlocks.MEKHANITE_BLOCK) && be.getEnergy() == Rf.PROCESSING_2_COST && be.status() == Status.DONE, "what it made is left alone, got " + r.get(4, 0, 1));
		for (Block b : new Block[]{Blocks.DIRT, Blocks.CHEST, Blocks.TORCH, ModBlocks.ENCODED_SCRAP}) {
			BlockState out = put(r, be, b.getDefaultState(), Rf.PROCESSING_2_COST);
			check.accept(out.isAir() && be.getEnergy() == 0, b + " becomes air, got " + out);
		}
		BlockState out = put(r, be, Blocks.DIRT.getDefaultState(), Rf.PROCESSING_2_COST - 1);
		check.accept(out.isOf(Blocks.DIRT) && be.getEnergy() == Rf.PROCESSING_2_COST - 1 && be.status() == Status.POWER, "99,999 RF is not enough, got " + out);
		for (Block b : new Block[]{Blocks.BEDROCK, Blocks.WATER}) check.accept(put(r, be, b.getDefaultState(), Rf.PROCESSING_2_COST).isOf(b) && be.getEnergy() == Rf.PROCESSING_2_COST, b + " is left alone, for nothing");

		// what holds something waits
		put(r, be, Blocks.CHEST.getDefaultState(), 0);
		r.be(4, 0, 1, ChestBlockEntity.class).setStack(0, new ItemStack(Items.DIAMOND));
		be.setEnergy(Rf.PROCESSING_2_COST);
		Rig.fastForward(world, r.at(4, 0, 0), 2, 2 * Rf.PROCESSING_2_TICKS);
		check.accept(r.be(4, 0, 1, ChestBlockEntity.class).count(Items.DIAMOND) == 1 && be.status() == Status.HOLDS && be.getEnergy() == Rf.PROCESSING_2_COST, "a chest with something in it waits, got " + be.status());
		r.be(4, 0, 1, ChestBlockEntity.class).clear();
		Rig.fastForward(world, r.at(4, 0, 0), 2, 2 * Rf.PROCESSING_2_TICKS);
		check.accept(r.get(4, 0, 1).isAir(), "until it is empty");

		check.accept(AnomalyData.of(ModBlocks.MEKHANITE_BLOCK.getDefaultState()) == AnomalyData.PROCESSING_2 && AnomalyData.PROCESSING_2.covers(AnomalyData.PROCESSING_1) && !AnomalyData.PROCESSING_1.covers(AnomalyData.PROCESSING_2) && AnomalyData.of(ModBlocks.ENCODED_SCRAP.getDefaultState()) == null, "Mekhanite holds T2 Processing data");
		for (Block b : new Block[]{ModBlocks.MEKHANITE_BLOCK, ModBlocks.ENCODED_SCRAP}) {
			var drops = Block.getDroppedStacks(b.getDefaultState(), world, BlockPos.ORIGIN, null, null, new ItemStack(Items.WOODEN_PICKAXE));
			check.accept(drops.size() == 1 && drops.getFirst().isOf(b.asItem()) && new ItemStack(Items.WOODEN_PICKAXE).isSuitableFor(b.getDefaultState()), "any pickaxe gets " + b + ", got " + drops);
		}
	}

	private Processing2Checks() {}
}
