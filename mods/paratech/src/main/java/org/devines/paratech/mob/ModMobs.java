package org.devines.paratech.mob;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.devines.paratech.Paratech;

/** Creatures, and their spawn eggs. */
public final class ModMobs {
	public static final EntityType<Fastfoot> FASTFOOT = fastfoot();
	public static final Item FASTFOOT_SPAWN_EGG = egg("fastfoot_spawn_egg", FASTFOOT);

	public static final EntityType<TypeBlueBeing> TYPE_BLUE_BEING = being();
	public static final Item TYPE_BLUE_BEING_SPAWN_EGG = egg("type_blue_being_spawn_egg", TYPE_BLUE_BEING);
	/** Made of vanilla's crystals and allays, in sounds.json. */
	public static final SoundEvent BEING_AMBIENT = sound("ambient"), BEING_HURT = sound("hurt"), BEING_DEATH = sound("death"), BEING_SAP = sound("sap");

	private static EntityType<Fastfoot> fastfoot() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("fastfoot"));
		// MISC, so vanilla neither counts it toward a mob cap nor spawns it
		return Registry.register(Registries.ENTITY_TYPE, key, EntityType.Builder.<Fastfoot>create(Fastfoot::new, SpawnGroup.MISC).dimensions(1, 2.8f).eyeHeight(2.4f)
			.maxTrackingRange(10).trackingTickInterval(2).disableSaving().dropsNothing().build(key));
	}

	/** A monster like any other to vanilla, but no biome spawns it. Just under three blocks tall, so it fits where three are free. */
	private static EntityType<TypeBlueBeing> being() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("type_blue_being"));
		return Registry.register(Registries.ENTITY_TYPE, key, EntityType.Builder.<TypeBlueBeing>create(TypeBlueBeing::new, SpawnGroup.MONSTER).dimensions(0.7f, 2.95f).eyeHeight(2.6f).maxTrackingRange(8).build(key));
	}

	private static SoundEvent sound(String name) {
		Identifier id = Paratech.id("entity.type_blue_being." + name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
	}

	private static Item egg(String name, EntityType<? extends MobEntity> type) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Paratech.id(name));
		return Registry.register(Registries.ITEM, key, new SpawnEggItem(type, new Item.Settings().registryKey(key)));
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(FASTFOOT, Fastfoot.attributes());
		FabricDefaultAttributeRegistry.register(TYPE_BLUE_BEING, TypeBlueBeing.attributes());
		FastfootSpawner.register();
	}

	private ModMobs() {}
}
