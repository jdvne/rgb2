package org.devines.eateverything;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.item.consume.TeleportRandomlyConsumeEffect;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.AnyOfLootCondition;
import net.minecraft.loot.condition.EntityPropertiesLootCondition;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.function.EnchantedCountIncreaseLootFunction;
import net.minecraft.loot.function.FurnaceSmeltLootFunction;
import net.minecraft.loot.function.SetCountLootFunction;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraft.predicate.NumberRange;
import net.minecraft.predicate.entity.EntityEquipmentPredicate;
import net.minecraft.predicate.entity.EntityFlagsPredicate;
import net.minecraft.predicate.entity.EntityPredicate;
import net.minecraft.predicate.item.EnchantmentPredicate;
import net.minecraft.predicate.item.EnchantmentsPredicate;
import net.minecraft.predicate.item.ItemPredicate;
import net.minecraft.predicate.item.ItemSubPredicateTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EnchantmentTags;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Every food: the animal meats (raw and cooked), the coleslaw ingredients and coleslaw itself, their creative tab, and
 * the mob drops. {@link #DROPS} is the one table of which animal drops what; {@link #COOKS} pairs each raw food with what
 * a furnace, smoker or campfire makes of it (the recipes are JSON, and a mob killed while burning drops the cooked one).
 */
public final class ModFoods {
	/** Effect lengths: raw food's (mostly bad) effects last 3 seconds, cooked food's (good) ones 10. */
	public static final int RAW = 60, COOKED = 200;
	/** Mead's three effects last this long. */
	public static final int MEAD_TICKS = 600;

	/** In creative-tab order. */
	static final List<Item> ALL = new ArrayList<>();

	// ---- sea ----
	public static final Item RAW_SQUID = food("raw_squid", 1, 0.04f);
	public static final Item CALAMARI = food("calamari", 5, 0.6f);
	public static final Item RAW_GLOW_SQUID = food("raw_glow_squid", 1, 0.04f, effect(StatusEffects.GLOWING, RAW, 1f));
	public static final Item GLOW_CALAMARI = food("glow_calamari", 5, 0.6f, effect(StatusEffects.NIGHT_VISION, COOKED, 1f));
	public static final Item RAW_DOLPHIN = food("raw_dolphin", 3, 0.3f);
	public static final Item COOKED_DOLPHIN = food("cooked_dolphin", 7, 0.8f, effect(StatusEffects.DOLPHINS_GRACE, COOKED, 1f));
	public static final Item RAW_TURTLE = food("raw_turtle", 2, 0.3f);
	/** Raw turtle cooks right in its shell into soup. */
	public static final Item TURTLE_SOUP = food("turtle_soup", 6, 0.7f, effect(StatusEffects.WATER_BREATHING, COOKED, 1f));
	public static final Item RAW_AXOLOTL = food("raw_axolotl", 1, 0.1f);
	public static final Item COOKED_AXOLOTL = food("cooked_axolotl", 4, 0.6f, effect(StatusEffects.REGENERATION, COOKED, 1f));
	public static final Item FROG_LEGS = food("frog_legs", 2, 0.3f);
	public static final Item COOKED_FROG_LEGS = food("cooked_frog_legs", 5, 0.6f, effect(StatusEffects.JUMP_BOOST, COOKED, 1f));

	// ---- birds and small things ----
	public static final Item RAW_PARROT = food("raw_parrot", 3, 0.18f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item COOKED_PARROT = food("cooked_parrot", 6, 0.6f);
	public static final Item RAW_BAT = food("raw_bat", 1, 0.1f, effect(StatusEffects.HUNGER, RAW, 0.5f), effect(StatusEffects.POISON, RAW, 0.2f));
	/** Crafted: raw bat, a brown mushroom and a bowl (raw bat doesn't cook on its own). */
	public static final Item BAT_SOUP = register("bat_soup", new Item.Settings().maxCount(1).useRemainder(Items.BOWL)
		.food(new FoodComponent.Builder().nutrition(6).saturationModifier(0.6f).build()));
	public static final Item RAW_BEE = food("raw_bee", 1, 0.1f, effect(StatusEffects.POISON, RAW, 0.4f));
	public static final Item ROASTED_BEE = food("roasted_bee", 2, 0.4f);
	public static final Item RAW_SILVERFISH = food("raw_silverfish", 1, 0.1f, effect(StatusEffects.HUNGER, RAW, 0.5f));
	public static final Item FRIED_SILVERFISH = food("fried_silverfish", 3, 0.4f);
	/** Eaten raw only: it teleports you like chorus fruit. */
	public static final Item ENDERMITE = register("endermite", new Item.Settings().food(
		new FoodComponent.Builder().nutrition(2).saturationModifier(0.2f).alwaysEdible().build(),
		ConsumableComponents.food().consumeEffect(new TeleportRandomlyConsumeEffect()).build()));
	public static final Item SPIDER_LEG = food("spider_leg", 2, 0.2f, effect(StatusEffects.POISON, RAW, 0.4f));
	public static final Item COOKED_SPIDER_LEG = food("cooked_spider_leg", 5, 0.6f);

	// ---- land animals ----
	public static final Item RAW_FOX = food("raw_fox", 2, 0.3f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item COOKED_FOX = food("cooked_fox", 6, 0.6f);
	public static final Item RAW_CAT = food("raw_cat", 2, 0.3f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item COOKED_CAT = food("cooked_cat", 5, 0.6f);
	public static final Item RAW_WOLF = food("raw_wolf", 2, 0.3f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item COOKED_WOLF = food("cooked_wolf", 6, 0.7f);
	public static final Item RAW_GOAT = food("raw_goat", 2, 0.3f);
	public static final Item ROAST_GOAT = food("roast_goat", 6, 0.8f);
	public static final Item RAW_LLAMA = food("raw_llama", 2, 0.3f);
	public static final Item COOKED_LLAMA = food("cooked_llama", 6, 0.8f);
	public static final Item RAW_HORSE = food("raw_horse", 3, 0.3f);
	public static final Item HORSE_STEAK = food("horse_steak", 8, 0.8f);
	public static final Item RAW_CAMEL_HUMP = food("raw_camel_hump", 3, 0.3f);
	public static final Item ROAST_CAMEL_HUMP = food("roast_camel_hump", 9, 0.7f);
	public static final Item RAW_ARMADILLO = food("raw_armadillo", 2, 0.3f);
	public static final Item COOKED_ARMADILLO = food("cooked_armadillo", 6, 0.7f, effect(StatusEffects.RESISTANCE, COOKED, 1f));
	public static final Item RAW_PANDA = food("raw_panda", 3, 0.3f);
	public static final Item COOKED_PANDA = food("cooked_panda", 8, 0.8f);
	public static final Item RAW_BEAR = food("raw_bear", 3, 0.3f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item BEAR_STEAK = food("bear_steak", 8, 0.8f);
	public static final Item RAW_SNIFFER = food("raw_sniffer", 3, 0.3f);
	public static final Item SNIFFER_ROAST = food("sniffer_roast", 10, 0.8f);
	public static final Item RAW_RAVAGER = food("raw_ravager", 4, 0.3f);
	public static final Item RAVAGER_ROAST = food("ravager_roast", 12, 0.8f);
	/** Off a villager (a Testificate, in their first days). */
	public static final Item RAW_TESTIFIBRISKET = food("raw_testifibrisket", 3, 0.3f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item TESTIFIBRISKET = food("testifibrisket", 8, 0.8f);
	/** Off an illager: salted, so it keeps you full a little longer. */
	public static final Item RAW_BRINED_TESTIFIBRISKET = food("raw_brined_testifibrisket", 3, 0.4f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item BRINED_TESTIFIBRISKET = food("brined_testifibrisket", 8, 0.9f);
	/** Off another player, or your own corpse. */
	public static final Item RAW_PLAYER = food("raw_player", 3, 0.3f, effect(StatusEffects.HUNGER, RAW, 0.3f));
	public static final Item COOKED_PLAYER = food("cooked_player", 8, 0.8f);
	/** Striders live in lava: their meat comes off already cooked. */
	public static final Item SEARED_STRIDER = food("seared_strider", 6, 0.6f, effect(StatusEffects.FIRE_RESISTANCE, COOKED, 1f));

	// ---- coleslaw and what goes in it ----
	public static final Item CABBAGE = food("cabbage", 3, 0.4f);
	public static final Item PEPPERCORNS = register("peppercorns", new Item.Settings());
	/** Pressed from 3 pumpkin or melon seeds into a bottle. */
	public static final Item OIL = register("oil", new Item.Settings().maxCount(16).recipeRemainder(Items.GLASS_BOTTLE));
	public static final Item MAYONNAISE = register("mayonnaise", new Item.Settings().maxCount(16).recipeRemainder(Items.GLASS_BOTTLE));
	public static final Item MUSTARD = register("mustard", new Item.Settings().maxCount(16).recipeRemainder(Items.GLASS_BOTTLE));
	/** Brewed into honey bottles (mead) and mead (vinegar). Crafted from sugar and a mushroom: yeast is a fungus that eats sugar. */
	public static final Item YEAST = register("yeast", new Item.Settings());
	/** Brewed: honey bottle + yeast. Strength, Speed and Weakness at once. */
	public static final Item MEAD = register("mead", new Item.Settings().maxCount(16).recipeRemainder(Items.GLASS_BOTTLE).useRemainder(Items.GLASS_BOTTLE)
		.food(new FoodComponent.Builder().nutrition(2).saturationModifier(0.1f).alwaysEdible().build(), ConsumableComponents.drink()
			.consumeSeconds(2f).sound(net.minecraft.sound.SoundEvents.ITEM_HONEY_BOTTLE_DRINK)
			.consumeEffect(new ApplyEffectsConsumeEffect(List.of(new StatusEffectInstance(StatusEffects.STRENGTH, MEAD_TICKS, 0),
				new StatusEffectInstance(StatusEffects.SPEED, MEAD_TICKS, 0), new StatusEffectInstance(StatusEffects.WEAKNESS, MEAD_TICKS, 0)))).build()));
	/** Brewed: mead + yeast. Drinking it stings ({@link VinegarItem}). */
	public static final Item VINEGAR = register("vinegar", VinegarItem::new, new Item.Settings().maxCount(16).recipeRemainder(Items.GLASS_BOTTLE)
		.useRemainder(Items.GLASS_BOTTLE).food(new FoodComponent.Builder().nutrition(0).saturationModifier(0f).alwaysEdible().build(),
			ConsumableComponents.drink().consumeSeconds(1f).build()));
	/** The best food in the game, and the most work: see the recipe in data/eateverything/recipe/coleslaw.json. */
	public static final Item COLESLAW = register("coleslaw", new Item.Settings().maxCount(16).useRemainder(Items.BOWL).food(
		new FoodComponent.Builder().nutrition(14).saturationModifier(1.2f).build(),
		ConsumableComponents.food()
			.consumeEffect(new ApplyEffectsConsumeEffect(List.of(
				new StatusEffectInstance(StatusEffects.REGENERATION, 600, 0),
				new StatusEffectInstance(StatusEffects.ABSORPTION, 3600, 0),
				new StatusEffectInstance(StatusEffects.HASTE, 3600, 0))))
			.build()));

	/** Raw food -> what cooking it makes (furnace, smoker and campfire recipes). */
	public static final List<Item[]> COOKS = List.of(
		new Item[]{RAW_SQUID, CALAMARI}, new Item[]{RAW_GLOW_SQUID, GLOW_CALAMARI}, new Item[]{RAW_DOLPHIN, COOKED_DOLPHIN},
		new Item[]{RAW_TURTLE, TURTLE_SOUP}, new Item[]{RAW_AXOLOTL, COOKED_AXOLOTL}, new Item[]{FROG_LEGS, COOKED_FROG_LEGS},
		new Item[]{RAW_PARROT, COOKED_PARROT}, new Item[]{RAW_BEE, ROASTED_BEE},
		new Item[]{RAW_SILVERFISH, FRIED_SILVERFISH}, new Item[]{SPIDER_LEG, COOKED_SPIDER_LEG}, new Item[]{RAW_FOX, COOKED_FOX},
		new Item[]{RAW_CAT, COOKED_CAT}, new Item[]{RAW_WOLF, COOKED_WOLF}, new Item[]{RAW_GOAT, ROAST_GOAT},
		new Item[]{RAW_LLAMA, COOKED_LLAMA}, new Item[]{RAW_HORSE, HORSE_STEAK}, new Item[]{RAW_CAMEL_HUMP, ROAST_CAMEL_HUMP},
		new Item[]{RAW_ARMADILLO, COOKED_ARMADILLO}, new Item[]{RAW_PANDA, COOKED_PANDA}, new Item[]{RAW_BEAR, BEAR_STEAK},
		new Item[]{RAW_SNIFFER, SNIFFER_ROAST}, new Item[]{RAW_RAVAGER, RAVAGER_ROAST}, new Item[]{RAW_PLAYER, COOKED_PLAYER},
		new Item[]{RAW_TESTIFIBRISKET, TESTIFIBRISKET}, new Item[]{RAW_BRINED_TESTIFIBRISKET, BRINED_TESTIFIBRISKET});

	/** Every raw meat: what cooks, plus raw bat (made into soup) and endermite (eaten raw). */
	public static List<Item> rawMeats() {
		return java.util.stream.Stream.concat(COOKS.stream().map(pair -> pair[0]), java.util.stream.Stream.of(RAW_BAT, ENDERMITE)).toList();
	}

	/** One animal's extra drop: {@code min} to {@code max} of {@code item} (plus Looting), cooked if it died burning. */
	public record Drop(EntityType<?> type, Item item, int min, int max) {}

	public static final List<Drop> DROPS = List.of(
		new Drop(EntityType.SQUID, RAW_SQUID, 1, 3),
		new Drop(EntityType.GLOW_SQUID, RAW_GLOW_SQUID, 1, 3),
		new Drop(EntityType.DOLPHIN, RAW_DOLPHIN, 1, 2),
		new Drop(EntityType.TURTLE, RAW_TURTLE, 1, 2),
		new Drop(EntityType.AXOLOTL, RAW_AXOLOTL, 1, 1),
		new Drop(EntityType.FROG, FROG_LEGS, 1, 1),
		new Drop(EntityType.PARROT, RAW_PARROT, 1, 1),
		new Drop(EntityType.BAT, RAW_BAT, 1, 1),
		new Drop(EntityType.BEE, RAW_BEE, 1, 1),
		new Drop(EntityType.SILVERFISH, RAW_SILVERFISH, 1, 1),
		new Drop(EntityType.ENDERMITE, ENDERMITE, 1, 1),
		new Drop(EntityType.SPIDER, SPIDER_LEG, 1, 2),
		new Drop(EntityType.CAVE_SPIDER, SPIDER_LEG, 1, 1),
		new Drop(EntityType.FOX, RAW_FOX, 1, 1),
		new Drop(EntityType.CAT, RAW_CAT, 1, 1),
		new Drop(EntityType.OCELOT, RAW_CAT, 1, 1),
		new Drop(EntityType.WOLF, RAW_WOLF, 1, 2),
		new Drop(EntityType.GOAT, RAW_GOAT, 1, 2),
		new Drop(EntityType.LLAMA, RAW_LLAMA, 1, 2),
		new Drop(EntityType.TRADER_LLAMA, RAW_LLAMA, 1, 2),
		new Drop(EntityType.HORSE, RAW_HORSE, 1, 3),
		new Drop(EntityType.DONKEY, RAW_HORSE, 1, 2),
		new Drop(EntityType.MULE, RAW_HORSE, 1, 2),
		new Drop(EntityType.CAMEL, RAW_CAMEL_HUMP, 1, 1),
		new Drop(EntityType.ARMADILLO, RAW_ARMADILLO, 1, 1),
		new Drop(EntityType.PANDA, RAW_PANDA, 1, 3),
		new Drop(EntityType.POLAR_BEAR, RAW_BEAR, 1, 3),
		new Drop(EntityType.SNIFFER, RAW_SNIFFER, 2, 4),
		new Drop(EntityType.RAVAGER, RAW_RAVAGER, 2, 4),
		new Drop(EntityType.VILLAGER, RAW_TESTIFIBRISKET, 1, 2),
		new Drop(EntityType.WANDERING_TRADER, RAW_TESTIFIBRISKET, 1, 2),
		new Drop(EntityType.PILLAGER, RAW_BRINED_TESTIFIBRISKET, 1, 2),
		new Drop(EntityType.VINDICATOR, RAW_BRINED_TESTIFIBRISKET, 1, 2),
		new Drop(EntityType.EVOKER, RAW_BRINED_TESTIFIBRISKET, 1, 2),
		new Drop(EntityType.ILLUSIONER, RAW_BRINED_TESTIFIBRISKET, 1, 2),
		new Drop(EntityType.STRIDER, SEARED_STRIDER, 1, 2),
		new Drop(EntityType.PLAYER, RAW_PLAYER, 1, 2));

	private record Chance(RegistryEntry<StatusEffect> effect, int ticks, float chance) {}

	private static Chance effect(RegistryEntry<StatusEffect> effect, int ticks, float chance) { return new Chance(effect, ticks, chance); }

	private static Item food(String name, int nutrition, float saturation, Chance... effects) {
		FoodComponent food = new FoodComponent.Builder().nutrition(nutrition).saturationModifier(saturation).build();
		if (effects.length == 0) return register(name, new Item.Settings().food(food));
		ConsumableComponent.Builder consumable = ConsumableComponents.food();
		for (Chance c : effects) consumable.consumeEffect(new ApplyEffectsConsumeEffect(new StatusEffectInstance(c.effect, c.ticks, 0), c.chance));
		return register(name, new Item.Settings().food(food, consumable.build()));
	}

	private static Item register(String name, Item.Settings settings) { return register(name, Item::new, settings); }

	private static Item register(String name, java.util.function.Function<Item.Settings, Item> factory, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(EatEverything.MOD_ID, name));
		Item item = Registry.register(Registries.ITEM, key, factory.apply(settings.registryKey(key)));
		ALL.add(item);
		return item;
	}

	static void register() {
		Registry.register(Registries.ITEM_GROUP, RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(EatEverything.MOD_ID, "eateverything")), FabricItemGroup.builder()
			.icon(() -> new ItemStack(COLESLAW))
			.displayName(Text.translatable("itemGroup.eateverything"))
			.entries((context, e) -> {
				ALL.forEach(e::add);
				ModBlocks.ITEMS.forEach(e::add);
			})
			.build());
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(e -> {
			e.addAfter(Items.COOKED_RABBIT, ALL.stream().filter(i -> !List.of(CABBAGE, COLESLAW, PEPPERCORNS, OIL, MAYONNAISE, MUSTARD, VINEGAR, MEAD, YEAST).contains(i))
				.toArray(net.minecraft.item.ItemConvertible[]::new));
			e.addAfter(Items.BEETROOT, CABBAGE);
			e.addAfter(Items.RABBIT_STEW, COLESLAW);
			e.addAfter(Items.HONEY_BOTTLE, MEAD, VINEGAR);
		});
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> e.addAfter(Items.SUGAR, YEAST, PEPPERCORNS, OIL, MAYONNAISE, MUSTARD));
		CompostingChanceRegistry.INSTANCE.add(CABBAGE, 0.65f);

		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (!source.isBuiltin()) return;
			for (Drop d : DROPS) {
				if (d.type.getLootTableKey().filter(key::equals).isEmpty()) continue;
				table.pool(LootPool.builder().rolls(ConstantLootNumberProvider.create(1)).with(ItemEntry.builder(d.item)
					.apply(SetCountLootFunction.builder(UniformLootNumberProvider.create(d.min, d.max)))
					.apply(FurnaceSmeltLootFunction.builder().conditionally(burning(registries)))
					.apply(EnchantedCountIncreaseLootFunction.builder(registries, UniformLootNumberProvider.create(0, 1)))));
			}
		});
	}

	/** Vanilla's "cook the drop" condition: the mob was on fire, or was killed with a Fire Aspect weapon. */
	private static AnyOfLootCondition.Builder burning(RegistryWrapper.WrapperLookup registries) {
		RegistryWrapper.Impl<Enchantment> enchantments = registries.getOrThrow(RegistryKeys.ENCHANTMENT);
		return AnyOfLootCondition.builder(
			EntityPropertiesLootCondition.builder(LootContext.EntityTarget.THIS, EntityPredicate.Builder.create().flags(EntityFlagsPredicate.Builder.create().onFire(true))),
			EntityPropertiesLootCondition.builder(LootContext.EntityTarget.DIRECT_ATTACKER, EntityPredicate.Builder.create().equipment(
				EntityEquipmentPredicate.Builder.create().mainhand(ItemPredicate.Builder.create().subPredicate(ItemSubPredicateTypes.ENCHANTMENTS,
					EnchantmentsPredicate.enchantments(List.of(new EnchantmentPredicate(enchantments.getOrThrow(EnchantmentTags.SMELTS_LOOT), NumberRange.IntRange.ANY))))))));
	}

	private ModFoods() {}
}
