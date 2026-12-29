package org.devines.paratech.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.util.Pair;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntitiesDestroyS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityEquipmentUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityPositionSyncS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySetHeadYawS2CPacket;
import net.minecraft.network.packet.s2c.play.EntitySpawnS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerListS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRemoveS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.world.Stairwell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * /paratech walker: a second player for testing an endless staircase alone. It is only told to the client it is for, in the same
 * packets as a real player, so it is drawn as one; the server has nobody there. It keeps a few steps from you and the loop lifts it.
 */
public final class StairWalker {
	/** How far from you it keeps, how far it goes in one update, and ticks between updates (as for real players). */
	private static final double GAP = 4, STEP = 0.5;
	private static final int EVERY = 2;
	/** Where you are put: half a turn before the first spot the loop lifts to. */
	private static final double START = 2 * Stairwell.LAP + 2;

	private static final List<StairWalker> ALL = new ArrayList<>();

	private final ServerPlayerEntity viewer;
	private final Stairwell well;
	private final boolean ahead;
	private final FakePlayer body;
	private double at;

	private StairWalker(ServerPlayerEntity viewer, Stairwell well, boolean ahead) {
		this.viewer = viewer;
		this.well = well;
		this.ahead = ahead;
		at = ahead ? START + GAP : START - 1;
		body = FakePlayer.get(viewer.getServerWorld(), new GameProfile(UUID.nameUUIDFromBytes(("walker" + viewer.getUuid()).getBytes()), "Walker"));
		place();
		greeting(body).forEach(viewer.networkHandler::sendPacket);
	}

	/** What tells a client that a player is there. */
	static List<Packet<ClientPlayPacketListener>> greeting(FakePlayer body) {
		return List.of(PlayerListS2CPacket.entryFromPlayer(List.of(body)),
			new EntitySpawnS2CPacket(body.getId(), body.getUuid(), body.getX(), body.getY(), body.getZ(), 0, body.getYaw(), EntityType.PLAYER, 0, Vec3d.ZERO, body.getYaw()),
			new EntityEquipmentUpdateS2CPacket(body.getId(), List.of(Pair.of(EquipmentSlot.MAINHAND, new ItemStack(Items.TORCH)))));
	}

	static LiteralArgumentBuilder<ServerCommandSource> command() {
		return CommandManager.literal("walker").executes(c -> start(c, true))
			.then(CommandManager.literal("ahead").executes(c -> start(c, true)))
			.then(CommandManager.literal("behind").executes(c -> start(c, false)))
			.then(CommandManager.literal("stop").executes(c -> { stop(c.getSource().getPlayerOrThrow()); return 1; }));
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(StairWalker::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(s -> ALL.clear());
	}

	private static int start(CommandContext<ServerCommandSource> c, boolean ahead) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		stop(player);
		List<Stairwell> wells = Stairwell.around(player.getServerWorld(), player.getPos());
		if (wells.isEmpty()) { c.getSource().sendError(Text.translatable("command.paratech.walker.none")); return 0; }
		Stairwell well = Collections.min(wells, Comparator.comparingDouble(w -> w.toLocal(player.getPos()).horizontalLengthSquared()));
		Vec3d to = well.toWorld(Stairwell.spot(START)), next = well.toWorld(Stairwell.spot(START + 1));
		player.teleport(player.getServerWorld(), to.x, to.y, to.z, Set.of(), yaw(to, next), 20, true);
		ALL.add(new StairWalker(player, well, ahead));
		c.getSource().sendFeedback(() -> Text.translatable("command.paratech.walker." + (ahead ? "ahead" : "behind")), false);
		return 1;
	}

	private static void stop(ServerPlayerEntity player) {
		ALL.removeIf(w -> {
			if (w.viewer != player) return false;
			w.leave();
			return true;
		});
	}

	private static void tick(MinecraftServer server) {
		if (ALL.isEmpty() || server.getTicks() % EVERY != 0) return;
		ALL.removeIf(w -> {
			if (w.walk()) return false;
			w.leave();
			return true;
		});
	}

	/** One update; false once there is nobody to walk with. */
	private boolean walk() {
		if (viewer.isDisconnected() || viewer.isRemoved() || viewer.getServerWorld() != body.getServerWorld()) return false;
		double you = Stairwell.progress(well.toLocal(viewer.getPos()));
		if (Double.isNaN(you)) return false;
		boolean intact = well.intact(viewer.getServerWorld());
		double gap = at - you;
		if (intact) gap = MathHelper.floorMod(gap + Stairwell.LAP / 2, Stairwell.LAP) - Stairwell.LAP / 2; // to the copy you see
		if (gap < (ahead ? GAP : -GAP)) at = Math.min(at + STEP, Stairwell.END);
		if (intact && at >= Stairwell.LOOP) at -= Stairwell.LAP;
		place();
		viewer.networkHandler.sendPacket(EntityPositionSyncS2CPacket.create(body));
		viewer.networkHandler.sendPacket(new EntitySetHeadYawS2CPacket(body, MathHelper.packDegrees(body.getYaw())));
		return true;
	}

	private void place() {
		Vec3d here = well.toWorld(Stairwell.spot(at)), next = well.toWorld(Stairwell.spot(at + 0.4));
		body.refreshPositionAndAngles(here.x, here.y, here.z, yaw(here, next), 0);
		body.setOnGround(true);
	}

	private static float yaw(Vec3d from, Vec3d to) { return (float) Math.toDegrees(Math.atan2(from.x - to.x, to.z - from.z)); }

	private void leave() {
		if (viewer.isDisconnected()) return;
		viewer.networkHandler.sendPacket(new EntitiesDestroyS2CPacket(body.getId()));
		viewer.networkHandler.sendPacket(new PlayerRemoveS2CPacket(List.of(body.getUuid())));
	}
}
