package org.devines.paratech;

import com.mojang.serialization.Codec;
import net.minecraft.component.ComponentType;
import net.minecraft.item.Item;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import org.devines.paratech.bridge.LinkingToolItem;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.Processed;

import java.util.List;

public final class ModComponents {
	/** RF held by a battery, or by a machine picked up as an item. */
	public static final ComponentType<Integer> ENERGY = Registry.register(Registries.DATA_COMPONENT_TYPE, Paratech.id("energy"),
		ComponentType.<Integer>builder().codec(Codec.intRange(0, Integer.MAX_VALUE)).packetCodec(PacketCodecs.VAR_INT).build());
	/** What an anomalous data tool has recorded. */
	public static final ComponentType<List<AnomalyData>> DATA = Registry.register(Registries.DATA_COMPONENT_TYPE, Paratech.id("data"),
		ComponentType.<List<AnomalyData>>builder().codec(AnomalyData.CODEC.listOf()).packetCodec(AnomalyData.PACKET_CODEC.collect(PacketCodecs.toList())).build());
	/** No longer used: a broken processing experiment keeps nothing. Still registered, so items saved with it can be loaded. */
	public static final ComponentType<Processed> PROCESSED = Registry.register(Registries.DATA_COMPONENT_TYPE, Paratech.id("processed"),
		ComponentType.<Processed>builder().codec(Processed.CODEC).packetCodec(Processed.PACKET_CODEC).build());
	/** The items a tube filter lets through. */
	public static final ComponentType<List<Item>> FILTER = Registry.register(Registries.DATA_COMPONENT_TYPE, Paratech.id("filter"),
		ComponentType.<List<Item>>builder().codec(Registries.ITEM.getCodec().listOf()).packetCodec(PacketCodecs.registryValue(RegistryKeys.ITEM).collect(PacketCodecs.toList())).build());

	/** The bridge a linking tool was used on first. */
	public static final ComponentType<LinkingToolItem.First> LINK = Registry.register(Registries.DATA_COMPONENT_TYPE, Paratech.id("link"),
		ComponentType.<LinkingToolItem.First>builder().codec(LinkingToolItem.First.CODEC).packetCodec(LinkingToolItem.First.PACKET_CODEC).build());

	/** No longer used: worms from before their clock was hidden still have it, and lose it on a player or the ground. Without it those stacks would fail to load. */
	public static final ComponentType<Integer> WORM_AGE = Registry.register(Registries.DATA_COMPONENT_TYPE, Paratech.id("worm_age"),
		ComponentType.<Integer>builder().codec(Codec.intRange(0, Integer.MAX_VALUE)).packetCodec(PacketCodecs.VAR_INT).build());

	public static void register() {}

	private ModComponents() {}
}
