package org.devines.paratech.machine;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.World;
import org.devines.paratech.Paratech;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/** Who is being shown how to build around which Processing Experiment 2 or Iron Heart Core: one at a time for each player, and nobody else sees it. The phantom blocks are drawn by {@code client/BlueprintView}. */
public final class Blueprints {
	/** Show it around here with the trapdoor on this side (an Iron Heart: one of its hollows), or with {@code show} false, nothing any more. */
	public record Blueprint(boolean show, BlockPos pos, Direction door) implements CustomPayload {
		public static final Id<Blueprint> ID = new Id<>(Paratech.id("blueprint"));
		public static final PacketCodec<RegistryByteBuf, Blueprint> CODEC = PacketCodec.tuple(PacketCodecs.BOOLEAN, Blueprint::show, BlockPos.PACKET_CODEC, Blueprint::pos, Direction.PACKET_CODEC, Blueprint::door, Blueprint::new);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	private static final Map<ServerPlayerEntity, GlobalPos> SHOWN = new WeakHashMap<>();

	public static void register() { PayloadTypeRegistry.playS2C().register(Blueprint.ID, Blueprint.CODEC); }

	@Nullable public static GlobalPos shown(ServerPlayerEntity player) { return SHOWN.get(player); }

	public static void show(ServerPlayerEntity player, BlockPos pos, Direction door) {
		SHOWN.put(player, GlobalPos.create(player.getWorld().getRegistryKey(), pos.toImmutable()));
		ServerPlayNetworking.send(player, new Blueprint(true, pos, door));
	}

	public static void hide(ServerPlayerEntity player) { if (SHOWN.remove(player) != null) ServerPlayNetworking.send(player, new Blueprint(false, BlockPos.ORIGIN, Direction.NORTH)); }

	/** For everyone who sees the one around here: it has been built, or its middle is gone. */
	public static void done(World world, BlockPos pos) {
		GlobalPos here = GlobalPos.create(world.getRegistryKey(), pos);
		for (ServerPlayerEntity p : java.util.List.copyOf(SHOWN.keySet())) if (here.equals(SHOWN.get(p))) hide(p);
	}

	private Blueprints() {}
}
