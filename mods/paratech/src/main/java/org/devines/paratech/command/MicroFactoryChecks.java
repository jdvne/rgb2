package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.gen.chunk.placement.RandomSpreadStructurePlacement;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.storage.StorageBlock;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeEnd;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.MicroFactoryLayout;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for what is in a micro-factory: its line at rest, and what a generator on the empty stand does. */
final class MicroFactoryChecks {
	/** {@code piece} has stood for a while already, with everything in it running that can. */
	static void run(Rig r, BuiltPiece piece, BiConsumer<Boolean, String> check) {
		ends(check);
		rest(r, piece, check);
		started(r, piece, check);
		stock(check);
		var set = r.world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE_SET);
		RandomSpreadStructurePlacement ours = (RandomSpreadStructurePlacement) set.get(Paratech.id("micro_factories")).placement(), village = (RandomSpreadStructurePlacement) set.get(net.minecraft.util.Identifier.ofVanilla("villages")).placement();
		check.accept(ours.getSpacing() == village.getSpacing() && ours.getSeparation() == village.getSeparation(), "micro-factories are as far apart as villages");
	}

	/** Tubes take from containers and out of machines, at just one end each, and every machine has one tube in and one out. */
	private static void ends(BiConsumer<Boolean, String> check) {
		int stock = 0;
		for (BlockPos p : BlockPos.iterate(-MicroFactoryLayout.WIDE, 0, 0, MicroFactoryLayout.WIDE, MicroFactoryLayout.ROOF, MicroFactoryLayout.Z1)) {
			BlockState tube = MicroFactoryLayout.at(p, BlockRotation.NONE);
			if (!(tube.getBlock() instanceof TubeBlock)) continue;
			for (Direction d : Direction.values()) if (MicroFactoryLayout.at(p.offset(d), BlockRotation.NONE).getBlock() instanceof StorageBlock) {
				stock++;
				check.accept(tube.get(TubeBlock.ENDS.get(d)) == TubeEnd.EXTRACT, "the tube at " + p.toShortString() + " takes from its container");
			}
		}
		check.accept(stock == 2, "two containers feed the line, got " + stock);
		for (BlockPos machine : List.of(MicroFactoryLayout.INGOTS, MicroFactoryLayout.COGS)) {
			check.accept(end(machine, Direction.UP) == TubeEnd.INSERT && end(machine, Direction.SOUTH) == TubeEnd.EXTRACT, "the machine at " + machine.toShortString() + " is fed from the stock and emptied toward the next step");
		}
		check.accept(end(MicroFactoryLayout.COGS, Direction.NORTH) == TubeEnd.INSERT && end(MicroFactoryLayout.EXPERIMENT, Direction.NORTH) == TubeEnd.INSERT, "each step's tube goes into the next");
	}

	/** What the tube on that side of a machine does to it. */
	private static TubeEnd end(BlockPos machine, Direction side) {
		BlockState tube = MicroFactoryLayout.at(machine.offset(side), BlockRotation.NONE);
		return tube.getBlock() instanceof TubeBlock ? tube.get(TubeBlock.ENDS.get(side.getOpposite())) : TubeEnd.NONE;
	}

	private static List<MachineBlockEntity> machines(Rig r, BuiltPiece piece) {
		List<MachineBlockEntity> out = new ArrayList<>();
		for (BlockPos p : List.of(MicroFactoryLayout.INGOTS, MicroFactoryLayout.COGS, MicroFactoryLayout.EXPERIMENT, MicroFactoryLayout.BANK)) out.add((MachineBlockEntity) r.world.getBlockEntity(piece.toWorld(p)));
		return out;
	}

	/** Everything in it, as text: where items are and how many. */
	private static String inventory(Rig r, BuiltPiece piece) {
		StringBuilder all = new StringBuilder();
		for (MachineBlockEntity m : machines(r, piece)) for (int i = 0; i < m.size(); i++) all.append(m.getStack(i)).append(',');
		for (BlockPos p : List.of(MicroFactoryLayout.NUGGETS, MicroFactoryLayout.CATALOG)) for (var e : ((StorageBlockEntity) r.world.getBlockEntity(piece.toWorld(p))).entries) all.append(e.amount).append(e.variant).append(',');
		return all.toString();
	}

	private static void run(Rig r, BuiltPiece piece, int ticks) { Rig.fastForward(r.world, piece.toWorld(new BlockPos(0, 2, 8)), 9, ticks); }

	private static void rest(Rig r, BuiltPiece piece, BiConsumer<Boolean, String> check) {
		Rigs.microFactory(r, piece.origin(), 0); // afresh
		String before = inventory(r, piece);
		run(r, piece, 400);
		check.accept(inventory(r, piece).equals(before), "nothing moves in a micro-factory when it is found");
		for (MachineBlockEntity m : machines(r, piece)) check.accept(m.getEnergy() == 0, m.getCachedState().getBlock() + " holds no power");
		CrafterBlockEntity ingots = (CrafterBlockEntity) machines(r, piece).get(0), cogs = (CrafterBlockEntity) machines(r, piece).get(1);
		check.accept(ingots.result().isOf(Items.IRON_INGOT) && cogs.result().isOf(ModItems.IRON_COG), "its machines are set to make ingots and cogs, got " + ingots.result() + " and " + cogs.result());
		check.accept(r.world.getBlockState(piece.toWorld(MicroFactoryLayout.GENERATOR)).isAir() && !r.world.getBlockState(piece.toWorld(MicroFactoryLayout.GENERATOR.down())).isAir(), "the stand for its generator is empty");
	}

	/** A generator on the empty stand: every machine and the bank gets power, through the wire alone, and cogs reach the experiment. */
	private static void started(Rig r, BuiltPiece piece, BiConsumer<Boolean, String> check) {
		BlockPos spot = piece.toWorld(MicroFactoryLayout.GENERATOR);
		ProcessingExperimentBlockEntity experiment = (ProcessingExperimentBlockEntity) machines(r, piece).get(2);
		int iron = experiment.processed().iron();
		r.world.setBlockState(spot, ModBlocks.PERPETUAL_MOTION_GENERATOR_4.getDefaultState(), Block.NOTIFY_ALL);
		run(r, piece, 1_200);
		check.accept(experiment.processed().iron() > iron, "with a generator on the stand the line makes cogs and the experiment takes them, got " + experiment.processed());
		r.world.setBlockState(spot, ModBlocks.CREATIVE_GENERATOR.getDefaultState(), Block.NOTIFY_ALL);
		run(r, piece, 40);
		for (MachineBlockEntity m : machines(r, piece)) check.accept(m.getEnergy() >= m.getMaxEnergy() - Rf.CRAFTER_PER_TICK, "a strong one fills " + m.getCachedState().getBlock() + ", got " + m.getEnergy());
		// the bank alone keeps it going
		r.world.setBlockState(spot, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
		for (MachineBlockEntity m : machines(r, piece)) if (m.role() == MachineBlockEntity.Role.SINK) m.setEnergy(0);
		run(r, piece, 21);
		for (MachineBlockEntity m : machines(r, piece)) check.accept(m.getEnergy() > 0, "the bank powers " + m.getCachedState().getBlock());
		Rigs.microFactory(r, piece.origin(), 0);
	}

	private static void stock(BiConsumer<Boolean, String> check) {
		int seeds = 4_000, scrantonum = 0;
		for (int seed = 0; seed < seeds; seed++) for (var s : MicroFactoryLayout.contents(MicroFactoryLayout.CATALOG, seed)) {
			if (s.item() == ModItems.SCRANTONUM_INGOT) { scrantonum++; check.accept(s.count() == 1, "one scrantonum ingot at most"); }
			check.accept(s.item() != Items.IRON_INGOT, "nothing in a catalog that its tube would take away");
		}
		check.accept(Math.abs(scrantonum / (double) seeds - Tuning.FACTORY_SCRANTONUM_CHANCE) < 0.03, "a scrantonum ingot is rare, got " + scrantonum + " of " + seeds);
	}

	private MicroFactoryChecks() {}
}
