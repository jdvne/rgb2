package org.devines.rubies;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import org.devines.packcore.Power;

public final class ModComponents {
	/**
	 * How energy is saved: {@code {rf: 420}}. A bare number is from when these items counted in SPU, and is read as that many
	 * SPU. What is written always has the new shape, so nothing can be converted twice, wherever the item was lying.
	 */
	public static final Codec<Integer> ENERGY_CODEC = Codec.either(Codec.intRange(0, Integer.MAX_VALUE).fieldOf("rf").codec(), Codec.intRange(0, Integer.MAX_VALUE))
		.xmap(saved -> saved.map(rf -> rf, ModComponents::fromOldSpu), Either::left);

	/** RF held by a lithium battery, or by a machine picked up as an item. */
	public static final ComponentType<Integer> ENERGY = Registry.register(Registries.DATA_COMPONENT_TYPE, Identifier.of(Rubies.MOD_ID, "energy"),
		ComponentType.<Integer>builder().codec(ENERGY_CODEC).packetCodec(PacketCodecs.VAR_INT).build());

	/** RF for an amount saved in SPU. */
	public static int fromOldSpu(int spu) { return (int) Math.clamp((long) spu * Power.RF_PER_SPU, 0, Integer.MAX_VALUE); }

	public static void register() {}

	private ModComponents() {}
}
