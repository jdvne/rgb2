package org.devines.paratech.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.devines.paratech.mob.Fastfoot;
import org.devines.paratech.mob.FastfootSpawner;
import org.devines.paratech.mob.ModMobs;
import org.jetbrains.annotations.Nullable;

/** /paratech fastfoot: one ahead of you, behind you, standing still to look at, or wherever a wild one would turn up. */
final class FastfootCommands {
	private static final int AHEAD = 40, BEHIND = 25, STILL = 5;

	static LiteralArgumentBuilder<ServerCommandSource> fastfoot() {
		return CommandManager.literal("fastfoot").executes(c -> put(c, AHEAD, "ahead", false))
			.then(CommandManager.literal("behind").executes(c -> put(c, -BEHIND, "behind", false)))
			.then(CommandManager.literal("still").executes(c -> put(c, STILL, "still", true)))
			.then(CommandManager.literal("wild").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				return said(c, FastfootSpawner.spawn(player.getServerWorld(), player.getBlockPos()), "wild");
			}));
	}

	private static int put(CommandContext<ServerCommandSource> c, int ahead, String message, boolean still) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		Vec3d to = Vec3d.fromPolar(0, player.getYaw()).multiply(ahead);
		BlockPos at = player.getServerWorld().getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, player.getBlockPos().add((int) to.x, 0, (int) to.z));
		return said(c, at(player.getServerWorld(), Vec3d.ofBottomCenter(at), still ? player.getYaw() + 180 : player.getYaw(), still), message);
	}

	private static int said(CommandContext<ServerCommandSource> c, @Nullable Fastfoot f, String message) {
		if (f == null) { c.getSource().sendFeedback(() -> Text.translatable("command.paratech.fastfoot.none"), false); return 0; }
		c.getSource().sendFeedback(() -> Text.translatable("command.paratech.fastfoot." + message, f.getBlockX(), f.getBlockY(), f.getBlockZ()), false);
		return 1;
	}

	/** {@code still} ones have no mind: they stay to be looked at. */
	static Fastfoot at(ServerWorld world, Vec3d at, float yaw, boolean still) {
		Fastfoot f = ModMobs.FASTFOOT.create(world, SpawnReason.COMMAND);
		f.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
		f.setBodyYaw(yaw);
		f.setHeadYaw(yaw);
		f.setAiDisabled(still);
		world.spawnEntity(f);
		return f;
	}

	/** Forty blocks from the nearest one, or from a new wild one. */
	@Nullable
	static BlockPos find(ServerWorld world, BlockPos from) {
		Fastfoot f = FastfootSpawner.nearest(world, from);
		if (f == null) f = FastfootSpawner.spawn(world, from);
		if (f == null) return null;
		Vec3d back = from.toCenterPos().subtract(f.getPos()).withAxis(net.minecraft.util.math.Direction.Axis.Y, 0).normalize().multiply(AHEAD);
		return world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, BlockPos.ofFloored(f.getPos().add(back)));
	}

	private FastfootCommands() {}
}
