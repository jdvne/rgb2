package org.devines.paratech.mob;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import org.devines.paratech.Paratech;

/** Creatures, and their spawn eggs. */
public final class ModMobs {
	public static final EntityType<Fastfoot> FASTFOOT = fastfoot();
	public static final Item FASTFOOT_SPAWN_EGG = egg("fastfoot_spawn_egg", FASTFOOT);

	private static EntityType<Fastfoot> fastfoot() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("fastfoot"));
		// MISC, so vanilla neither counts it toward a mob cap nor spawns it
		return Registry.register(Registries.ENTITY_TYPE, key, EntityType.Builder.<Fastfoot>create(Fastfoot::new, SpawnGroup.MISC).dimensions(1, 2.8f).eyeHeight(2.4f)
			.maxTrackingRange(10).trackingTickInterval(2).disableSaving().dropsNothing().build(key));
	}

	private static Item egg(String name, EntityType<Fastfoot> type) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Paratech.id(name));
		return Registry.register(Registries.ITEM, key, new SpawnEggItem(type, new Item.Settings().registryKey(key)));
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(FASTFOOT, Fastfoot.attributes());
		FastfootSpawner.register();
	}

	private ModMobs() {}
}
