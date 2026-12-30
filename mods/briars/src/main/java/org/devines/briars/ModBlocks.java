package org.devines.briars;

import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.registry.CompostingChanceRegistry;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.fabricmc.fabric.api.registry.LandPathNodeTypesRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ConsumableComponent;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.item.ArmorItem;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.consume.ApplyEffectsConsumeEffect;
import net.minecraft.item.equipment.ArmorMaterial;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.BriarPatchBlock;
import org.devines.briars.block.DethornedCactusBlock;
import org.devines.briars.block.KudzuBlock;
import org.devines.briars.block.KudzuMatBlock;
import org.devines.briars.block.ThistleBlock;
import org.devines.briars.item.BriarBerryItem;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** A bush and a berry per {@link Briar}, thistles, kudzu and its mats, the few berry foods worth making, and what harvested briars make. */
public final class ModBlocks {
	public static final Map<Briar, Block> BUSHES = new EnumMap<>(Briar.class);
	public static final Map<Briar, Item> BERRIES = new EnumMap<>(Briar.class);

	/** Blocks kudzu won't grow on (ice, magma...). It climbs anything else with a solid face, builds included. */
	public static final TagKey<Block> KUDZU_NEVER_GROWS_ON = TagKey.of(RegistryKeys.BLOCK, Identifier.of(Briars.MOD_ID, "kudzu_never_grows_on"));

	static {
		for (Briar b : Briar.values()) {
			Block bush = block(b.bush, s -> new BriarBushBlock(b, s), AbstractBlock.Settings.create().mapColor(b.desert ? MapColor.DARK_GREEN : MapColor.GREEN)
				.noCollision().ticksRandomly().strength(0.3f).sounds(BlockSoundGroup.SWEET_BERRY_BUSH).burnable().pistonBehavior(PistonBehavior.DESTROY));
			BUSHES.put(b, bush);
			FoodComponent food = new FoodComponent.Builder().nutrition(0).saturationModifier(0f).alwaysEdible().build();
			ConsumableComponent.Builder consumable = ConsumableComponents.food();
			if (b.curse != null) consumable.consumeEffect(new ApplyEffectsConsumeEffect(b.curse.get()));
			RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(Briars.MOD_ID, b.berry));
			BERRIES.put(b, Registry.register(Registries.ITEM, key, new BriarBerryItem(b, bush,
				new Item.Settings().registryKey(key).useItemPrefixedTranslationKey().food(food, consumable.build()))));
		}
	}

	public static final Block KUDZU = block("kudzu", KudzuBlock::new, AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN)
		.replaceable().noCollision().ticksRandomly().strength(0.2f).sounds(BlockSoundGroup.VINE).burnable().pistonBehavior(PistonBehavior.DESTROY));
	public static final Item KUDZU_ITEM = blockItem(KUDZU);
	public static final Block KUDZU_MAT = block("kudzu_mat", st -> new KudzuMatBlock(false, st), AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN)
		.noCollision().nonOpaque().strength(0.3f).sounds(BlockSoundGroup.VINE).burnable().pistonBehavior(PistonBehavior.DESTROY).ticksRandomly());
	public static final Item KUDZU_MAT_ITEM = blockItem(KUDZU_MAT);
	public static final Block DENSE_KUDZU_MAT = block("dense_kudzu_mat", st -> new KudzuMatBlock(true, st), AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN)
		.nonOpaque().strength(0.6f).velocityMultiplier(Thorns.DENSE_MAT_SPEED).sounds(BlockSoundGroup.VINE).burnable().pistonBehavior(PistonBehavior.DESTROY).ticksRandomly());
	public static final Item DENSE_KUDZU_MAT_ITEM = blockItem(DENSE_KUDZU_MAT);
	/** Kudzu over a bed: only ever left by {@link org.devines.briars.KudzuBed}. No item. */
	public static final Block KUDZU_SHROUD = block("kudzu_shroud", org.devines.briars.block.KudzuShroudBlock::new, AbstractBlock.Settings.create().mapColor(MapColor.DARK_GREEN)
		.noCollision().nonOpaque().strength(0.2f).sounds(BlockSoundGroup.VINE).burnable().pistonBehavior(PistonBehavior.DESTROY));
	public static final Block THISTLE = block("thistle", ThistleBlock::new, AbstractBlock.Settings.create().mapColor(MapColor.PURPLE)
		.replaceable().noCollision().strength(0.2f).sounds(BlockSoundGroup.GRASS).offset(AbstractBlock.OffsetType.XZ).burnable()
		.pistonBehavior(PistonBehavior.DESTROY));
	public static final Item THISTLE_ITEM = blockItem(THISTLE);

	/** What an axe cuts off anything thorny ({@link Harvest}). */
	public static final Item BRIAR = item("briar", new Item.Settings());
	public static final Block BRIAR_PATCH = block("briar_patch", BriarPatchBlock::new, AbstractBlock.Settings.create().mapColor(MapColor.BROWN)
		.replaceable().noCollision().strength(0.2f).sounds(BlockSoundGroup.SWEET_BERRY_BUSH).burnable().pistonBehavior(PistonBehavior.DESTROY));
	public static final Item BRIAR_PATCH_ITEM = blockItem(BRIAR_PATCH);
	/** What an axe leaves of a cactus, until its thorns are back. */
	public static final Block DETHORNED_CACTUS = block("dethorned_cactus", DethornedCactusBlock::new, AbstractBlock.Settings.copy(Blocks.CACTUS));
	public static final Item DETHORNED_CACTUS_ITEM = blockItem(DETHORNED_CACTUS);
	/** Worn like a helmet. What it does on a head is in {@link CrownOfThorns}. */
	public static final Item CROWN_OF_THORNS = crown();

	/** Full and opaque to look at, but nothing stands on it. {@code solid}: water doesn't wash into it. */
	public static final Block QUICKSAND = block("quicksand", org.devines.briars.block.QuicksandBlock::new, AbstractBlock.Settings.create().mapColor(MapColor.PALE_YELLOW)
		.strength(1f).sounds(BlockSoundGroup.MUD).solid().solidBlock((s, w, p) -> false).suffocates((s, w, p) -> false).blockVision((s, w, p) -> true)
		.allowsSpawning((s, w, p, type) -> false));
	public static final Item QUICKSAND_ITEM = blockItem(QUICKSAND);

	// Berries that people really do prepare: blackberry and gooseberry jam, and prickly pears with the spines singed off.
	// (Greenbrier berries are seedy and bland; nobody bothers.)
	public static final Item BRAMBLE_JAM = jam("bramble_jam");
	public static final Item GOOSEBERRY_JAM = jam("gooseberry_jam");
	public static final Item SINGED_PRICKLY_PEAR = item("singed_prickly_pear", new Item.Settings()
		.food(new FoodComponent.Builder().nutrition(3).saturationModifier(0.4f).build()));

	public static final RegistryKey<ItemGroup> TAB = RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of(Briars.MOD_ID, "briars"));
	/** Items left out of the creative tab on purpose (none so far). The self-test wants every other Briars item in it. */
	public static final Set<Item> NOT_IN_TAB = Set.of();

	private static Item jam(String name) {
		return item(name, new Item.Settings().maxCount(16).useRemainder(Items.GLASS_BOTTLE)
			.food(new FoodComponent.Builder().nutrition(4).saturationModifier(0.4f).build()));
	}

	private static Item crown() {
		Identifier id = Identifier.of(Briars.MOD_ID, "crown_of_thorns");
		ArmorMaterial material = new ArmorMaterial(Thorns.CROWN_DURABILITY, Map.of(EquipmentType.HELMET, Thorns.CROWN_ARMOR), Thorns.CROWN_ENCHANTABILITY,
			SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, 0, 0, TagKey.of(RegistryKeys.ITEM, id.withPrefixedPath("repairs_")), RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, id));
		Text strikesBack = Text.translatable("item.briars.crown_of_thorns.lore", Text.translatable("enchantment.minecraft.thorns"),
			Text.translatable("enchantment.level." + Thorns.CROWN_THORNS_LEVEL)).styled(s -> s.withColor(Formatting.GRAY).withItalic(false));
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, id);
		return Registry.register(Registries.ITEM, key, new ArmorItem(material, EquipmentType.HELMET,
			new Item.Settings().registryKey(key).component(DataComponentTypes.LORE, new LoreComponent(List.of(strikesBack)))));
	}

	private static Item item(String name, Item.Settings settings) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(Briars.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, new Item(settings.registryKey(key)));
	}

	public static Block bush(Briar b) { return BUSHES.get(b); }
	public static Item berry(Briar b) { return BERRIES.get(b); }

	private static Block block(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(Briars.MOD_ID, name));
		return Registry.register(Registries.BLOCK, key, factory.apply(settings.registryKey(key)));
	}

	private static Item blockItem(Block block) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Registries.BLOCK.getId(block));
		return Registry.register(Registries.ITEM, key, new BlockItem(block, new Item.Settings().registryKey(key).useBlockPrefixedTranslationKey()));
	}

	static void register() {
		FlammableBlockRegistry fire = FlammableBlockRegistry.getDefaultInstance();
		for (Block bush : BUSHES.values()) {
			fire.add(bush, 60, 100);
			mobsAvoid(bush);
		}
		fire.add(KUDZU, 15, 100);
		fire.add(KUDZU_MAT, 15, 100);
		fire.add(DENSE_KUDZU_MAT, 15, 100);
		fire.add(KUDZU_SHROUD, 15, 100);
		fire.add(THISTLE, 60, 100);
		fire.add(BRIAR_PATCH, 60, 100);
		mobsAvoid(THISTLE);
		mobsAvoid(BRIAR_PATCH);
		mobsAvoid(QUICKSAND);
		CompostingChanceRegistry.INSTANCE.add(DETHORNED_CACTUS_ITEM, 0.5f); // as a cactus
		Registry.register(Registries.ITEM_GROUP, TAB, FabricItemGroup.builder()
			.icon(() -> new ItemStack(berry(Briar.BRAMBLE)))
			.displayName(Text.translatable("itemGroup.briars"))
			.entries((context, e) -> {
				BERRIES.values().forEach(e::add);
				e.add(BRAMBLE_JAM); e.add(GOOSEBERRY_JAM); e.add(SINGED_PRICKLY_PEAR);
				e.add(THISTLE_ITEM);
				e.add(BRIAR); e.add(BRIAR_PATCH_ITEM); e.add(CROWN_OF_THORNS); e.add(DETHORNED_CACTUS_ITEM);
				e.add(KUDZU_ITEM); e.add(KUDZU_MAT_ITEM); e.add(DENSE_KUDZU_MAT_ITEM);
				e.add(QUICKSAND_ITEM);
				context.lookup().getOptional(RegistryKeys.ENCHANTMENT).flatMap(all -> all.getOptional(Briars.BUSHWHACKER))
					.ifPresent(bushwhacker -> e.add(EnchantmentHelper.getEnchantedBookWith(new EnchantmentLevelEntry(bushwhacker, 1))));
			})
			.build());
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.NATURAL).register(e -> {
			e.addAfter(Items.RED_SANDSTONE, QUICKSAND_ITEM);
			e.addAfter(Items.SWEET_BERRIES, BERRIES.values().toArray(Item[]::new));
			e.addAfter(Items.VINE, KUDZU_ITEM, KUDZU_MAT_ITEM, DENSE_KUDZU_MAT_ITEM);
			e.addAfter(Items.FERN, THISTLE_ITEM);
			e.addAfter(Items.CACTUS, DETHORNED_CACTUS_ITEM);
			e.addAfter(Items.PINK_PETALS, BRIAR_PATCH_ITEM);
		});
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> e.addAfter(Items.STICK, BRIAR));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(e -> e.addAfter(Items.TURTLE_HELMET, CROWN_OF_THORNS));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(e -> e.addAfter(Items.SWEET_BERRIES, BRAMBLE_JAM, GOOSEBERRY_JAM, SINGED_PRICKLY_PEAR));
	}

	/**
	 * Mobs keep out of {@code block} and prefer not to pass right by it, as with sweet berry bushes and cactus. The same type twice: in this
	 * version Fabric gives the second one for the block itself too, so DANGER_OTHER there (as its docs say) would let mobs walk through.
	 * Vanilla works out DANGER_OTHER for the blocks beside it by itself.
	 */
	private static void mobsAvoid(Block block) {
		LandPathNodeTypesRegistry.register(block, PathNodeType.DAMAGE_OTHER, PathNodeType.DAMAGE_OTHER);
	}

	private ModBlocks() {}
}
