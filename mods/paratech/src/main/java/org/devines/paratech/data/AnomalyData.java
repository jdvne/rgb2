package org.devines.paratech.data;

import com.mojang.serialization.Codec;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.mob.Monster;
import net.minecraft.fluid.FluidState;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.StringIdentifiable;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.machine.PerpetualMotionBlock;
import org.devines.paratech.machine.ProcessingExperimentBlock;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.mob.TypeBlueBeing;
import org.devines.paratech.thaumaturgy.OrangeMote;
import org.devines.paratech.world.GatewayResidue;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Everything the anomalous data tool can record, and what it is recorded from. A higher tier stands in for the lower ones of its kind. */
public enum AnomalyData implements StringIdentifiable {
	PERPETUAL_MOTION_1, PERPETUAL_MOTION_2, PERPETUAL_MOTION_3, PERPETUAL_MOTION_4, PERPETUAL_MOTION_5, PERPETUAL_MOTION_6, PERPETUAL_MOTION_7, PERPETUAL_MOTION_8, PERPETUAL_MOTION_9, FORMATION_1, SPATIAL_1, SPATIAL_2, PROCESSING_1, PROCESSING_2, THAUMATURGY_1, THAUMATURGY_2, THAUMATURGY_3, NULL_1, MONSTER_1, MONSTER_2, MONSTER_3, MEMETICS_1, MEMETICS_2;

	public static final Codec<AnomalyData> CODEC = StringIdentifiable.createCodec(AnomalyData::values);
	public static final PacketCodec<io.netty.buffer.ByteBuf, AnomalyData> PACKET_CODEC = PacketCodecs.VAR_INT.xmap(i -> values()[Math.floorMod(i, values().length)], AnomalyData::ordinal);
	/** Hostile mobs worth more than T1 Monster data. */
	static final TagKey<EntityType<?>> TIER_2 = TagKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("monster_data_2")), TIER_3 = TagKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("monster_data_3"));

	public final int tier;
	private final String kind;

	AnomalyData() {
		String id = name().toLowerCase(Locale.ROOT);
		int cut = id.lastIndexOf('_');
		kind = id.substring(0, cut);
		tier = Integer.parseInt(id.substring(cut + 1));
	}

	@Override public String asString() { return name().toLowerCase(Locale.ROOT); }

	/** What it is data of, whatever the tier. */
	public String kind() { return kind; }

	/** Whether this does for {@code other}: the same kind, and at least its tier. */
	public boolean covers(AnomalyData other) { return kind.equals(other.kind) && tier >= other.tier; }

	/** Whether what is at hand does for everything that is needed: each kind on its own, all of them together. */
	public static boolean coversAll(List<AnomalyData> have, List<AnomalyData> needed) { return needed.stream().allMatch(n -> have.stream().anyMatch(d -> d.covers(n))); }

	/** "T1 Perpetual Motion". */
	public MutableText text() { return Text.translatable("data.paratech.tier", tier, Text.translatable("data.paratech." + kind)); }

	/** The data this block holds, or null. */
	@Nullable
	public static AnomalyData of(BlockState state) {
		if (state.isAir()) return null;
		if (state.isOf(Blocks.SPAWNER)) return FORMATION_1;
		if (state.isOf(ModBlocks.SPATIAL_LOOP) || state.isOf(Blocks.END_GATEWAY)) return SPATIAL_1;
		if (state.isOf(Blocks.ENCHANTING_TABLE) || state.isOf(Blocks.BREWING_STAND)) return THAUMATURGY_1;
		if (state.getBlock() instanceof PerpetualMotionBlock generator) return generator.data;
		if (state.isOf(ModBlocks.PROCESSING_EXPERIMENT)) return state.get(ProcessingExperimentBlock.STAGE) == ProcessingExperimentBlock.Stage.SOURCE ? PROCESSING_1 : null;
		if (state.isOf(ModBlocks.MEKHANITE_BLOCK)) return PROCESSING_2;
		if (state.getBlock() instanceof GlyphBlock glyph && glyph.hazard.hazardClass == 'E') return MEMETICS_2;
		if (state.getBlock() instanceof GlyphBlock || state.isOf(ModBlocks.OBELISK_GLYPH)) return MEMETICS_1;
		FluidState fluid = state.getFluidState();
		return !fluid.isEmpty() && !fluid.isStill() && fluid.isIn(FluidTags.WATER) ? PERPETUAL_MOTION_1 : null;
	}

	/** The data this creature, or whatever a gateway left behind, holds; or null. */
	@Nullable
	public static AnomalyData of(Entity entity) {
		if (entity instanceof EnderDragonPart part) return of(part.owner);
		if (!entity.isAlive()) return null;
		if (entity instanceof GatewayResidue) return SPATIAL_2;
		if (entity instanceof TypeBlueBeing) return THAUMATURGY_2;
		if (entity instanceof OrangeMote) return THAUMATURGY_3;
		if (entity.getType().isIn(TIER_3)) return MONSTER_3;
		if (entity.getType().isIn(TIER_2)) return MONSTER_2;
		return entity instanceof Monster ? MONSTER_1 : null;
	}
}
