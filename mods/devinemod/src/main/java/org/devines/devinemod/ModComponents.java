package org.devines.devinemod;

import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModComponents {
	/** SPU held by a lithium battery, or by a machine picked up as an item. */
	public static final ComponentType<Integer> ENERGY = Registry.register(Registries.DATA_COMPONENT_TYPE, Identifier.of(DevineMod.MOD_ID, "energy"),
		ComponentType.<Integer>builder().codec(Codec.intRange(0, Integer.MAX_VALUE)).packetCodec(PacketCodecs.VAR_INT).build());

	public static void register() {}

	private ModComponents() {}
}
