package org.devines.paratech.bridge;

import com.mojang.serialization.Codec;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.Rf;

/** The two kinds of bridge, how far each reaches, and what the distance costs. */
public enum BridgeKind implements StringIdentifiable {
	ITEM("item", Rf.ITEM_BRIDGE_REACH), POWER("power", Rf.POWER_BRIDGE_REACH);

	public static final Codec<BridgeKind> CODEC = StringIdentifiable.createCodec(BridgeKind::values);
	public static final PacketCodec<io.netty.buffer.ByteBuf, BridgeKind> PACKET_CODEC = PacketCodecs.indexed(i -> values()[Math.floorMod(i, values().length)], BridgeKind::ordinal);

	private final String id;
	/** The most blocks apart two of them can be. */
	public final int reach;

	BridgeKind(String id, int reach) { this.id = id; this.reach = reach; }

	@Override public String asString() { return id; }

	/** Blocks in a straight line, to the nearest whole one. */
	public static int distance(BlockPos a, BlockPos b) { return (int) Math.min(Integer.MAX_VALUE, Math.round(Math.sqrt(a.getSquaredDistance(b)))); }

	/** RF for one item. */
	public static int itemCost(int distance) { return distance * Rf.ITEM_BRIDGE_PER_BLOCK; }

	/** Thousandths of the power that are lost on the way. */
	public static int loss(int distance) { return Math.min(1_000, distance * Rf.POWER_BRIDGE_LOSS); }
}
