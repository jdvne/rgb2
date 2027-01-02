package org.devines.gunner.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.command.CommandSource;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import org.devines.gunner.Ammo;
import org.devines.gunner.Arsenal;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModBlocks;
import org.devines.gunner.ModItems;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.Tuning;
import org.devines.gunner.shoot.Shooting;
import org.devines.gunner.wave.Waves;
import org.devines.gunner.world.ModStructures;
import org.devines.gunner.world.OutpostLayout;
import org.devines.gunner.world.OutpostLayout.Variant;
import org.devines.gunner.world.OutpostPiece;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** /gunner (op only): ranges, a kit, a finder for lead, and the checks that {@code ./dev smoke} and {@code ./dev worldgen} run. */
public final class GunnerCommand {
	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(literal(Gunner.MOD_ID).requires(s -> s.hasPermissionLevel(2))
			.then(literal("rig").then(argument("name", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(Rigs.NAMES, b)).executes(GunnerCommand::rig)))
			.then(literal("kit").executes(GunnerCommand::kit))
			.then(literal("numbers").executes(GunnerCommand::numbers))
			.then(literal("hear").then(argument("gun", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(Arrays.stream(Gun.values()).map(g -> g.id), b))
				.then(argument("distance", IntegerArgumentType.integer(2, 160)).executes(c -> hear(c, false)).then(literal("silenced").executes(c -> hear(c, true))))))
			.then(literal("armed").executes(c -> armed(c, false)).then(literal("forget").executes(c -> armed(c, true))))
			.then(literal("ore").executes(GunnerCommand::ore))
			.then(literal("outpost").then(argument("variant", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(Arrays.stream(Variant.values()).map(Variant::asString), b)).executes(GunnerCommand::outpost)))
			.then(literal("find").then(literal("outpost").executes(GunnerCommand::find)))
			.then(literal("dragon").executes(GunnerCommand::dragon))
			.then(literal("doglin").executes(GunnerCommand::doglin))
			.then(literal("wave").executes(c -> wave(c, false))
				.then(literal("now").executes(c -> attack(c, 0)))
				.then(literal("size").then(argument("count", IntegerArgumentType.integer(1, Tuning.WAVE_MOST)).executes(c -> attack(c, IntegerArgumentType.getInteger(c, "count")))))
				.then(literal("in").then(argument("seconds", IntegerArgumentType.integer(0, Tuning.WAVE_EVERY / 20)).executes(c -> wave(c, true)))))
			.then(literal("selftest").executes(c -> {
				try { return Selftest.run(c.getSource()); }
				catch (Throwable e) { Gunner.LOGGER.error("GUNNER_SELFTEST FAIL: threw", e); throw e; }
			}))
			.then(literal("worldgen").executes(c -> {
				try { return WorldgenChecks.run(c.getSource()); }
				catch (Throwable e) { Gunner.LOGGER.error("GUNNER_WORLDGEN FAIL: threw", e); throw e; }
			})));
	}

	private static int rig(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		String name = StringArgumentType.getString(c, "name");
		if (!Rigs.NAMES.contains(name)) { c.getSource().sendError(Text.literal("Rigs: " + String.join(", ", Rigs.NAMES))); return 0; }
		Rigs.build(c.getSource().getPlayerOrThrow(), name);
		return 1;
	}

	/** Every gun, loaded, and everything to go with them. */
	private static int kit(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		for (Gun g : Gun.values()) Rigs.give(player, GunItem.loaded(g));
		Rigs.ammo(player);
		Rigs.give(player, new ItemStack(ModItems.SILENCER, 2), new ItemStack(ModItems.FRAG_GRENADE, 16), new ItemStack(ModItems.IMPACT_GRENADE, 16));
		return 1;
	}

	private static int numbers(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		var id = c.getSource().getPlayerOrThrow().getUuid();
		boolean on = Shooting.SHOWN_NUMBERS.add(id);
		if (!on) Shooting.SHOWN_NUMBERS.remove(id);
		c.getSource().sendFeedback(() -> Text.translatable(on ? "command.gunner.numbers.on" : "command.gunner.numbers.off"), false);
		return 1;
	}

	private static int hear(CommandContext<ServerCommandSource> c, boolean silenced) throws CommandSyntaxException {
		String id = StringArgumentType.getString(c, "gun");
		Gun gun = Arrays.stream(Gun.values()).filter(g -> g.id.equals(id)).findFirst().orElse(null);
		if (gun == null) { c.getSource().sendError(Text.literal("No such gun: " + id)); return 0; }
		Rigs.hear(c.getSource().getPlayerOrThrow(), gun, IntegerArgumentType.getInteger(c, "distance"), silenced);
		return 1;
	}

	private static int armed(CommandContext<ServerCommandSource> c, boolean forget) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		if (forget) Arsenal.forget(player);
		c.getSource().sendFeedback(() -> Text.translatable("command.gunner.armed", Arsenal.hasHadGun(player), Arsenal.anyoneHasHadGun(player.server)), false);
		return Arsenal.hasHadGun(player) ? 1 : 0;
	}

	/** One of them, garrison and crates and all, ahead of you, its gate toward you. */
	private static int outpost(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		String name = StringArgumentType.getString(c, "variant");
		Variant variant = Arrays.stream(Variant.values()).filter(v -> v.asString().equals(name)).findFirst().orElse(null);
		if (variant == null) { c.getSource().sendError(Text.literal("No such outpost: " + name)); return 0; }
		Direction ahead = player.getHorizontalFacing();
		BlockRotation turn = switch (ahead) { case SOUTH -> BlockRotation.CLOCKWISE_180; case EAST -> BlockRotation.CLOCKWISE_90; case WEST -> BlockRotation.COUNTERCLOCKWISE_90; default -> BlockRotation.NONE; };
		OutpostPiece piece = new OutpostPiece(variant, player.getBlockPos().down().offset(ahead, OutpostLayout.WIDE + 12), turn, player.getRandom().nextLong());
		piece.build(player.getServerWorld(), BlockBox.infinite());
		return 1;
	}

	/** To the gate of the nearest, or rather to a spot outside it. */
	private static int find(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		ServerWorld world = player.getServerWorld();
		BlockPos at = nearestOutpost(world, player.getBlockPos());
		if (at == null) { c.getSource().sendError(Text.translatable("command.gunner.outpost.none")); return 0; }
		int away = (int) Math.sqrt(at.getSquaredDistance(player.getPos())), x = at.getX() + OutpostLayout.WIDE + 20;
		world.getChunk(x >> 4, at.getZ() >> 4);
		int y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, at.getZ());
		player.requestTeleport(x + 0.5, y, at.getZ() + 0.5);
		c.getSource().sendFeedback(() -> Text.translatable("command.gunner.outpost", at.getX(), y, at.getZ(), away), false);
		return 1;
	}

	@Nullable static BlockPos nearestOutpost(ServerWorld world, BlockPos from) {
		var entry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOrThrow(ModStructures.OUTPOST_KEY);
		var found = world.getChunkManager().getChunkGenerator().locateStructure(world, RegistryEntryList.of(entry), from, 100, false);
		return found == null ? null : found.getFirst();
	}

	/** To the End, beside the fountain, in Survival, with a rifle put away: taking it in hand gives the dragon its guns. Crystals to bring it back if it is dead. */
	private static int dragon(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		ServerWorld end = player.server.getWorld(World.END);
		if (end == null || end.getEnderDragonFight() == null) { c.getSource().sendError(Text.translatable("command.gunner.dragon.none")); return 0; }
		for (Hand hand : Hand.values()) if (Gun.of(player.getStackInHand(hand)) != null) {
			stow(player, player.getStackInHand(hand));
			player.setStackInHand(hand, ItemStack.EMPTY);
		}
		stow(player, GunItem.loaded(Gun.ASSAULT_RIFLE));
		stow(player, new ItemStack(Ammo.RIFLE.item(), 64));
		if (end.getEnderDragonFight().hasPreviouslyKilled() && end.getAliveEnderDragons().isEmpty()) stow(player, new ItemStack(Items.END_CRYSTAL, 4));
		player.changeGameMode(GameMode.SURVIVAL);
		end.getChunk(25 >> 4, 0);
		int y = end.getTopY(Heightmap.Type.MOTION_BLOCKING, 25, 0);
		player.teleportTo(new TeleportTarget(end, new Vec3d(25.5, y, 0.5), Vec3d.ZERO, 90, 0, TeleportTarget.NO_OP));
		return 1;
	}

	/** Into the inventory, not the hotbar. */
	private static void stow(ServerPlayerEntity player, ItemStack stack) {
		for (int i = PlayerInventory.getHotbarSize(); i < PlayerInventory.MAIN_SIZE; i++) if (player.getInventory().getStack(i).isEmpty()) {
			player.getInventory().setStack(i, stack.copy());
			return;
		}
		player.dropItem(stack.copy(), false);
	}

	/** A Doglin ten blocks ahead, left alone until it sees you. */
	private static int doglin(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		Rigs.doglin(player.getServerWorld(), player.getBlockPos().offset(player.getHorizontalFacing(), 10), player.getHorizontalFacing().getOpposite());
		return 1;
	}

	/** When your next wave is due, or make it due in so many seconds. */
	private static int wave(CommandContext<ServerCommandSource> c, boolean set) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		if (set) Waves.set(player, new Waves.Clock(Waves.fought(player), Tuning.WAVE_EVERY - 20 * IntegerArgumentType.getInteger(c, "seconds")));
		if (!Arsenal.hasHadGun(player)) { c.getSource().sendError(Text.translatable("command.gunner.wave.unarmed")); return 0; }
		Waves.Clock clock = Waves.clock(player);
		c.getSource().sendFeedback(() -> Text.translatable("command.gunner.wave", clock.fought() + 1, clock.left() / 20, Waves.size(Waves.company(player)), Waves.runs(player)), false);
		return 1;
	}

	private static int attack(CommandContext<ServerCommandSource> c, int size) throws CommandSyntaxException {
		int came = Waves.attack(c.getSource().getPlayerOrThrow(), size).size();
		if (came == 0) c.getSource().sendError(Text.translatable("command.gunner.wave.nowhere"));
		else c.getSource().sendFeedback(() -> Text.translatable("command.gunner.wave.came", came), false);
		return came;
	}

	/** To the nearest lead within three chunks, in a little pocket of air. Chunks older than Gunner have none. */
	private static int ore(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		ServerWorld world = player.getServerWorld();
		BlockPos ore = nearestLead(world, player.getChunkPos(), 3, player.getBlockPos());
		if (ore == null) { c.getSource().sendError(Text.translatable("command.gunner.ore.none")); return 0; }
		Direction facing = player.getHorizontalFacing();
		BlockPos stand = ore.offset(facing.getOpposite());
		for (BlockPos p : new BlockPos[]{stand, stand.up()}) world.setBlockState(p, Blocks.AIR.getDefaultState());
		player.requestTeleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
		c.getSource().sendFeedback(() -> Text.translatable("command.gunner.ore", ore.getX(), ore.getY(), ore.getZ()), false);
		return 1;
	}

	@Nullable private static BlockPos nearestLead(ServerWorld world, ChunkPos home, int radius, BlockPos from) {
		BlockPos[] best = {null};
		for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++)
			world.getChunk(home.x + x, home.z + z).forEachBlockMatchingPredicate(GunnerCommand::isLead, (p, s) -> {
				if (best[0] == null || p.getSquaredDistance(from) < best[0].getSquaredDistance(from)) best[0] = p.toImmutable();
			});
		return best[0];
	}

	static boolean isLead(BlockState s) { return s.isOf(ModBlocks.LEAD_ORE) || s.isOf(ModBlocks.DEEPSLATE_LEAD_ORE); }

	private GunnerCommand() {}
}
