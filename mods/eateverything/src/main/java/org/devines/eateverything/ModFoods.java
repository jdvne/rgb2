package org.devines.eateverything;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.function.SetCountLootFunction;
import net.minecraft.loot.provider.number.ConstantLootNumberProvider;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** The foods, their creative tab, and the mob drops that give them. */
public final class ModFoods {
	public static final Item RAW_SQUID = register("raw_squid", new Item.Settings()
		.food(new FoodComponent.Builder().nutrition(1).saturationModifier(0.04f).build()));
	public static final Item CALAMARI = register("calamari", new Item.Settings()
		.food(new FoodComponent.Builder().nutrition(5).saturationModifier(0.6f).build()));
	public static final Item RAW_PARROT = register("raw_parrot", new Item.Settings()
		.food(new FoodComponent.Builder().nutrition(3).saturationModifier(0.18f).build(), ConsumableComponents.food()
			.consumeEffect(new ApplyEffectsConsumeEffect(new StatusEffectInstance(StatusEffects.HUNGER, 600, 0), 0.3f)).build()));
	public static final Item COOKED_PARROT = register("cooked_parrot", new Item.Settings()
		.food(new FoodComponent.Builder().nutrition(6).saturationModifier(0.6f).build()));

	private static Item register(String name, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(EatEverything.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, new Item(settings.registryKey(key)));
	}

	static void register() {
		Registry.register(Registries.ITEM_GROUP, RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(EatEverything.MOD_ID, "eateverything")), FabricItemGroup.builder()
			.icon(() -> new ItemStack(CALAMARI))
			.displayName(Text.translatable("itemGroup.eateverything"))
			.entries((context, e) -> { e.add(RAW_SQUID); e.add(CALAMARI); e.add(RAW_PARROT); e.add(COOKED_PARROT); })
			.build());
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(e -> {
			e.addAfter(Items.COOKED_CHICKEN, RAW_PARROT, COOKED_PARROT);
			e.addAfter(Items.COOKED_SALMON, RAW_SQUID, CALAMARI);
		});

		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (!source.isBuiltin()) return;
			if (EntityType.SQUID.getLootTableKey().filter(key::equals).isPresent()) {
				table.pool(LootPool.builder().rolls(ConstantLootNumberProvider.create(1)).with(ItemEntry.builder(RAW_SQUID)
					.apply(SetCountLootFunction.builder(UniformLootNumberProvider.create(1, 3)))));
			}
			if (EntityType.PARROT.getLootTableKey().filter(key::equals).isPresent()) {
				table.pool(LootPool.builder().rolls(ConstantLootNumberProvider.create(1)).with(ItemEntry.builder(RAW_PARROT)));
			}
		});
	}

	private ModFoods() {}
}
