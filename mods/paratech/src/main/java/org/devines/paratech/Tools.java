package org.devines.paratech;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ToolMaterial;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.TagKey;

/** What the mod's tools are made of, and what Scrantonum ones do to anything magical or anomalous. The tools are in {@link ModItems}. */
public final class Tools {
	/** Diamond's, but twice as durable. */
	public static final ToolMaterial SCRANTONUM = new ToolMaterial(BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 2 * ToolMaterial.DIAMOND.durability(), ToolMaterial.DIAMOND.speed(), ToolMaterial.DIAMOND.attackDamageBonus(), ToolMaterial.DIAMOND.enchantmentValue(),
		TagKey.of(RegistryKeys.ITEM, Paratech.id("scrantonum_tool_materials")));

	/** Blocks and creatures that are magical or anomalous. Anything new of the kind only needs to be in the tag. */
	public static final TagKey<Block> ANOMALOUS_BLOCKS = TagKey.of(RegistryKeys.BLOCK, Paratech.id("anomalous"));
	public static final TagKey<EntityType<?>> ANOMALOUS_CREATURES = TagKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("anomalous"));
	/** The tools are found by tag, so that this works while the mod is switched off, too. */
	private static final TagKey<Item> MINING = TagKey.of(RegistryKeys.ITEM, Paratech.id("scrantonum_mining_tools")), SWORDS = TagKey.of(RegistryKeys.ITEM, Paratech.id("scrantonum_swords"));

	/** How fast a player breaks a block, everything else counted in, so that it is twice as fast with Efficiency and Haste as well. */
	public static float mine(ItemStack tool, BlockState state, float speed) { return state.isIn(ANOMALOUS_BLOCKS) && tool.isIn(MINING) ? speed * Tuning.SCRANTONUM_MINING : speed; }

	/** What a blow with a sword does before armor, its enchantments counted in. Only a blow: not Thorns, or an arrow, from someone who holds one. */
	public static float strike(Entity target, DamageSource source, float amount) {
		if (!target.getType().isIn(ANOMALOUS_CREATURES) || !source.isIn(DamageTypeTags.IS_PLAYER_ATTACK) && !source.isOf(DamageTypes.MOB_ATTACK)) return amount;
		ItemStack weapon = source.getWeaponStack();
		return weapon != null && weapon.isIn(SWORDS) ? amount * Tuning.SCRANTONUM_STRIKE : amount;
	}

	private Tools() {}
}
