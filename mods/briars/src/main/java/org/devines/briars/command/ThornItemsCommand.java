package org.devines.briars.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.block.SweetBerryBushBlock;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.briars.Briar;
import org.devines.briars.Briars;
import org.devines.briars.CrownOfThorns;
import org.devines.briars.ModBlocks;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.BriarPatchBlock;
import org.devines.briars.block.ThistleBlock;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The part of /briars for harvested thorns: {@code cactus} (cacti, an axe and dethorned cactus to place), {@code regrow [ticks]} (fast-forwards nearby cacti),
 * {@code crown [fight|prick]} (puts one on you, and on an armor stand), {@code strewn} (briar patches to walk over),
 * {@code thornproof [leggings|without]} (a path through all the brush, and armor with Bushwhacker for it), {@code hedge} (cows that keep out of it) and
 * {@code pond} (kudzu beside water).
 */
public final class ThornItemsCommand {
	public static void add(LiteralArgumentBuilder<ServerCommandSource> briars) {
		briars.then(CommandManager.literal("cactus").executes(c -> {
			ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
			cacti(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
			player.giveItemStack(new ItemStack(Items.IRON_AXE));
			player.giveItemStack(new ItemStack(ModBlocks.DETHORNED_CACTUS_ITEM, 4));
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
		})).then(CommandManager.literal("thornproof").executes(c -> thornproof(c.getSource(), Items.IRON_BOOTS, EquipmentSlot.FEET))
			.then(CommandManager.literal("leggings").executes(c -> thornproof(c.getSource(), Items.IRON_LEGGINGS, EquipmentSlot.LEGS)))
			.then(CommandManager.literal("without").executes(c -> thornproof(c.getSource(), null, null))))
		.then(CommandManager.literal("hedge").executes(c -> {
			ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
			hedge(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
			player.giveItemStack(new ItemStack(Items.WHEAT));
			return say(c.getSource(), Text.translatable("command.briars.hedge"));
		})).then(CommandManager.literal("pond").executes(c -> {
			ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
			pond(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
			return say(c.getSource(), Text.translatable("command.briars.pond"));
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

	/** On sand, four ahead, from left to right: cacti one, two and three high, and a dethorned one of two. */
	static void cacti(ServerWorld world, BlockPos origin, Direction forward) {
		ground(world, origin, forward, 4, 6, Blocks.SMOOTH_SANDSTONE);
		int[] heights = {1, 2, 3, 2};
		for (int i = 0; i < heights.length; i++) {
			BlockPos foot = origin.offset(forward, 4).offset(forward.rotateYClockwise(), i * 2 - 3);
			world.setBlockState(foot.down(), Blocks.SAND.getDefaultState(), Block.NOTIFY_ALL);
			for (int y = 0; y < heights[i]; y++) world.setBlockState(foot.up(y), (i < 3 ? Blocks.CACTUS : ModBlocks.DETHORNED_CACTUS).getDefaultState(), Block.NOTIFY_ALL);
		}
	}

	private static int regrow(ServerCommandSource src, int ticks) {
		ServerWorld world = src.getWorld();
		BlockPos center = BlockPos.ofFloored(src.getPosition());
		int cacti = fastForward(world, center, 16, ticks), bald = 0;
		for (BlockPos p : BlockPos.iterate(center.add(-16, -8, -16), center.add(16, 8, 16))) if (world.getBlockState(p).isOf(ModBlocks.DETHORNED_CACTUS)) bald++;
		return say(src, Text.translatable("command.briars.regrow", ticks, cacti, bald));
	}

	/** Gives every cactus block around {@code ticks} random ticks, as the world would; returns how many blocks there were. */
	static int fastForward(ServerWorld world, BlockPos center, int radius, int ticks) {
		int n = 0;
		for (int i = 0; i < ticks; i++) {
			n = 0;
			for (BlockPos p : BlockPos.iterate(center.add(-radius, -8, -radius), center.add(radius, 8, radius))) {
				BlockState s = world.getBlockState(p);
				if (!s.isOf(Blocks.CACTUS) && !s.isOf(ModBlocks.DETHORNED_CACTUS)) continue;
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
			ArmorStandEntity stand = EntityType.ARMOR_STAND.spawn(src.getWorld(), player.getBlockPos().offset(player.getHorizontalFacing(), 2), SpawnReason.COMMAND);
			if (stand != null) { // facing you, to see how the crown sits
				stand.setYaw(player.getHorizontalFacing().getOpposite().getPositiveHorizontalDegrees());
				stand.equipStack(EquipmentSlot.HEAD, new ItemStack(ModBlocks.CROWN_OF_THORNS));
			}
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

	/** The gauntlet, with nothing on your legs and feet but one Bushwhacker piece, or not even that. What you had on goes in your inventory. */
	private static int thornproof(ServerCommandSource src, @Nullable Item armor, @Nullable EquipmentSlot slot) throws CommandSyntaxException {
		ServerPlayerEntity player = src.getPlayerOrThrow();
		RegistryEntry<Enchantment> enchantment = CrownOfThorns.enchantment(src.getWorld(), Briars.BUSHWHACKER);
		if (enchantment == null) return 0;
		for (EquipmentSlot s : List.of(EquipmentSlot.FEET, EquipmentSlot.LEGS)) {
			ItemStack before = player.getEquippedStack(s).copy();
			player.equipStack(s, ItemStack.EMPTY);
			if (!before.isEmpty()) player.getInventory().offerOrDrop(before);
		}
		if (armor != null) {
			ItemStack stack = new ItemStack(armor);
			stack.addEnchantment(enchantment, 1);
			player.equipStack(slot, stack);
		}
		gauntlet(src.getWorld(), player.getBlockPos(), player.getHorizontalFacing());
		return say(src, Text.translatable(armor == null ? "command.briars.thornproof.without" : "command.briars.thornproof"));
	}

	/** One of everything that grows and pricks, full grown, and full briar patches. */
	private static List<BlockState> thorny() {
		List<BlockState> all = new ArrayList<>(List.of(ModBlocks.THISTLE.getDefaultState().with(ThistleBlock.AGE, 2)));
		for (Briar b : Briar.values()) all.add(ModBlocks.bush(b).getDefaultState().with(BriarBushBlock.AGE, 3));
		all.add(Blocks.SWEET_BERRY_BUSH.getDefaultState().with(SweetBerryBushBlock.AGE, 3));
		all.add(ModBlocks.BRIAR_PATCH.getDefaultState().with(BriarPatchBlock.FLOWER_AMOUNT, 4));
		return all;
	}

	/** Everything that slows you: {@link #thorny} but for its briar patches, then kudzu, a mat of it and a dense one. */
	static List<BlockState> brush() {
		List<BlockState> all = new ArrayList<>(thorny());
		all.removeLast();
		all.add(ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true));
		all.add(ModBlocks.KUDZU_MAT.getDefaultState());
		all.add(ModBlocks.DENSE_KUDZU_MAT.getDefaultState());
		return all;
	}

	/** A path three wide with a row of briar patches, then one of each of {@link #brush}, and a cactus at the end. */
	static void gauntlet(ServerWorld world, BlockPos origin, Direction forward) {
		ground(world, origin, forward, 3, 14, Blocks.GRASS_BLOCK);
		List<BlockState> rows = new ArrayList<>(brush());
		rows.addFirst(thorny().getLast());
		for (int i = 0; i < rows.size(); i++) for (int r = -1; r <= 1; r++)
			world.setBlockState(origin.offset(forward, i + 2).offset(forward.rotateYClockwise(), r), rows.get(i), Block.NOTIFY_ALL);
		BlockPos cactus = origin.offset(forward, 13);
		world.setBlockState(cactus.down(), Blocks.SAND.getDefaultState(), Block.NOTIFY_ALL);
		for (int y = 0; y < 2; y++) world.setBlockState(cactus.up(y), Blocks.CACTUS.getDefaultState(), Block.NOTIFY_ALL);
	}

	/** A fenced pen open toward you, a hedge of {@link #thorny} right across it, and three cows behind that. */
	static void hedge(ServerWorld world, BlockPos origin, Direction forward) {
		ground(world, origin, forward, 5, 12, Blocks.GRASS_BLOCK);
		Direction right = forward.rotateYClockwise();
		for (int f = 1; f <= 12; f++) for (int r = -5; r <= 5; r++)
			if (f == 12 || Math.abs(r) == 5) world.setBlockState(origin.offset(forward, f).offset(right, r), Blocks.OAK_FENCE.getDefaultState(), Block.NOTIFY_ALL);
		for (int f = 1; f <= 12; f++) for (int r = -5; r <= 5; r++) { // now that all of it stands, join the fence up
			BlockPos p = origin.offset(forward, f).offset(right, r);
			world.setBlockState(p, Block.postProcessState(world.getBlockState(p), world, p), Block.NOTIFY_ALL);
		}
		List<BlockState> plants = thorny();
		for (int r = -4; r <= 4; r++) world.setBlockState(origin.offset(forward, 6).offset(right, r), plants.get((r + 4) % plants.size()), Block.NOTIFY_ALL);
		for (int r = -2; r <= 2; r += 2) EntityType.COW.spawn(world, origin.offset(forward, 9).offset(right, r), SpawnReason.COMMAND);
	}

	/** Grass with kudzu and a dense mat on it, and beyond it a pond two deep. */
	static void pond(ServerWorld world, BlockPos origin, Direction forward) {
		ground(world, origin, forward, 6, 12, Blocks.GRASS_BLOCK);
		Direction right = forward.rotateYClockwise();
		for (int u = -3; u <= -1; u++) for (int f = 4; f <= 12; f++) for (int r = -6; r <= 6; r++) {
			boolean rim = u == -3 || f == 4 || f == 12 || Math.abs(r) == 6;
			if (!rim || u < -1) world.setBlockState(origin.offset(forward, f).offset(right, r).up(u), (rim ? Blocks.DIRT : Blocks.WATER).getDefaultState(), Block.NOTIFY_ALL);
		}
		for (int r = -4; r <= 4; r += 2) world.setBlockState(origin.offset(forward, 4).offset(right, r), r % 4 == 0
			? ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true) : ModBlocks.DENSE_KUDZU_MAT.getDefaultState(), Block.NOTIFY_ALL);
	}

	private ThornItemsCommand() {}
}
