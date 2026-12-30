package org.devines.paratech.bridge;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Tells whoever holds a Linking Tool which links pass near them, so their game can draw them. Read from {@link Bridges}, so neither end has to be loaded. */
public final class BridgeTrails {
	/** Blocks around the player in which a trail shows; the most of them; and ticks between looks. */
	public static final double RANGE = 64;
	public static final int MAX = 64, INTERVAL = 5;

	public record Trail(BlockPos a, BlockPos b, BridgeKind kind) {
		static final PacketCodec<RegistryByteBuf, Trail> CODEC = PacketCodec.tuple(BlockPos.PACKET_CODEC, Trail::a, BlockPos.PACKET_CODEC, Trail::b, BridgeKind.PACKET_CODEC, Trail::kind, Trail::new);
	}

	/** All the links to draw, in place of those sent before. */
	public record Trails(List<Trail> trails) implements CustomPayload {
		public static final Id<Trails> ID = new Id<>(Paratech.id("bridge_trails"));
		public static final PacketCodec<RegistryByteBuf, Trails> CODEC = Trail.CODEC.collect(PacketCodecs.toList(MAX)).xmap(Trails::new, Trails::trails);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** What each player was sent last. */
	private static final Map<ServerPlayerEntity, List<Trail>> SENT = new WeakHashMap<>();

	public static void register() {
		PayloadTypeRegistry.playS2C().register(Trails.ID, Trails.CODEC);
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			if (world.getTime() % INTERVAL == 0) for (ServerPlayerEntity p : world.getPlayers()) {
				List<Trail> now = shownTo(world, p);
				if (!now.equals(SENT.getOrDefault(p, List.of()))) {
					SENT.put(p, now);
					ServerPlayNetworking.send(p, new Trails(now));
				}
			}
		});
	}

	public static boolean holdsTool(PlayerEntity player) { return player.getMainHandStack().isOf(ModItems.LINKING_TOOL) || player.getOffHandStack().isOf(ModItems.LINKING_TOOL); }

	/** The links passing near a player who holds the tool; none for anybody else. */
	public static List<Trail> shownTo(ServerWorld world, PlayerEntity player) { return holdsTool(player) ? Bridges.of(world).near(player.getPos(), RANGE, MAX) : List.of(); }

	/** The part of the line from {@code a} to {@code b} within {@code range} of a point, as shares of its length, or null if there is none. */
	public static double @Nullable [] clip(Vec3d a, Vec3d b, Vec3d point, double range) {
		Vec3d way = b.subtract(a);
		double length = way.length();
		if (length < 1.0E-6) return null;
		double nearest = point.subtract(a).dotProduct(way) / length, off = a.add(way.multiply(nearest / length)).squaredDistanceTo(point);
		if (off >= range * range) return null;
		double half = Math.sqrt(range * range - off), from = Math.max(0, nearest - half), to = Math.min(length, nearest + half);
		return from < to ? new double[]{from / length, to / length} : null;
	}

	private BridgeTrails() {}
}
