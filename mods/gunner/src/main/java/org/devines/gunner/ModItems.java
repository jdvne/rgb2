package org.devines.gunner;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SpecialCraftingRecipe;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.text.Text;
import org.devines.gunner.item.GrenadeEntity;
import org.devines.gunner.item.GrenadeItem;
import org.devines.gunner.item.ArmorPieceItem;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.item.SatchelItem;
import org.devines.gunner.mob.ModMobs;
import org.devines.gunner.recipe.SilencerRecipe;
import org.devines.gunner.shoot.Bullet;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

public final class ModItems {
	public static final Item RAW_LEAD = part("raw_lead"), LEAD_INGOT = part("lead_ingot"), LEAD_NUGGET = part("lead_nugget"), LEAD_DUST = part("lead_dust");
	/** What guns are put together from, in the order they are made. */
	public static final List<Item> PARTS = Stream.of("gun_stock", "short_barrel", "long_barrel", "trigger", "receiver", "magazine", "cylinder", "scope").map(ModItems::part).toList();
	/** Crafted onto a gun, and off it ({@link SilencerRecipe}). */
	public static final Item SILENCER = part("silencer");
	public static final Item LEAD_BULLETS = part("lead_bullets"), COPPER_CASINGS = part("copper_casings");
	public static final Map<Ammo, Item> AMMO = all(Ammo.class, a -> part(a.id));
	public static final Item FRAG_GRENADE = register("frag_grenade", GrenadeItem::new), IMPACT_GRENADE = register("impact_grenade", GrenadeItem::new);
	public static final TagKey<Item> GUN_REPAIR = TagKey.of(RegistryKeys.ITEM, Gunner.id("repairs_guns"));
	public static final Map<Gun, Item> GUNS = all(Gun.class, g -> register(g.id, s -> new GunItem(g, settings(g, s))));

	public static final EntityType<GrenadeEntity> GRENADE = Registry.register(Registries.ENTITY_TYPE, Gunner.id("grenade"),
		EntityType.Builder.<GrenadeEntity>create(GrenadeEntity::new, SpawnGroup.MISC).dimensions(0.25f, 0.25f).maxTrackingRange(6).trackingTickInterval(5)
			.build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Gunner.id("grenade"))));

	/** Woven of string round carbon steel: what armor is made of, and mended with. */
	public static final Item BALLISTIC_FABRIC = part("ballistic_fabric");
	public static final Map<Armor, Item> ARMOR = all(Armor.class, a -> register(a.id, s -> new ArmorPieceItem(a, s)));

	/** Holds ammunition, and guns load from it. */
	public static final Item AMMUNITION_SATCHEL = register("ammunition_satchel", SatchelItem::new);

	/** Never spawned ({@link Bullet}). */
	public static final EntityType<Bullet> BULLET = Registry.register(Registries.ENTITY_TYPE, Gunner.id("bullet"),
		EntityType.Builder.<Bullet>create(Bullet::new, SpawnGroup.MISC).dimensions(0.1f, 0.1f).disableSaving().disableSummon().build(RegistryKey.of(RegistryKeys.ENTITY_TYPE, Gunner.id("bullet"))));

	public static final RecipeSerializer<SilencerRecipe> SILENCER_RECIPE = Registry.register(Registries.RECIPE_SERIALIZER, Gunner.id("crafting_special_silencer"),
		new SpecialCraftingRecipe.SpecialRecipeSerializer<>(SilencerRecipe::new));

	private static Item.Settings settings(Gun gun, Item.Settings s) {
		s.maxDamage(gun.stats.durability()).enchantable(12).repairable(GUN_REPAIR).component(ModData.AMMO, 0);
		if (gun == Gun.LIGHT_MACHINE_GUN) s.attributeModifiers(AttributeModifiersComponent.builder().add(EntityAttributes.MOVEMENT_SPEED,
			new EntityAttributeModifier(Gunner.id("heavy"), -Tuning.HEAVY_SLOWDOWN, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE), AttributeModifierSlot.MAINHAND).build());
		return s;
	}

	private static <K extends Enum<K>> Map<K, Item> all(Class<K> kinds, Function<K, Item> item) {
		Map<K, Item> out = new EnumMap<>(kinds);
		for (K k : kinds.getEnumConstants()) out.put(k, item.apply(k));
		return Collections.unmodifiableMap(out);
	}

	private static Item part(String name) { return register(name, Item::new); }

	private static Item register(String name, Function<Item.Settings, Item> factory) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Gunner.id(name));
		return Registry.register(Registries.ITEM, key, factory.apply(new Item.Settings().registryKey(key)));
	}

	static void register() {
		Registry.register(Registries.ITEM_GROUP, Gunner.id("gunner"), FabricItemGroup.builder()
			.icon(() -> new ItemStack(Gun.REVOLVER.item()))
			.displayName(Text.translatable("itemGroup.gunner"))
			.entries((context, e) -> {
				GUNS.values().forEach(e::add);
				e.add(SILENCER);
				ARMOR.values().forEach(e::add);
				AMMO.values().forEach(e::add);
				e.add(AMMUNITION_SATCHEL);
				e.add(FRAG_GRENADE); e.add(IMPACT_GRENADE);
				e.add(LEAD_BULLETS); e.add(COPPER_CASINGS);
				PARTS.forEach(e::add);
				e.add(BALLISTIC_FABRIC);
				e.add(ModBlocks.LEAD_ORE); e.add(ModBlocks.DEEPSLATE_LEAD_ORE);
				for (Item i : new Item[]{RAW_LEAD, LEAD_INGOT, LEAD_NUGGET, LEAD_DUST}) e.add(i);
				e.add(ModBlocks.LEAD_BLOCK);
				e.add(ModMobs.DOGLIN_SPAWN_EGG);
			}).build());
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(e -> e.addAfter(Items.DEEPSLATE_COPPER_ORE, ModBlocks.LEAD_ORE, ModBlocks.DEEPSLATE_LEAD_ORE));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> {
			e.addAfter(Items.RAW_COPPER, RAW_LEAD);
			e.addAfter(Items.COPPER_INGOT, LEAD_INGOT, LEAD_DUST);
			e.addAfter(Items.IRON_NUGGET, LEAD_NUGGET);
		});
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.SPAWN_EGGS).register(e -> e.add(ModMobs.DOGLIN_SPAWN_EGG));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(e -> {
			GUNS.values().forEach(e::add);
			AMMO.values().forEach(e::add);
			e.add(AMMUNITION_SATCHEL);
			ARMOR.values().forEach(e::add);
			e.add(FRAG_GRENADE); e.add(IMPACT_GRENADE);
		});
	}

	private ModItems() {}
}
