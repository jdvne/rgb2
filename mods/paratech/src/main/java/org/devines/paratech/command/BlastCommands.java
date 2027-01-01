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
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;
import org.devines.paratech.thaumaturgy.Motes;
import org.devines.paratech.thaumaturgy.OrangeMote;
import org.devines.paratech.thaumaturgy.ResidueBlock;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperiment2BlockEntity;

/** The parts of /paratech for the second thaumaturgy experiment. They need no player, so the server's console can use them too. */
final class BlastCommands {
	private static final int FADE_RANGE = 64;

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
		}).then(CommandManager.literal("fade").executes(c -> fade(c, 10)).then(CommandManager.argument("minutes", IntegerArgumentType.integer(0, 120)).executes(c -> fade(c, IntegerArgumentType.getInteger(c, "minutes")))));
	}

	/** /paratech residue fade [minutes]: ends the hour of every mote within 64 blocks, and does to the clouds in that range what so many minutes (10 by default) would. */
	private static int fade(CommandContext<ServerCommandSource> c, int minutes) {
		ServerWorld world = c.getSource().getWorld();
		BlockPos at = BlockPos.ofFloored(c.getSource().getPosition());
		for (OrangeMote mote : world.getEntitiesByType(ModBlocks.ORANGE_MOTE, new Box(at).expand(FADE_RANGE), m -> true)) mote.discard();
		int[] n = fade(world, at, FADE_RANGE, minutes);
		c.getSource().sendFeedback(() -> Text.translatable("command.paratech.residue.fade", n[0], n[0] + n[1], minutes), false);
		return 1;
	}

	/** Returns how many went and how many are left. At the game's usual speed a block gets 3 random ticks in every 4096. */
	static int[] fade(ServerWorld world, BlockPos at, int range, int minutes) {
		double goes = 1 - Math.pow(1 - 1.0 / Tuning.RESIDUE_FADE, minutes * 1_200 * 3 / 4096.0);
		int[] n = new int[2];
		for (ChunkSectionPos p : ChunkSectionPos.stream(ChunkSectionPos.from(at), (range >> 4) + 1).toList()) {
			WorldChunk chunk = world.getChunkManager().getWorldChunk(p.getX(), p.getZ());
			if (chunk == null || world.isOutOfHeightLimit(p.getMinY()) || !chunk.getSection(chunk.sectionCoordToIndex(p.getY())).hasAny(s -> s.getBlock() instanceof ResidueBlock)) continue;
			for (BlockPos pos : BlockPos.iterate(p.getMinPos(), p.getMinPos().add(15, 15, 15))) if (chunk.getBlockState(pos).getBlock() instanceof ResidueBlock && !Motes.near(world, pos)) {
				boolean gone = world.getRandom().nextDouble() < goes;
				if (gone) ResidueBlock.fade(world, pos);
				n[gone ? 0 : 1]++;
			}
		}
		return n;
	}

	private static Rig rig(CommandContext<ServerCommandSource> c) { return new Rig(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()), Direction.fromHorizontalDegrees(c.getSource().getRotation().y)); }

	private BlastCommands() {}
}
