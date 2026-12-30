package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlock;
import org.devines.paratech.machine.ProcessingExperimentBlock.Stage;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.machine.SpawnerGeneratorBlock;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** The blocks one can see into ({@link ModBlocks#OPENWORK}): all of them side by side, and the check that they are still solid blocks to everything but light. */
final class ModelChecks {
	/** In front, those that always look alike; behind them and one up, those with states: idle on the left of each pair, at work on the right. */
	private static final List<Block> STEADY = List.of(ModBlocks.ITEM_BRIDGE, ModBlocks.POWER_BRIDGE, ModBlocks.PERPETUAL_MOTION_GENERATOR_1, ModBlocks.PERPETUAL_MOTION_GENERATOR_2, ModBlocks.PERPETUAL_MOTION_GENERATOR_3,
		ModBlocks.PERPETUAL_MOTION_GENERATOR_4, ModBlocks.PERPETUAL_MOTION_GENERATOR_5, ModBlocks.PERPETUAL_MOTION_GENERATOR_6, ModBlocks.ELECTRONUM_BATTERY_BANK, ModBlocks.CREATIVE_GENERATOR,
		ModBlocks.GATEWAY_EXPERIMENT, ModBlocks.RECONSTITUTION_TABLE, ModBlocks.RECONSTITUTION_MACHINE);
	private static final List<Block> LIT = List.of(ModBlocks.THAUMATURGY_EXPERIMENT, ModBlocks.THAUMATURGY_EXPERIMENT_2, ModBlocks.GLYPH_EXPERIMENT);
	private static final int FRONT = 4, BACK = 7, PROCESSING = 3, SPAWNER = 11;

	static List<ItemStack> rig(Rig rig) {
		rig.clear(1, 9, -14, 14, 5);
		rig.fill(BACK, BACK, -12, 14, 0, 0, Blocks.SMOOTH_STONE);
		for (int i = 0; i < STEADY.size(); i++) rig.set(FRONT, 2 * i + 1 - STEADY.size(), 0, STEADY.get(i));
		rig.set(BACK, -11, 1, ModBlocks.SPAWNER_GENERATOR);
		for (int i = 0; i < LIT.size(); i++) for (boolean on : new boolean[]{false, true}) rig.set(BACK, 4 * i - 9 + (on ? 2 : 0), 1, LIT.get(i).getDefaultState().with(Properties.LIT, on));
		NbtCompound calm = new NbtCompound(); // it is lit for show: no being comes for years
		calm.putInt("Wait", Integer.MAX_VALUE);
		rig.world.getBlockEntity(rig.at(BACK, -7, 1)).read(calm, rig.world.getRegistryManager());
		for (Stage stage : Stage.values()) {   // power for two of them out of the shelf; the one at work has cogs for three and a half minutes
			int r = PROCESSING + 2 * stage.ordinal();
			if (stage == Stage.WORKING || stage == Stage.SOURCE) rig.set(BACK, r, 0, ModBlocks.CREATIVE_GENERATOR);
			rig.set(BACK, r, 1, ModBlocks.PROCESSING_EXPERIMENT.getDefaultState().with(ProcessingExperimentBlock.STAGE, stage));
			ProcessingExperimentBlockEntity be = rig.be(BACK, r, 1, ProcessingExperimentBlockEntity.class);
			if (stage == Stage.DORMANT || stage == Stage.SOURCE) be.setProcessed(Processed.ALL);
			if (stage == Stage.WORKING) {
				ItemStack[] cogs = {new ItemStack(ModItems.IRON_COG, 64), new ItemStack(ModItems.IRON_COG, 36), new ItemStack(ModItems.CARBON_STEEL_COG, 10), new ItemStack(ModItems.SCRANTONUM_COG)};
				for (int i = 0; i < cogs.length; i++) be.setStack(i, cogs[i]);
			}
		}
		rig.set(BACK, SPAWNER + 2, 0, Blocks.SPAWNER); // an empty one, so nothing comes out of it
		for (int i = 0; i < 3; i++) rig.set(BACK, SPAWNER + i, 1, ModBlocks.SPAWNER_GENERATOR);
		return List.of(new ItemStack(ModBlocks.SPAWNER_GENERATOR, 16), new ItemStack(ModItems.ANOMALOUS_DATA_TOOL));
	}

	static void run(Rig r, BiConsumer<Boolean, String> check) {
		Rig.fastForward(r.world, r.at(BACK, 0, 0), 14, 60);
		Set<Block> shown = new HashSet<>();
		for (int side = -14; side <= 14; side++) for (int[] row : new int[][]{{FRONT, 0}, {BACK, 1}}) {
			BlockPos at = r.at(row[0], side, row[1]);
			BlockState s = r.world.getBlockState(at);
			if (!ModBlocks.OPENWORK.contains(s.getBlock())) continue;
			shown.add(s.getBlock());
			// drawn wrong, or dark inside, if not
			check.accept(!s.isOpaque() && !s.isOpaqueFullCube() && s.getOpacity() < 15, s + " lets light and sight through, so what is behind it is drawn");
			if (s.isOf(ModBlocks.GATEWAY_EXPERIMENT)) continue; // half a block, as ever
			boolean firm = s.isSolidBlock(r.world, at) && s.shouldSuffocate(r.world, at);
			for (Direction d : Direction.values()) firm &= s.isSideSolidFullSquare(r.world, at, d);
			check.accept(firm, s + " is still a solid block: it passes on redstone, holds a torch on each side, and nothing fits in it");
		}
		check.accept(shown.size() == ModBlocks.OPENWORK.size(), "the models rig shows all " + ModBlocks.OPENWORK.size() + " of them, got " + shown.size());
		for (int i = 0; i < LIT.size(); i++) check.accept(!r.get(BACK, 4 * i - 9, 1).get(Properties.LIT) && r.get(BACK, 4 * i - 7, 1).get(Properties.LIT), LIT.get(i) + " is there idle and at work, and stays so");
		for (Stage stage : Stage.values()) {
			BlockState s = r.get(BACK, PROCESSING + 2 * stage.ordinal(), 1);
			check.accept(s.get(ProcessingExperimentBlock.STAGE) == stage, "a processing experiment stays " + stage.asString() + ", got " + s);
		}
		BlockState middle = r.get(BACK, SPAWNER + 1, 1);
		check.accept(middle.get(SpawnerGeneratorBlock.ACTIVE) && !r.get(BACK, -11, 1).get(SpawnerGeneratorBlock.ACTIVE), "the spawner generators on the right work, the one on the left doesn't");
	}

	private ModelChecks() {}
}
