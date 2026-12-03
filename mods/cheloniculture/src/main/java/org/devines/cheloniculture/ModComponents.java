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

	public static void register() {}

	private ModComponents() {}
}
