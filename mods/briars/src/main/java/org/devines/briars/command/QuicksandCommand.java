package org.devines.briars.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;
import org.devines.briars.ModWorld;
import org.devines.briars.Quicksand;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * {@code /briars quicksand} (a test pool), {@code /briars quicksand survey [chunks]} (generates that many chunks of each
 * jungle and counts the pools: slow) and {@code /briars find quicksand [biome]} (takes you to the bank of a real pool).
 */
public final class QuicksandCommand {
	public static LiteralArgumentBuilder<ServerCommandSource> node() {
		return CommandManager.literal("quicksand").executes(c -> {
			ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
			rig(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
			c.getSource().sendFeedback(() -> Text.translatable("command.briars.quicksand"), false);
			return 1;
		}).then(CommandManager.literal("survey").executes(c -> survey(c.getSource(), 150))
			.then(CommandManager.argument("chunks", IntegerArgumentType.integer(1, 1000)).executes(c -> survey(c.getSource(), IntegerArgumentType.getInteger(c, "chunks")))));
	}

	public static LiteralArgumentBuilder<ServerCommandSource> find() {
		var node = CommandManager.literal("quicksand").executes(c -> find(c.getSource(), ModWorld.QUICKSAND_BIOMES));
		for (RegistryKey<Biome> biome : ModWorld.QUICKSAND_BIOMES)
			node.then(CommandManager.literal(biome.getValue().getPath()).executes(c -> find(c.getSource(), List.of(biome))));
		return node;
	}

	/** A round pool 7 across, 3 deep (2 at the rim), level with grass, its middle 5 blocks forward; plain sand beside it. */
	public static void rig(ServerWorld world, BlockPos origin, Direction forward) {
		Direction right = forward.rotateYClockwise();
		for (int f = -1; f <= 11; f++) for (int r = -6; r <= 10; r++) {
			BlockPos column = origin.offset(forward, f).offset(right, r);
			int d = (f - 5) * (f - 5) + r * r;
			int deep = d <= 4 ? 3 : d <= 11 ? 2 : 0;
			boolean sand = r >= 6 && r <= 9 && f >= 3 && f <= 7;
			for (int u = 0; u < 5; u++) world.setBlockState(column.up(u), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (int u = 1; u <= 5; u++) {
				Block block = u <= deep ? ModBlocks.QUICKSAND : sand && u <= 2 ? Blocks.SAND : u == 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT;
				world.setBlockState(column.down(u), block.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
	}

	/** Where to look for the nearest jungle from, in blocks: some patches of it are only a few chunks big. */
	private static final int[][] STARTS = {{0, 0}, {2500, 0}, {0, 2500}, {-2500, 0}, {0, -2500}, {5000, 5000}, {-5000, 5000}, {5000, -5000}, {-5000, -5000}};

	/** Chunks of these biomes, outward from the nearest ones to each start (from the seed: nothing is generated for it). */
	private static List<ChunkPos> chunks(ServerWorld world, BlockPos from, List<RegistryKey<Biome>> biomes, int count) {
		Set<ChunkPos> out = new LinkedHashSet<>();
		var source = world.getChunkManager().getChunkGenerator().getBiomeSource();
		var sampler = world.getChunkManager().getNoiseConfig().getMultiNoiseSampler();
		for (int[] start : STARTS) {
			if (out.size() >= count) break;
			var found = world.locateBiome(b -> biomes.stream().anyMatch(b::matchesKey), from.add(start[0], 0, start[1]), 6400, 32, 64);
			if (found == null) continue;
			ChunkPos center = new ChunkPos(found.getFirst());
			for (int ring = 0; ring <= 24 && out.size() < count; ring++) for (int x = -ring; x <= ring; x++) for (int z = -ring; z <= ring; z++) {
				if (Math.max(Math.abs(x), Math.abs(z)) != ring || out.size() >= count) continue;
				ChunkPos c = new ChunkPos(center.x + x, center.z + z);
				var biome = source.getBiome(c.getCenterX() >> 2, 80 >> 2, c.getCenterZ() >> 2, sampler);
				if (biomes.stream().anyMatch(biome::matchesKey)) out.add(c);
			}
		}
		return List.copyOf(out);
	}

	/** Generates the chunk if need be. The highest quicksand block in it, or null. */
	private static BlockPos quicksandIn(ServerWorld world, ChunkPos at) {
		WorldChunk chunk = world.getChunk(at.x, at.z);
		ChunkSection[] sections = chunk.getSectionArray();
		for (int i = sections.length - 1; i >= 0; i--) {
			if (!sections[i].hasAny(Quicksand::is)) continue;
			for (int y = 15; y >= 0; y--) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
				if (Quicksand.is(sections[i].getBlockState(x, y, z))) return at.getBlockPos(x, chunk.sectionIndexToCoord(i) * 16 + y, z);
		}
		return null;
	}

	private static int find(ServerCommandSource src, List<RegistryKey<Biome>> biomes) throws CommandSyntaxException {
		ServerPlayerEntity player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		int looked = 0;
		for (ChunkPos chunk : chunks(world, player.getBlockPos().add(3000, 0, 0), biomes, 200)) {
			looked++;
			BlockPos sand = quicksandIn(world, chunk);
			if (sand == null) continue;
			// stand on the bank, looking at the pool
			for (BlockPos p : Quicksand.pool(world, sand)) for (Direction d : Direction.Type.HORIZONTAL) {
				BlockPos bank = p.offset(d);
				if (p.getY() != sand.getY() || !world.getBlockState(bank).isOpaqueFullCube() || Quicksand.is(world.getBlockState(bank))) continue;
				if (!world.getBlockState(bank.up()).getCollisionShape(world, bank.up()).isEmpty() || !world.getBlockState(bank.up(2)).getCollisionShape(world, bank.up(2)).isEmpty()) continue;
				player.teleport(world, bank.getX() + 0.5, bank.getY() + 1, bank.getZ() + 0.5, Set.of(), d.getOpposite().getPositiveHorizontalDegrees(), 35, true);
				int n = looked;
				src.sendFeedback(() -> Text.translatable("command.briars.find.quicksand", sand.toShortString(), world.getBiome(sand).getIdAsString(), n), false);
				return 1;
			}
		}
		if (looked == 0) src.sendError(Text.translatable("command.briars.find.none"));
		else src.sendError(Text.translatable("command.briars.find.quicksand.none", looked, biomes.size() > 1 ? "jungle" : biomes.getFirst().getValue().toString()));
		return 0;
	}

	private static int survey(ServerCommandSource src, int count) {
		ServerWorld world = src.getWorld();
		for (RegistryKey<Biome> biome : ModWorld.QUICKSAND_BIOMES) {
			List<ChunkPos> chunks = chunks(world, BlockPos.ofFloored(src.getPosition()), List.of(biome), count);
			Set<BlockPos> seen = new HashSet<>();
			int pools = 0, leaks = 0, least = Integer.MAX_VALUE, most = 0;
			for (ChunkPos chunk : chunks) {
				BlockPos sand = quicksandIn(world, chunk);
				if (sand == null || seen.contains(sand)) continue;
				Set<BlockPos> pool = Quicksand.pool(world, sand);
				seen.addAll(pool);
				pools++;
				leaks += Quicksand.leaks(world, pool);
				least = Math.min(least, pool.size());
				most = Math.max(most, pool.size());
			}
			Text line = Text.translatable("command.briars.quicksand.survey", biome.getValue().toString(), pools, chunks.size(),
				pools == 0 ? "-" : String.valueOf(MathHelper.ceil(chunks.size() / (float) pools)), pools == 0 ? 0 : least, most, leaks);
			Briars.LOGGER.info("quicksand survey: {} {} pools in {} chunks, {} to {} blocks, {} open sides", biome.getValue(), pools, chunks.size(), pools == 0 ? 0 : least, most, leaks);
			src.sendFeedback(() -> line, false);
		}
		return 1;
	}

	private QuicksandCommand() {}
}
