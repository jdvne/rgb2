package org.devines.cheloniculture;

import net.minecraft.component.ComponentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.automation.StoredTurtle;

public final class ModComponents {
	/** The turtle inside a carrier. */
	public static final ComponentType<StoredTurtle> TURTLE = Registry.register(Registries.DATA_COMPONENT_TYPE,
		Identifier.of(Cheloniculture.MOD_ID, "turtle"),
		ComponentType.<StoredTurtle>builder().codec(StoredTurtle.CODEC).packetCodec(PacketCodecs.codec(StoredTurtle.CODEC)).build());

	/** The biome recorded on a biome sample. */
	public static final ComponentType<Identifier> BIOME = Registry.register(Registries.DATA_COMPONENT_TYPE,
		Identifier.of(Cheloniculture.MOD_ID, "biome"),
		ComponentType.<Identifier>builder().codec(Identifier.CODEC).packetCodec(Identifier.PACKET_CODEC).build());

	/** The parents of a turtle egg item: dug out of a nest or ruin, or picked up with silk touch (see world.NestEggs). */
	public static final ComponentType<Clutch.Parents> PARENTS = Registry.register(Registries.DATA_COMPONENT_TYPE,
		Identifier.of(Cheloniculture.MOD_ID, "parents"),
		ComponentType.<Clutch.Parents>builder().codec(Clutch.Parents.CODEC).packetCodec(PacketCodecs.codec(Clutch.Parents.CODEC)).build());

	/** Set on nest and ruin eggs: nobody knows the parents, so they show as "???" (bred eggs name theirs). */
	public static final ComponentType<Boolean> WILD = Registry.register(Registries.DATA_COMPONENT_TYPE,
		Identifier.of(Cheloniculture.MOD_ID, "wild"),
		ComponentType.<Boolean>builder().codec(com.mojang.serialization.Codec.BOOL).packetCodec(PacketCodecs.BOOLEAN).build());

	public static void register() {}

	private ModComponents() {}
}
