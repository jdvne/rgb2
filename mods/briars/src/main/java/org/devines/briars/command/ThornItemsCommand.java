package org.devines.briars.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.briars.CactusThorns;
import org.devines.briars.CrownOfThorns;
import org.devines.briars.ModBlocks;
import org.devines.briars.block.BriarPatchBlock;

/**
 * The part of /briars for harvested thorns: {@code cactus} (cacti and an axe), {@code regrow [ticks]} (fast-forwards nearby cacti),
 * {@code crown [fight|prick]} (puts one on you) and {@code strewn} (briar patches to walk over).
 */
public final class ThornItemsCommand {
	public static void add(LiteralArgumentBuilder<ServerCommandSource> briars) {
		briars.then(CommandManager.literal("cactus").executes(c -> {
			ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
			cacti(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
			player.giveItemStack(new ItemStack(Items.IRON_AXE));
			return say(c.getSource(), Text.translatable("command.briars.cactus"));
		})).then(CommandManager.literal("regrow").executes(c -> regrow(c.getSource(), CactusBlock.MAX_AGE + 1))
			.then(CommandManager.argument("ticks", IntegerArgumentType.integer(1, 500)).executes(c -> regrow(c.getSource(), IntegerArgumentType.getInteger(c, "ticks")))))
		.then(CommandManager.literal("crown").executes(c -> crown(c.getSource(), false))
			.then(CommandManager.literal("fight").executes(c -> crown(c.getSource(), true)))
			.then(CommandManager.literal("prick").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				if (CrownOfThorns.worn(player).isEmpty()) {
					c.getSource().sendError(Text.translatable("command.briars.crown.none"));
					return 0;
				}
				CrownOfThorns.prick(c.getSource().getWorld(), player);
				return say(c.getSource(), Text.translatable("command.briars.crown.prick"));
			})))
		.then(CommandManager.literal("strewn").executes(c -> {
			ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
			strewn(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
			player.giveItemStack(new ItemStack(ModBlocks.BRIAR_PATCH_ITEM, 16));
			return say(c.getSource(), Text.translatable("command.briars.strewn"));
		}));
	}

	private static int say(ServerCommandSource src, Text text) {
		src.sendFeedback(() -> text, false);
		return 1;
	}

	/** Ground {@code across} wide to each side and {@code deep} forward from the block ahead, with the air over it cleared. */
	private static void ground(ServerWorld world, BlockPos origin, Direction forward, int across, int deep, Block floor) {
		Direction right = forward.rotateYClockwise();
		for (int f = 1; f <= deep; f++) for (int r = -across; r <= across; r++) for (int u = 5; u >= -1; u--)
			world.setBlockState(origin.offset(forward, f).offset(right, r).up(u), (u < 0 ? floor : Blocks.AIR).getDefaultState(), Block.NOTIFY_ALL);
	}

	/** On sand, four ahead, from left to right: cacti one, two and three high, and one of two without thorns. */
	static void cacti(ServerWorld world, BlockPos origin, Direction forward) {
		ground(world, origin, forward, 4, 6, Blocks.SMOOTH_SANDSTONE);
		int[] heights = {1, 2, 3, 2};
		for (int i = 0; i < heights.length; i++) {
			BlockPos foot = origin.offset(forward, 4).offset(forward.rotateYClockwise(), i * 2 - 3);
			world.setBlockState(foot.down(), Blocks.SAND.getDefaultState(), Block.NOTIFY_ALL);
			for (int y = 0; y < heights[i]; y++) world.setBlockState(foot.up(y), Blocks.CACTUS.getDefaultState().with(CactusThorns.THORNS, i < 3), Block.NOTIFY_ALL);
		}
	}

	private static int regrow(ServerCommandSource src, int ticks) {
		ServerWorld world = src.getWorld();
		BlockPos center = BlockPos.ofFloored(src.getPosition());
		int cacti = fastForward(world, center, 16, ticks), bald = 0;
		for (BlockPos p : BlockPos.iterate(center.add(-16, -8, -16), center.add(16, 8, 16))) if (isBald(world.getBlockState(p))) bald++;
		return say(src, Text.translatable("command.briars.regrow", ticks, cacti, bald));
	}

	private static boolean isBald(BlockState state) { return state.isOf(Blocks.CACTUS) && !state.get(CactusThorns.THORNS); }

	/** Gives every cactus block around {@code ticks} random ticks, as the world would; returns how many blocks there were. */
	static int fastForward(ServerWorld world, BlockPos center, int radius, int ticks) {
		int n = 0;
		for (int i = 0; i < ticks; i++) {
			n = 0;
			for (BlockPos p : BlockPos.iterate(center.add(-radius, -8, -radius), center.add(radius, 8, radius))) {
				BlockState s = world.getBlockState(p);
				if (!s.isOf(Blocks.CACTUS)) continue;
				s.randomTick(world, p.toImmutable(), world.getRandom());
				n++;
			}
		}
		return n;
	}

	private static int crown(ServerCommandSource src, boolean fight) throws CommandSyntaxException {
		ServerPlayerEntity player = src.getPlayerOrThrow();
		if (CrownOfThorns.worn(player).isEmpty()) {
			ItemStack before = player.getEquippedStack(EquipmentSlot.HEAD).copy();
			player.equipStack(EquipmentSlot.HEAD, new ItemStack(ModBlocks.CROWN_OF_THORNS));
			if (!before.isEmpty()) player.getInventory().offerOrDrop(before);
		}
		if (!fight) {
			player.giveItemStack(new ItemStack(ModBlocks.BRIAR, 8));
			return say(src, Text.translatable("command.briars.crown"));
		}
		LivingEntity husk = EntityType.HUSK.spawn(src.getWorld(), player.getBlockPos().offset(player.getHorizontalFacing(), 4), SpawnReason.COMMAND); // doesn't burn by day
		return husk == null ? 0 : say(src, Text.translatable("command.briars.crown.fight"));
	}

	/** Two ahead a row of briar patches with one to four pieces; beyond it a path three wide of full ones. */
	static void strewn(ServerWorld world, BlockPos origin, Direction forward) {
		ground(world, origin, forward, 4, 9, Blocks.GRASS_BLOCK);
		Direction right = forward.rotateYClockwise();
		BlockState patch = ModBlocks.BRIAR_PATCH.getDefaultState().with(BriarPatchBlock.FACING, forward.getOpposite());
		for (int i = 1; i <= 4; i++) world.setBlockState(origin.offset(forward, 2).offset(right, i * 2 - 5), patch.with(BriarPatchBlock.FLOWER_AMOUNT, i), Block.NOTIFY_ALL);
		for (int f = 4; f <= 9; f++) for (int r = -1; r <= 1; r++)
			world.setBlockState(origin.offset(forward, f).offset(right, r), patch.with(BriarPatchBlock.FLOWER_AMOUNT, 4).with(BriarPatchBlock.FACING, Direction.fromHorizontalQuarterTurns(f + r + 1)), Block.NOTIFY_ALL);
	}

	private ThornItemsCommand() {}
}
