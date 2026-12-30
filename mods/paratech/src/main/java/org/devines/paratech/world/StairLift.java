package org.devines.paratech.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.mixin.TeleportAccessor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * How the endless staircase lifts a player without a hitch, however far away their game is from the server. A player's own game sees them
 * touch the loop first. At the end of that tick, when the server has been sent where they are, it moves them up by itself
 * ({@code client/OwnLift}) and says so with {@link Lifted}. The server takes its word only if it has them in the loop too, and then moves
 * them up as well, before it reads their next step: nobody is teleported, and nothing has to be confirmed.
 *
 * <p>If the word doesn't come within {@link #GRACE} ticks of a touch, or isn't true, the server puts them where they belong. It names the height
 * and not the difference, so a player whose game moved them after all doesn't rise twice, and it does nothing while a teleport is unconfirmed:
 * lifts that add up once took players into the sky.
 */
public final class StairLift {
	/** Ticks from a player's touch of the loop, as the server sees it, until it lifts them without waiting any longer. Their word follows the step right behind, so distance doesn't matter. */
	public static final int GRACE = 10;
	/** How much further from the loop than touching it the server may have them: a game doesn't report the last fraction of a millimeter. */
	private static final double SLACK = 0.01;

	/** "I have just moved myself up one turn." */
	public record Lifted() implements CustomPayload {
		public static final Id<Lifted> ID = new Id<>(Paratech.id("stair_lifted"));
		public static final PacketCodec<RegistryByteBuf, Lifted> CODEC = PacketCodec.unit(new Lifted());
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** Those who have touched the loop, and ticks left for their word. */
	private static final Map<ServerPlayerEntity, Integer> WAITING = new HashMap<>();

	public static void register() {
		PayloadTypeRegistry.playC2S().register(Lifted.ID, Lifted.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Lifted.ID, (lifted, context) -> lifted(context.player()));
		ServerTickEvents.END_SERVER_TICK.register(server -> tick());
	}

	/** Whether the loop would lift them where they are: they touch it, and there is room one turn up. Only blocks count: whoever stands up there must not stop the loop. */
	public static boolean lifts(PlayerEntity player, double slack) {
		if (player.isSpectator() || player.hasVehicle() || !player.isAlive()) return false;
		Box box = player.getBoundingBox().expand(slack);
		for (BlockPos p : BlockPos.iterate(BlockPos.ofFloored(box.minX, box.minY, box.minZ), BlockPos.ofFloored(box.maxX, box.maxY, box.maxZ)))
			if (player.getWorld().getBlockState(p).isOf(ModBlocks.SPATIAL_LOOP) && box.intersects(new Box(p))) return room(player);
		return false;
	}

	private static boolean room(PlayerEntity player) { return player.getWorld().isBlockSpaceEmpty(player, player.getBoundingBox().offset(0, StaircaseLayout.PERIOD, 0)); }

	private static boolean unconfirmed(ServerPlayerEntity player) { return ((TeleportAccessor) player.networkHandler).paratech$pendingTeleport() != null; }

	/** The server has them in the loop. */
	static void touched(ServerPlayerEntity player) {
		if (!unconfirmed(player) && lifts(player, 0)) WAITING.putIfAbsent(player, GRACE);
	}

	/** Their game says it has lifted them. */
	public static void lifted(ServerPlayerEntity player) {
		WAITING.remove(player);
		// where they really are is on its way to them, and undoes whatever their game did
		if (unconfirmed(player)) return;
		if (!lifts(player, SLACK)) { put(player, player.getPos()); return; }
		player.setPosition(player.getPos().add(0, StaircaseLayout.PERIOD, 0));
		// from here on their steps are measured from up there
		player.networkHandler.syncWithPlayerPosition();
		PackCore.signal("paratech:looped");
	}

	/** Lift those whose game has kept silent, if they are at the loop or past it. */
	public static void tick() {
		for (Iterator<Map.Entry<ServerPlayerEntity, Integer>> i = WAITING.entrySet().iterator(); i.hasNext(); ) {
			var e = i.next();
			ServerPlayerEntity player = e.getKey();
			if (e.setValue(e.getValue() - 1) > 1) continue;
			i.remove();
			if (player.isRemoved() || !player.isAlive() || player.isSpectator() || player.hasVehicle() || unconfirmed(player) || !room(player) || !past(player)) continue;
			put(player, player.getPos().add(0, StaircaseLayout.PERIOD, 0));
			PackCore.signal("paratech:looped");
		}
	}

	private static boolean past(ServerPlayerEntity player) {
		return Stairwell.around(player.getServerWorld(), player.getPos()).stream().anyMatch(w -> Stairwell.progress(w.toLocal(player.getPos())) > Stairwell.LOOP - 1);
	}

	/** A teleport that leaves their view and speed alone. */
	private static void put(ServerPlayerEntity player, Vec3d to) {
		player.networkHandler.requestTeleport(new PlayerPosition(to, Vec3d.ZERO, 0, 0), PositionFlag.combine(PositionFlag.DELTA, PositionFlag.ROT));
	}

	private StairLift() {}
}
