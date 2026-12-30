package org.devines.paratech.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Blocks;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.mob.ModMobs;
import org.devines.paratech.mob.TypeBlueBeing;

import java.util.List;

/** /paratech being, for a Type Blue Being without an experiment, and the rigs for the Thaumaturgy Experiment. */
final class BeingCommands {
	private static final int AHEAD = 8, STILL = 4;
	/** Where the experiment is in both rigs, blocks forward. */
	static final int MIDDLE = 14;

	static LiteralArgumentBuilder<ServerCommandSource> being() {
		return CommandManager.literal("being").executes(c -> put(c, AHEAD, "neutral", false)).then(CommandManager.literal("still").executes(c -> put(c, STILL, "still", true)));
	}

	private static int put(CommandContext<ServerCommandSource> c, int ahead, String message, boolean still) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		Vec3d to = Vec3d.fromPolar(0, player.getYaw()).multiply(ahead);
		BlockPos at = player.getServerWorld().getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, player.getBlockPos().add((int) to.x, 0, (int) to.z));
		TypeBlueBeing b = ModMobs.TYPE_BLUE_BEING.create(player.getServerWorld(), SpawnReason.COMMAND);
		b.refreshPositionAndAngles(at, player.getYaw() + 180, 0);
		b.setBodyYaw(b.getYaw());
		b.setHeadYaw(b.getYaw());
		b.setAiDisabled(still);
		player.getServerWorld().spawnEntity(b);
		c.getSource().sendFeedback(() -> Text.translatable("command.paratech.being." + message, at.getX(), at.getY(), at.getZ()), false);
		return 1;
	}

	/** The recipe near the edge, and an experiment in the middle with a ring on the floor where its ten blocks end; {@code vault}: inside a closed room. */
	static List<ItemStack> rig(Rig rig, boolean vault) {
		rig.clear(1, 27, -12, 12, 7);
		for (int f = 1; f <= 27; f++) for (int r = -12; r <= 12; r++) if (Math.round(Math.hypot(f - MIDDLE, r)) == Tuning.BEING_GUARD) rig.set(f, r, -1, Blocks.LIGHT_BLUE_CONCRETE);
		if (vault) {
			rig.fill(MIDDLE - 4, MIDDLE + 4, -4, 4, 0, 4, Blocks.STONE_BRICKS);
			rig.fill(MIDDLE - 4, MIDDLE + 4, -2, 2, 1, 2, Blocks.GLASS);
			rig.fill(MIDDLE - 3, MIDDLE + 3, -3, 3, 0, 3, Blocks.AIR);
			var door = Blocks.OAK_DOOR.getDefaultState().with(Properties.HORIZONTAL_FACING, rig.forward);
			for (int u = 0; u <= 1; u++) rig.world.setBlockState(rig.at(MIDDLE - 4, 0, u), door.with(Properties.DOUBLE_BLOCK_HALF, u == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
		} else {
			ReconstitutionTableBlockEntity table = (ReconstitutionTableBlockEntity) rig.machine(4, -4, 0, ModBlocks.RECONSTITUTION_TABLE, 0);
			ItemStack u = Rigs.stack(ModItems.BLURITE_INGOT, 1), o = Rigs.stack(Items.OBSIDIAN, 1), jewel = Rigs.stack(ModItems.DIAMOND_JEWEL, 1), books = Rigs.stack(Items.BOOKSHELF, 1);
			List<ItemStack> cells = List.of(u, o, u, o, jewel, o, u, o, u, books, books, books, books);
			for (int i = 0; i < cells.size(); i++) table.setStack(i, cells.get(i).copy());
			table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.THAUMATURGY_1, AnomalyData.MONSTER_1));
		}
		rig.set(MIDDLE, 0, 0, ModBlocks.THAUMATURGY_EXPERIMENT);
		return List.of(Rigs.stack(ModItems.ANOMALOUS_DATA_TOOL, 1), Rigs.stack(ModMobs.TYPE_BLUE_BEING_SPAWN_EGG, 4));
	}

	private BeingCommands() {}
}
