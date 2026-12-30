package org.devines.paratech.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.block.Block;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.thaumaturgy.OrangeMote;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperiment2BlockEntity;

/** The parts of /paratech for the second thaumaturgy experiment. They need no player, so the server's console can use them too. */
final class BlastCommands {
	/** /paratech blast [seconds]: an experiment three blocks ahead that is already counting down, from 5 by default. */
	static LiteralArgumentBuilder<ServerCommandSource> blast() {
		return CommandManager.literal("blast").executes(c -> blast(c, 5))
			.then(CommandManager.argument("seconds", IntegerArgumentType.integer(1, 30)).executes(c -> blast(c, IntegerArgumentType.getInteger(c, "seconds"))));
	}

	private static int blast(CommandContext<ServerCommandSource> c, int seconds) {
		ServerWorld world = c.getSource().getWorld();
		BlockPos at = rig(c).at(3, 0, 0);
		if (!world.isPosLoaded(at) || world.isOutOfHeightLimit(at)) return 0;
		world.setBlockState(at, ModBlocks.THAUMATURGY_EXPERIMENT_2.getDefaultState());
		((ThaumaturgyExperiment2BlockEntity) world.getBlockEntity(at)).start(seconds * 20);
		c.getSource().sendFeedback(() -> Text.translatable("command.paratech.blast", at.getX(), at.getY(), at.getZ(), seconds), false);
		return 1;
	}

	/** /paratech residue: just what a blast leaves, over a floor ahead: a bank of each cloud, and one by itself. */
	static LiteralArgumentBuilder<ServerCommandSource> residue() {
		return CommandManager.literal("residue").executes(c -> {
			Rig rig = rig(c);
			rig.clear(2, 8, -4, 4, 5);
			for (int[] at : new int[][]{{4, 2, 1}, {5, 2, 1}, {5, 3, 1}, {5, 3, 2}, {6, 3, 1}, {7, 1, 0}}) {
				rig.world.setBlockState(rig.at(at[0], -at[1], at[2]), ModBlocks.GLITCHED_RESIDUE.getDefaultState(), Block.NOTIFY_LISTENERS);
				rig.world.setBlockState(rig.at(at[0], at[1], at[2]), ModBlocks.THAUMIC_RESIDUE.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
			OrangeMote.spawn(rig.world, rig.at(7, 0, 2));
			c.getSource().sendFeedback(() -> Text.translatable("command.paratech.residue"), false);
			return 1;
		});
	}

	private static Rig rig(CommandContext<ServerCommandSource> c) { return new Rig(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()), Direction.fromHorizontalDegrees(c.getSource().getRotation().y)); }

	private BlastCommands() {}
}
