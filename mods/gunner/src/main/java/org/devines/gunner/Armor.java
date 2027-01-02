package org.devines.gunner;

import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributeModifier.Operation;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.Item;
import net.minecraft.item.equipment.ArmorMaterial;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import org.devines.gunner.item.ArmorPieceItem;

import java.util.Map;

/** Armor against bullets and blasts: vanilla's armor points, and protection like an enchantment's ({@code mixin/ArmorProtectionMixin}). What each piece does is in {@link Tuning}; the pieces are in {@link ModItems}. */
public enum Armor {
	BULLETPROOF_VEST("bulletproof_vest", EquipmentType.CHESTPLATE, Tuning.BULLETPROOF_VEST, 9, SoundEvents.ITEM_ARMOR_EQUIP_LEATHER, "bulletproof_vest"),
	SWAT_HELMET("swat_helmet", EquipmentType.HELMET, Tuning.SWAT_HELMET, 10, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, "swat"),
	SWAT_VEST("swat_vest", EquipmentType.CHESTPLATE, Tuning.SWAT_VEST, 10, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, "swat"),
	SWAT_LEGGINGS("swat_leggings", EquipmentType.LEGGINGS, Tuning.SWAT_LEGGINGS, 10, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, "swat"),
	SWAT_BOOTS("swat_boots", EquipmentType.BOOTS, Tuning.SWAT_BOOTS, 10, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, "swat"),
	/** Looks like nothing without its renderer, {@code client/BombSuitRenderer}. */
	BOMB_SUIT_HELMET("bomb_suit_helmet", EquipmentType.HELMET, Tuning.BOMB_SUIT_HELMET, 6, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, "bomb_suit"),
	BOMB_SUIT_JACKET("bomb_suit_jacket", EquipmentType.CHESTPLATE, Tuning.BOMB_SUIT_JACKET, 6, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, "bomb_suit"),
	BOMB_SUIT_TROUSERS("bomb_suit_trousers", EquipmentType.LEGGINGS, Tuning.BOMB_SUIT_TROUSERS, 6, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, "bomb_suit"),
	BOMB_SUIT_BOOTS("bomb_suit_boots", EquipmentType.BOOTS, Tuning.BOMB_SUIT_BOOTS, 6, SoundEvents.ITEM_ARMOR_EQUIP_NETHERITE, "bomb_suit");

	public final String id;
	public final EquipmentType type;
	public final Tuning.Piece piece;
	private final ArmorMaterial material;

	Armor(String id, EquipmentType type, Tuning.Piece piece, int enchantability, RegistryEntry<SoundEvent> sound, String look) {
		this.id = id;
		this.type = type;
		this.piece = piece;
		material = new ArmorMaterial(piece.durability(), Map.of(type, piece.armor()), enchantability, sound, piece.toughness(), 0, TagKey.of(RegistryKeys.ITEM, Gunner.id("repairs_armor")), RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, Gunner.id(look)));
	}

	public Item item() { return ModItems.ARMOR.get(this); }

	/** An armor item's settings, as vanilla's own {@code ArmorItem} has them, with attributes of ours. */
	public Item.Settings settings(Item.Settings s) { return material.applySettings(s, type).attributeModifiers(attributes()); }

	/** Vanilla's armor and toughness, and for the Bomb Suit its weight and its stand against the push of a blast. */
	private AttributeModifiersComponent attributes() {
		var slot = AttributeModifierSlot.forEquipmentSlot(type.getEquipmentSlot());
		var id = Identifier.ofVanilla("armor." + type.getName());
		var out = AttributeModifiersComponent.builder().add(EntityAttributes.ARMOR, new EntityAttributeModifier(id, piece.armor(), Operation.ADD_VALUE), slot);
		if (piece.toughness() > 0) out.add(EntityAttributes.ARMOR_TOUGHNESS, new EntityAttributeModifier(id, piece.toughness(), Operation.ADD_VALUE), slot);
		if (piece.slows() > 0) {
			out.add(EntityAttributes.EXPLOSION_KNOCKBACK_RESISTANCE, new EntityAttributeModifier(id, Tuning.BOMB_SUIT_STANDS, Operation.ADD_VALUE), slot);
			out.add(EntityAttributes.MOVEMENT_SPEED, new EntityAttributeModifier(id, -piece.slows(), Operation.ADD_MULTIPLIED_BASE), slot);
		}
		return out.build();
	}

	/**
	 * What somebody's armor adds to their protection enchantments against this, in the same points (4% each): so the two together stop at vanilla's 80%, and nobody is
	 * safer for wearing both than in the best of enchanted armor.
	 */
	public static float protection(LivingEntity who, DamageSource source) {
		boolean bullet = source.isOf(ModData.BULLET), blast = source.isIn(DamageTypeTags.IS_EXPLOSION);
		if (!bullet && !blast) return 0;
		float points = 0;
		for (EquipmentType t : new EquipmentType[]{EquipmentType.HELMET, EquipmentType.CHESTPLATE, EquipmentType.LEGGINGS, EquipmentType.BOOTS})
			if (who.getEquippedStack(t.getEquipmentSlot()).getItem() instanceof ArmorPieceItem a) points += bullet ? a.armor.piece.bullets() : a.armor.piece.blasts();
		return points;
	}
}
