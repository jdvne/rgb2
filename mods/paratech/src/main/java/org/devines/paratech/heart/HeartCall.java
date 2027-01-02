package org.devines.paratech.heart;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import org.devines.paratech.Paratech;

/**
 * An Iron Heart that hasn't been hurt for too long calls whoever is near: said again every {@link #EVERY} ticks while it does, so that a player's game stops by itself when it no longer
 * hears it (unloaded, too far away); and once with {@code calls} false when it stops. The player's own game does the rest: the droning, and the walking.
 */
public record HeartCall(BlockPos core, boolean calls) implements CustomPayload {
	public static final Id<HeartCall> ID = new Id<>(Paratech.id("heart_call"));
	public static final PacketCodec<RegistryByteBuf, HeartCall> CODEC = PacketCodec.tuple(BlockPos.PACKET_CODEC, HeartCall::core, PacketCodecs.BOOLEAN, HeartCall::calls, HeartCall::new);
	/** Ticks between two, and how long one lasts. */
	public static final int EVERY = 10, LASTS = 30;
	/** Blocks from its middle, along each axis, at which one has arrived. */
	public static final double ARRIVED = 3.9;

	@Override public Id<? extends CustomPayload> getId() { return ID; }

	/** Which keys, so to speak, walk a player who looks this way (in degrees) so many blocks along x and z: sideways (left is positive) and forward. Null when there. */
	public static float[] steer(double dx, double dz, float yaw) {
		if (Math.max(Math.abs(dx), Math.abs(dz)) <= ARRIVED) return null;
		double far = Math.hypot(dx, dz);
		float sin = MathHelper.sin(yaw * MathHelper.RADIANS_PER_DEGREE), cos = MathHelper.cos(yaw * MathHelper.RADIANS_PER_DEGREE);
		return new float[]{(float) ((dx * cos + dz * sin) / far), (float) ((dz * cos - dx * sin) / far)};
	}
}
