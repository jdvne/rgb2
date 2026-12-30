package org.devines.paratech.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Blocks;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.memetic.AmnesiaWorms;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.ChamberLayout;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The parts of /paratech for cognitohazards, amnesia worms and the micro-factory. */
final class MemeticCommands {
	private static final String ALL = "all";

	private interface Change { boolean apply(LivingEntity entity, Cognitohazard hazard); }

	/** /paratech hazard give|clear all|class_f|class_e|name [who] */
	static LiteralArgumentBuilder<ServerCommandSource> hazard() {
		return CommandManager.literal("hazard")
			.then(CommandManager.literal("give").then(change("command.paratech.hazard.give", Cognitohazards::give)))
			.then(CommandManager.literal("clear").then(change("command.paratech.hazard.clear", Cognitohazards::clear)));
	}

	private static RequiredArgumentBuilder<ServerCommandSource, String> change(String message, Change change) {
		return CommandManager.argument("hazard", StringArgumentType.word())
			.suggests((c, b) -> CommandSource.suggestMatching(Stream.concat(Stream.of(ALL, "class_f", "class_e"), Arrays.stream(Cognitohazard.values()).map(Cognitohazard::asString)), b))
			.executes(c -> change(c, message, change, List.of(c.getSource().getEntityOrThrow())))
			.then(CommandManager.argument("who", EntityArgumentType.entities()).executes(c -> change(c, message, change, EntityArgumentType.getEntities(c, "who"))));
	}

	private static int change(CommandContext<ServerCommandSource> c, String message, Change change, Collection<? extends Entity> who) {
		String name = StringArgumentType.getString(c, "hazard");
		List<Cognitohazard> hazards = Arrays.stream(Cognitohazard.values()).filter(h -> name.equals(ALL) || name.equals(h.asString()) || name.equals("class_" + Character.toLowerCase(h.hazardClass))).toList();
		if (hazards.isEmpty()) { c.getSource().sendError(Text.literal("Cognitohazards: " + ALL + ", class_f, class_e, " + String.join(", ", Arrays.stream(Cognitohazard.values()).map(Cognitohazard::asString).toList()))); return 0; }
		int n = 0;
		for (Entity e : who) if (e instanceof LivingEntity living) for (Cognitohazard h : hazards) if (change.apply(living, h)) n++;
		if (n == 0 && who.stream().anyMatch(e -> e instanceof LivingEntity living && Cognitohazards.blocked(living))) { c.getSource().sendError(Text.translatable("command.paratech.hazard.blocked")); return 0; }
		int changed = n;
		c.getSource().sendFeedback(() -> Text.translatable(message, changed), false);
		return n;
	}

	/** /paratech worms seconds: ages every worm the player carries, or that lies near them, as if that much time had passed. */
	static LiteralArgumentBuilder<ServerCommandSource> worms() {
		return CommandManager.literal("worms").then(CommandManager.argument("seconds", IntegerArgumentType.integer(1, 60)).executes(c -> {
			ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
			int seconds = IntegerArgumentType.getInteger(c, "seconds");
			long now = player.getServerWorld().getTime();
			AmnesiaWorms.carried(player, now); // starts new worms' clocks
			AmnesiaWorms.hurry(player, seconds * 20);
			AmnesiaWorms.carried(player, now);
			for (ItemEntity item : AmnesiaWorms.onGround(player.getServerWorld())) if (item.distanceTo(player) < 24) {
				AmnesiaWorms.dropped(item, now);
				AmnesiaWorms.hurry(item, seconds * 20);
				AmnesiaWorms.dropped(item, now);
			}
			c.getSource().sendFeedback(() -> Text.translatable("command.paratech.worms", seconds), false);
			return 1;
		}));
	}

	/** /paratech glyphs: how many of each class there are in the loaded chunks within 128 blocks. */
	static LiteralArgumentBuilder<ServerCommandSource> glyphs() {
		return CommandManager.literal("glyphs").executes(c -> {
			ServerWorld world = c.getSource().getWorld();
			int[] n = new int[2];
			for (BlockPos p : GlyphBlock.near(world, c.getSource().getPosition(), 128)) if (world.getBlockState(p).getBlock() instanceof GlyphBlock glyph) n[glyph.hazard.low() ? 0 : 1]++;
			c.getSource().sendFeedback(() -> Text.translatable("command.paratech.glyphs", n[0], n[1]), false);
			return n[0] + n[1];
		});
	}

	// ---- finders ------------------------------------------------------------------------------------------------------

	/** Inside the nearest micro-factory, by its door. */
	@Nullable
	static BlockPos microFactory(ServerWorld world, BlockPos from) {
		BlockPos hit = ParatechCommand.locate(world, from, "micro_factory", 20);
		if (hit == null) return null;
		var structure = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(Paratech.id("micro_factory"));
		var start = world.getChunk(hit).getStructureStart(structure);
		return start != null && start.hasChildren() && start.getChildren().getFirst() instanceof BuiltPiece piece ? piece.toWorld(new BlockPos(0, 1, 2)) : null;
	}

	/** At one end of the nearest sealed chamber, inside. Its cells are 16 chunks wide. */
	@Nullable
	static BlockPos chamber(ServerWorld world, BlockPos from) {
		BlockPos hit = ParatechCommand.locate(world, from, "sealed_chamber", 40);
		if (hit == null) return null;
		var structure = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(Paratech.id("sealed_chamber"));
		var start = world.getChunk(hit).getStructureStart(structure);
		return start != null && start.hasChildren() && start.getChildren().getFirst() instanceof BuiltPiece piece ? piece.toWorld(ChamberLayout.STAND) : null;
	}

	/** In front of the nearest glyph, close enough to see it, wherever that is. */
	@Nullable
	static BlockPos glyph(ServerWorld world, ServerPlayerEntity player, Predicate<Cognitohazard> which) {
		ChunkPos home = player.getChunkPos();
		for (int ring = 0; ring <= 8; ring++) for (int x = -ring; x <= ring; x++) for (int z = -ring; z <= ring; z++) {
			if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
			BlockPos found = glyphIn(world.getChunk(home.x + x, home.z + z), which);
			if (found == null) continue;
			BlockPos stand = found;
			for (int i = 1; i <= 4; i++) {
				BlockPos next = found.offset(world.getBlockState(found).get(GlyphBlock.FACING), i);
				if (!world.getBlockState(next).isAir()) break;
				stand = next;
			}
			stand = stand.down(); // eye to eye with it
			for (BlockPos p : new BlockPos[]{stand, stand.up()}) if (!(world.getBlockState(p).getBlock() instanceof GlyphBlock)) world.setBlockState(p, Blocks.AIR.getDefaultState());
			if (!world.getBlockState(stand.down()).isSolidBlock(world, stand.down())) world.setBlockState(stand.down(), Blocks.COBBLESTONE.getDefaultState());
			player.sendMessage(Text.translatable("command.paratech.find.glyph", world.getBlockState(found).getBlock().getName(), found.getX(), found.getY(), found.getZ()));
			return stand;
		}
		return null;
	}

	/** The lowest glyph in a chunk. */
	@Nullable
	static BlockPos glyphIn(WorldChunk chunk, Predicate<Cognitohazard> which) {
		for (int y = chunk.getBottomY(); y < Tuning.GLYPH_TOP; y++) {
			if (chunk.getSection(chunk.getSectionIndex(y)).isEmpty()) { y |= 15; continue; }
			for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
				BlockPos p = chunk.getPos().getBlockPos(x, y, z);
				if (chunk.getBlockState(p).getBlock() instanceof GlyphBlock glyph && which.test(glyph.hazard)) return p;
			}
		}
		return null;
	}

	private MemeticCommands() {}
}
