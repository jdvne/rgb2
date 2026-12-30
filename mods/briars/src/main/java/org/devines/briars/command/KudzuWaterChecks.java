package org.devines.briars.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidFillable;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.fluid.Fluids;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.briars.BriarsCommand;
import org.devines.briars.ModBlocks;
import org.devines.briars.block.KudzuBlock;
import org.devines.briars.block.KudzuMatBlock;
import org.devines.briars.world.KudzuPatchFeature;

import java.util.function.BiConsumer;

/** The self-test's part for kudzu and water (issue #63): it never grows into water, and what gets flooded dies. */
public final class KudzuWaterChecks {
	private static final int R = 8;

	public static void run(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		BlockState ground = ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true);
		BlockState flooded = ground.with(Properties.WATERLOGGED, true);

		// spreading, with everything it does on its own random ticks (thickening, runners, climbing) going on beside a pond
		int water = pond(world, origin);
		BlockPos bank = origin.up(2).north();
		for (int dx = -6; dx <= 6; dx += 2) world.setBlockState(bank.add(dx, 0, 0), dx % 4 == 0 ? ground : ModBlocks.DENSE_KUDZU_MAT.getDefaultState(), Block.NOTIFY_LISTENERS);
		KudzuBlock.fastForward(world, origin, R, 60);
		check.accept(count(world, origin, false) > 20, "kudzu beside a pond spreads over the bank, got " + count(world, origin, false));
		check.accept(count(world, origin, true) == 0 && waterIn(world, origin) == water, "kudzu doesn't spread into water, got " + count(world, origin, true)
			+ " under water and " + (water - waterIn(world, origin)) + " water blocks gone");

		// a generated patch
		water = pond(world, origin);
		check.accept(!KudzuPatchFeature.generate(world, origin, world.getRandom()), "a kudzu patch doesn't start on the bottom of a pond");
		KudzuPatchFeature.generate(world, bank, world.getRandom());
		check.accept(count(world, origin, false) >= 10 && count(world, origin, true) == 0 && waterIn(world, origin) == water,
			"a kudzu patch on the bank stays out of the water, got " + count(world, origin, true) + " under water");

		// kudzu that is under water anyway (from before this rule, or a player's bucket) does nothing, then dies and leaves the water
		pond(world, origin);
		BlockPos under = origin.up(); // the pond's top layer, right by the bank
		world.setBlockState(under.down(), Blocks.DIRT.getDefaultState(), Block.NOTIFY_LISTENERS);
		world.setBlockState(under, flooded, Block.NOTIFY_LISTENERS);
		KudzuBlock kudzu = (KudzuBlock) ModBlocks.KUDZU;
		check.accept(!KudzuBlock.thicken(world, under) && world.getBlockState(under).equals(flooded), "kudzu under water doesn't build up into a mat");
		check.accept(kudzu.spread(world, under, world.getRandom(), 40) == 0, "kudzu under water doesn't spread, not even up the bank");
		check.accept(!kudzu.isFertilizable(world, under, flooded), "bone meal doesn't work on kudzu under water");
		check.accept(!KudzuMatBlock.climb(world, under.down(), Direction.NORTH) && world.getBlockState(under).equals(flooded), "a mat sends no kudzu up a wall under water");
		for (int i = 0; i < 100 && world.getBlockState(under).isOf(ModBlocks.KUDZU); i++) world.getBlockState(under).randomTick(world, under, world.getRandom());
		check.accept(world.getBlockState(under).isOf(Blocks.WATER), "kudzu under water dies and leaves the water");

		// water that reaches it washes it away, as it does vines and thin mats
		world.setBlockState(bank, ground, Block.NOTIFY_LISTENERS);
		var flowing = Fluids.WATER.getFlowing(5, false);
		check.accept(((FluidFillable) ModBlocks.KUDZU).canFillWithFluid(null, world, bank, ground, flowing.getFluid())
			&& ((FluidFillable) ModBlocks.KUDZU).tryFillWithFluid(world, bank, ground, flowing) && world.getBlockState(bank).getFluidState().equals(flowing)
			&& !world.getBlockState(bank).isOf(ModBlocks.KUDZU), "flowing water washes kudzu away");
	}

	/** A dirt bank two high over the north half, and a pond two deep over the south half; returns how many blocks of water. */
	private static int pond(ServerWorld world, BlockPos origin) {
		BriarsCommand.clear(world, origin, R + 1);
		BriarsCommand.floor(world, origin, R, Blocks.DIRT);
		for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) for (int y = 0; y < 2; y++) {
			boolean pond = dz >= 0 && dz < R && Math.abs(dx) < R;
			world.setBlockState(origin.add(dx, y, dz), (pond ? Blocks.WATER : Blocks.DIRT).getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		return waterIn(world, origin);
	}

	private static int waterIn(ServerWorld world, BlockPos origin) {
		int n = 0;
		for (BlockPos p : BlockPos.iterate(origin.add(-R, 0, -R), origin.add(R, 4, R))) if (world.getBlockState(p).isOf(Blocks.WATER)) n++;
		return n;
	}

	/** Kudzu and mats, under water or not. */
	private static int count(ServerWorld world, BlockPos origin, boolean flooded) {
		int n = 0;
		for (BlockPos p : BlockPos.iterate(origin.add(-R, 0, -R), origin.add(R, 6, R))) {
			BlockState s = world.getBlockState(p);
			if (KudzuBlock.isKudzu(s) && s.getFluidState().isEmpty() != flooded) n++;
		}
		return n;
	}

	private KudzuWaterChecks() {}
}
