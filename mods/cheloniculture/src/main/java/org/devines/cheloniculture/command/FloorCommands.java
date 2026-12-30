package org.devines.cheloniculture.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.automation.FloorFilling;
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.automation.NurseryBlock;
import org.devines.cheloniculture.automation.NurseryRealm;

/**
 * Playtest helpers for nursery floors: {@code /cheloniculture floors row|empty|full|old}. Each builds 3 blocks ahead and
 * gives what the test needs.
 */
final class FloorCommands {
	static LiteralArgumentBuilder<ServerCommandSource> node() {
		return CommandManager.literal("floors")
			.then(CommandManager.literal("row").executes(FloorCommands::row))
			.then(CommandManager.literal("empty").executes(c -> cube(c, false)))
			.then(CommandManager.literal("full").executes(c -> cube(c, true)))
			.then(CommandManager.literal("old").executes(FloorCommands::old));
	}

	/** An empty floor and the five filled ones, side by side. */
	private static int row(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		ServerWorld world = c.getSource().getWorld();
		var right = player.getHorizontalFacing().rotateYClockwise();
		BlockPos at = ahead(player);
		for (int i = 0; i <= FloorFilling.values().length; i++) {
			Block floor = i == 0 ? ModAutomation.NURSERY_FLOOR : FloorFilling.values()[i - 1].block();
			world.setBlockState(at.offset(right, 2 * i - 5), floor.getDefaultState());
		}
		c.getSource().sendFeedback(() -> Text.literal("From the left: empty, sand, water, soul sand, lava, end stone"), false);
		return 1;
	}

	/** A nursery with its floors still empty, or a finished Overworld one with nothing inside, and every filling to click with. */
	private static int cube(CommandContext<ServerCommandSource> c, boolean full) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		ServerWorld world = c.getSource().getWorld();
		BlockPos at = ahead(player);
		ChelonicultureCommand.clearBox(world, at.add(-1, 0, -1), at.add(2, 3, 2));
		if (full) ChelonicultureCommand.buildNursery(world, at, NurseryRealm.OVERWORLD);
		else buildEmpty(world, at);
		give(player, Items.SAND, 4);
		give(player, Items.WATER_BUCKET, 1);
		give(player, Items.WATER_BUCKET, 1);
		give(player, Items.SOUL_SAND, 4);
		give(player, Items.LAVA_BUCKET, 1);
		give(player, Items.LAVA_BUCKET, 1);
		give(player, Items.END_STONE, 4);
		give(player, Items.IRON_SHOVEL, 1);
		c.getSource().sendFeedback(() -> Text.literal(full ? "Built an empty Overworld nursery 3 blocks ahead" : "Built a nursery with 4 unfilled floors 3 blocks ahead"), false);
		return 1;
	}

	/** Four of each floor item from before there was only one. */
	private static int old(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		for (FloorFilling f : FloorFilling.values()) give(player, f.block().asItem(), 4);
		c.getSource().sendFeedback(() -> Text.literal("Gave 4 of each old floor: 20 in all, with 4 sand, 4 soul sand and 4 end stone in them"), false);
		return 1;
	}

	/** A whole nursery whose four floors have nothing in them. */
	static void buildEmpty(ServerWorld world, BlockPos origin) {
		var cube = NurseryBlock.cube(origin);
		for (int i = 0; i < 8; i++)
			world.setBlockState(cube.get(i), (i == 2 ? ModAutomation.NURSERY_CONTROLLER : (i & 2) != 0 ? ModAutomation.NURSERY_FRAME : ModAutomation.NURSERY_FLOOR).getDefaultState());
	}

	private static BlockPos ahead(ServerPlayerEntity player) { return player.getBlockPos().offset(player.getHorizontalFacing(), 3); }

	private static void give(ServerPlayerEntity player, Item item, int n) { player.getInventory().offerOrDrop(new ItemStack(item, n)); }

	private FloorCommands() {}
}
