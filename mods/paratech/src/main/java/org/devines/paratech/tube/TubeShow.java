package org.devines.paratech.tube;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.Paratech;

import java.util.List;

/** Tells players near a tube what just went through it, so their game can show it on its way. Only for show: the items have already arrived. */
public final class TubeShow {
	private static final double RANGE = 48;
	/** Longer trips are not shown. */
	static final int MAX_PATH = 256;

	/** An item, the blocks it passes from container to container, and how many ticks to wait before it sets off. */
	public record Trip(ItemStack stack, List<BlockPos> path, int delay) implements CustomPayload {
		public static final Id<Trip> ID = new Id<>(Paratech.id("tube_trip"));
		public static final PacketCodec<RegistryByteBuf, Trip> CODEC = PacketCodec.tuple(ItemStack.PACKET_CODEC, Trip::stack,
			BlockPos.PACKET_CODEC.collect(PacketCodecs.toList(MAX_PATH)), Trip::path, PacketCodecs.VAR_INT, Trip::delay, Trip::new);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	public static void register() { PayloadTypeRegistry.playS2C().register(Trip.ID, Trip.CODEC); }

	static void send(ServerWorld world, Trip trip) {
		if (trip.path.size() > MAX_PATH) return;
		for (ServerPlayerEntity p : PlayerLookup.tracking(world, trip.path.getFirst()))
			if (p.getBlockPos().isWithinDistance(trip.path.getFirst(), RANGE) || p.getBlockPos().isWithinDistance(trip.path.getLast(), RANGE)) ServerPlayNetworking.send(p, trip);
	}

	private TubeShow() {}
}
