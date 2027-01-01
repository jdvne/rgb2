package org.devines.gunner;

import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;

/**
 * Guns take vanilla's Power and Piercing (allowed here, as their own lists are of bows and crossbows), Unbreaking and Mending (by the
 * {@code enchantable/durability} tag), and three of their own, in {@code data/gunner/enchantment}.
 */
public final class Enchants {
	/** No need to reload: each shot takes its round straight from the inventory. */
	public static final RegistryKey<Enchantment> BOTTOMLESS_CLIP = key("bottomless_clip");
	/** Ignores a share of armor. All data, like vanilla's Breach. */
	public static final RegistryKey<Enchantment> SHATTERING = key("shattering");
	/** Each shot pushes the shooter back. */
	public static final RegistryKey<Enchantment> HEAVY_RECOIL = key("heavy_recoil");

	private static RegistryKey<Enchantment> key(String name) { return RegistryKey.of(RegistryKeys.ENCHANTMENT, Gunner.id(name)); }

	static void register() {
		EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, stack, context) ->
			Gun.of(stack) != null && (enchantment.matchesKey(Enchantments.POWER) || enchantment.matchesKey(Enchantments.PIERCING)) ? TriState.TRUE : TriState.DEFAULT);
	}

	public static int level(ItemStack stack, RegistryKey<Enchantment> enchantment) {
		for (var e : stack.getEnchantments().getEnchantmentEntries()) if (((RegistryEntry<Enchantment>) e.getKey()).matchesKey(enchantment)) return e.getIntValue();
		return 0;
	}

	private Enchants() {}
}
