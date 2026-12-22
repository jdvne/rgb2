package org.devines.paratech.data;

import com.mojang.serialization.Codec;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.fluid.FluidState;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;
import org.devines.paratech.ModBlocks;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Everything the anomalous data tool can record, and the blocks it is recorded from. Tiers are recorded separately. */
public enum AnomalyData implements StringIdentifiable {
	PERPETUAL_MOTION_1(1), PERPETUAL_MOTION_2(2), FORMATION_1(1), SPATIAL_1(1);

	public static final Codec<AnomalyData> CODEC = StringIdentifiable.createCodec(AnomalyData::values);
	public static final PacketCodec<io.netty.buffer.ByteBuf, AnomalyData> PACKET_CODEC = PacketCodecs.VAR_INT.xmap(i -> values()[Math.floorMod(i, values().length)], AnomalyData::ordinal);

	public final int tier;

	AnomalyData(int tier) { this.tier = tier; }

	@Override public String asString() { return name().toLowerCase(Locale.ROOT); }

	/** "T1 Perpetual Motion". */
	public MutableText text() {
		String id = asString();
		return Text.translatable("data.paratech.tier", tier, Text.translatable("data.paratech." + id.substring(0, id.lastIndexOf('_'))));
	}

	/** The data this block holds, or null. */
	@Nullable
	public static AnomalyData of(BlockState state) {
		if (state.isAir()) return null;
		if (state.isOf(Blocks.SPAWNER)) return FORMATION_1;
		if (state.isOf(ModBlocks.SPATIAL_LOOP)) return SPATIAL_1;
		if (state.isOf(ModBlocks.PERPETUAL_MOTION_GENERATOR_1)) return PERPETUAL_MOTION_2;
		FluidState fluid = state.getFluidState();
		return !fluid.isEmpty() && !fluid.isStill() && fluid.isIn(FluidTags.WATER) ? PERPETUAL_MOTION_1 : null;
	}
}
