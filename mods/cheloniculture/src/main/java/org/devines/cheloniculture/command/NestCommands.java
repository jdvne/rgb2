package org.devines.cheloniculture.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.CommandSource;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.Structure;
import org.devines.cheloniculture.block.StillBrushableBlock;
import org.devines.cheloniculture.world.RuinPiece;
import org.devines.cheloniculture.world.RuinStructure.Kind;

import java.util.Map;
import java.util.Set;

/** Every kind of nest beside you ({@code /cheloniculture nesthere}), and where {@code visit} puts you at the ones in the Nether and the End. */
final class NestCommands {
	private static final Map<String, Kind> NESTS = Map.of("turtle_nest", Kind.NEST, "gravel_nest", Kind.GRAVEL_NEST, "soul_nest", Kind.SOUL_NEST, "end_nest", Kind.END_NEST);
	/** How far under an End nest you stand to brush it: within reach, with room for your head. */
	private static final int UNDER = 4;

	static LiteralArgumentBuilder<ServerCommandSource> node() {
		return CommandManager.literal("nesthere").then(CommandManager.argument("nest", StringArgumentType.word())
			.suggests((c, b) -> CommandSource.suggestMatching(NESTS.keySet(), b))
			.executes(c -> here(c, StringArgumentType.getString(c, "nest"))));
	}

	private static int here(CommandContext<ServerCommandSource> c, String id) throws CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		Kind kind = NESTS.get(id);
		if (kind == null) { src.sendError(Text.literal("Unknown nest: " + id)); return 0; }
		ServerPlayerEntity player = src.getPlayerOrThrow();
		BlockPos at = player.getBlockPos().add(-2, 0, 4);
		build(src.getWorld(), kind, at, src.getWorld().getRandom().nextLong());
		player.giveItemStack(new ItemStack(Items.BRUSH));
		src.sendFeedback(() -> Text.literal(kind == Kind.END_NEST ? "Built an end_nest to your south, under a slab of End stone: walk under it, break the mound and brush upward"
			: "Built a " + id + " to your south: break the mound and brush the suspicious block under its middle"), false);
		return 1;
	}

	/**
	 * A nest built by its worldgen code on ground of its own: a 9x9 bed of what it needs, level with the block under {@code at} (its low corner),
	 * or, for the End nest, a slab hung high enough to walk under. Returns the piece.
	 */
	static RuinPiece build(ServerWorld world, Kind kind, BlockPos at, long seed) {
		boolean hung = kind == Kind.END_NEST;
		BlockPos origin = hung ? at.up(UNDER) : at.down();
		BlockState bed = (switch (kind) { case SOUL_NEST -> Blocks.SOUL_SAND; case END_NEST -> Blocks.END_STONE; case GRAVEL_NEST -> Blocks.STONE; default -> Blocks.SAND; }).getDefaultState();
		for (int x = -2; x <= 6; x++) for (int z = -2; z <= 6; z++) {
			for (int y = hung ? -UNDER : 1; y <= (hung ? -1 : 4); y++) world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState());
			// from the bottom up, so that sand has something to lie on
			if (!hung) for (int y = -3; y <= -1; y++) world.setBlockState(origin.add(x, y, z), Blocks.STONE.getDefaultState());
			for (int y = 0; y <= (hung ? 3 : 0); y++) world.setBlockState(origin.add(x, y, z), bed);
		}
		RuinPiece piece = new RuinPiece(kind, origin, BlockRotation.NONE, seed);
		generate(world, piece, piece.getBoundingBox());
		return piece;
	}

	/** Builds the part of a piece inside {@code box}, as worldgen does for one chunk. */
	static void generate(ServerWorld world, RuinPiece piece, BlockBox box) {
		piece.generate(world, world.getStructureAccessor(), world.getChunkManager().getChunkGenerator(), world.getRandom(), box, new ChunkPos(piece.origin()), piece.origin());
	}

	/** The dimension a structure is in. */
	static RegistryKey<World> dimension(String id) { return id.equals("soul_nest") ? World.NETHER : id.equals("end_nest") ? World.END : World.OVERWORLD; }

	/** Where to start looking: where the player is, or for the End nest at least out among the outer islands. */
	static BlockPos from(ServerWorld world, ServerPlayerEntity player) {
		BlockPos at = player.getServerWorld() == world ? player.getBlockPos() : world.getRegistryKey() == World.NETHER && player.getServerWorld().getRegistryKey() == World.OVERWORLD
			? new BlockPos(player.getBlockX() / 8, 64, player.getBlockZ() / 8) : new BlockPos(0, 64, 0);
		return world.getRegistryKey() == World.END && Math.hypot(at.getX(), at.getZ()) < 1200 ? new BlockPos(1200, 64, 0) : at;
	}

	/** Whether the nest that starts in this chunk (made by asking) was not built after all. Always false for what is not a Nether or End nest. */
	static boolean givenUp(ServerWorld world, String id, BlockPos at, Structure structure) {
		if (dimension(id) == World.OVERWORLD) return false;
		var start = world.getChunk(at).getStructureStart(structure);
		if (start == null || !start.hasChildren()) return true;
		BlockBox box = start.getBoundingBox();
		for (BlockPos p : BlockPos.iterate(box.getMinX(), box.getMinY() + 8, box.getMinZ(), box.getMaxX(), box.getMinY() + 8, box.getMaxZ())) // its ground layer
			if (world.getBlockState(p).getBlock() instanceof StillBrushableBlock) return false;
		return true;
	}

	/** Beside a soul nest, or on a platform under an End nest, looking at it. */
	static void arrive(ServerPlayerEntity player, ServerWorld world, Kind kind, BlockPos origin) {
		BlockPos feet = stand(world, kind, origin);
		double dx = origin.getX() + 2 - feet.getX(), dz = origin.getZ() + 2 - feet.getZ(), dy = origin.getY() - feet.getY() - (kind == Kind.END_NEST ? 2.5 : .5);
		float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.max(.1, Math.hypot(dx, dz))));
		player.teleport(world, feet.getX() + .5, feet.getY(), feet.getZ() + .5, Set.of(), yaw, pitch, true);
	}

	/** A safe place to look at the nest from, made if there is none: for the End nest a platform under all of it, which reaches the finds. */
	static BlockPos stand(ServerWorld world, Kind kind, BlockPos origin) {
		boolean hung = kind == Kind.END_NEST;
		BlockPos middle = origin.add(2, 0, 2), feet = null;
		int[] heights = hung ? new int[] {-UNDER} : new int[] {1, 2, 0, 3};
		for (boolean floored : hung ? new boolean[] {false} : new boolean[] {true, false}) for (int side = 4; side >= 3; side--)
			for (Direction d : new Direction[] {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST}) for (int y : heights) {
				BlockPos p = middle.offset(d, side).up(y);
				if (feet == null && world.isAir(p) && world.isAir(p.up()) && world.getFluidState(p.down()).isEmpty() && (!floored || world.getBlockState(p.down()).isSolidBlock(world, p.down()))) feet = p;
			}
		if (feet == null) feet = hung ? middle.down(UNDER) : middle.up(3); // right under the End nest is always open
		Block floor = hung ? Blocks.END_STONE_BRICKS : Blocks.SOUL_SOIL;
		if (hung) {
			for (BlockPos p : BlockPos.iterate(feet.add(-1, -1, -1), feet.add(1, -1, 1))) platform(world, p, floor);
			for (BlockPos p : BlockPos.iterate(middle.add(-3, -UNDER - 1, -3), middle.add(3, -UNDER - 1, 3))) platform(world, p, floor);
		}
		platform(world, feet.down(), floor);
		return feet;
	}

	private static void platform(ServerWorld world, BlockPos p, Block floor) {
		if (world.getBlockState(p).isAir()) world.setBlockState(p, floor.getDefaultState());
	}

	private NestCommands() {}
}
