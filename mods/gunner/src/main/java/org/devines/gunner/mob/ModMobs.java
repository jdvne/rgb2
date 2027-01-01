package org.devines.gunner.mob;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnLocationTypes;
import net.minecraft.entity.SpawnRestriction;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.Heightmap;
import org.devines.gunner.Gunner;

public final class ModMobs {
	public static final EntityType<Doglin> DOGLIN = doglin();
	public static final Item DOGLIN_SPAWN_EGG = egg();

	/** No biome spawns it: only an Outpost by day does, by its own structure file. */
	private static EntityType<Doglin> doglin() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Gunner.id("doglin"));
		return Registry.register(Registries.ENTITY_TYPE, key, EntityType.Builder.<Doglin>create(Doglin::new, SpawnGroup.MONSTER).dimensions(0.6f, 1.95f).eyeHeight(1.7f).maxTrackingRange(8).build(key));
	}

	private static Item egg() {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Gunner.id("doglin_spawn_egg"));
		return Registry.register(Registries.ITEM, key, new SpawnEggItem(DOGLIN, new Item.Settings().registryKey(key)));
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(DOGLIN, Doglin.attributes());
		SpawnRestriction.register(DOGLIN, SpawnLocationTypes.ON_GROUND, Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, Doglin::canSpawn);
	}

	private ModMobs() {}
}
