package org.devines.briars;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;

/**
 * The Bushwhacker enchantment's part in code: its wearer walks through brush, everything in {@code #briars:brush}, at full speed. (That nothing in
 * there hurts is data: {@code data/briars/enchantment/thornproof.json}, the id it had when it was called Thornproof.)
 *
 * <p>{@code mixin/EntityMixin} asks this wherever vanilla slows an entity for a block, so a new plant that does it vanilla's way only needs the tag.
 * One that changes the velocity itself, as kudzu does, has to ask. A player is moved by their own client, which knows the tag and what they wear as
 * well as the server does, so both give the same answer.
 */
public final class Bushwhacker {
	public static final TagKey<Block> BRUSH = TagKey.of(RegistryKeys.BLOCK, Identifier.of(Briars.MOD_ID, "brush"));

	/** Whether {@code block} is brush that {@code entity} cuts through. */
	public static boolean cutsThrough(Entity entity, BlockState block) {
		return entity instanceof LivingEntity who && block.isIn(BRUSH) && PackCore.isEnabled(Briars.MOD_ID) && (wornOn(who, EquipmentSlot.FEET) || wornOn(who, EquipmentSlot.LEGS));
	}

	private static boolean wornOn(LivingEntity who, EquipmentSlot slot) {
		for (RegistryEntry<Enchantment> e : who.getEquippedStack(slot).getEnchantments().getEnchantments()) if (e.matchesKey(Briars.BUSHWHACKER)) return true;
		return false;
	}

	private Bushwhacker() {}
}
