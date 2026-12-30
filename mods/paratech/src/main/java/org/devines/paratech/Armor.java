package org.devines.paratech;

import net.minecraft.item.Item;
import net.minecraft.item.equipment.ArmorMaterial;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

import java.util.List;
import java.util.Map;

/** What the mod's armor is made of. The pieces are in {@link ModItems}; how it looks when worn is {@code assets/paratech/equipment}. */
public final class Armor {
	/** Helmet to boots, as the sets are listed. */
	public static final List<EquipmentType> PIECES = List.of(EquipmentType.HELMET, EquipmentType.CHESTPLATE, EquipmentType.LEGGINGS, EquipmentType.BOOTS);

	/** Between iron (2, 6, 5, 2; durability 15; toughness 0) and diamond (3, 8, 6, 3; 33; 2). */
	public static final ArmorMaterial CARBON_STEEL = material("carbon_steel", 24, new int[]{2, 7, 6, 2}, 9, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1);

	private static ArmorMaterial material(String name, int durability, int[] defense, int enchantability, RegistryEntry<SoundEvent> sound, float toughness) {
		return new ArmorMaterial(durability, Map.of(EquipmentType.HELMET, defense[0], EquipmentType.CHESTPLATE, defense[1], EquipmentType.LEGGINGS, defense[2], EquipmentType.BOOTS, defense[3]),
			enchantability, sound, toughness, 0, TagKey.of(RegistryKeys.ITEM, Paratech.id("repairs_" + name + "_armor")), RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, Paratech.id(name)));
	}

	/** The item of a set for one kind of piece. */
	public static Item piece(List<Item> set, EquipmentType type) { return set.get(PIECES.indexOf(type)); }

	private Armor() {}
}
