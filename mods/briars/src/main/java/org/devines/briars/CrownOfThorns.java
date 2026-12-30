package org.devines.briars;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentEffectContext;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.enchantment.effect.EnchantmentEffectTarget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import org.devines.packcore.PackCore;

/** What the crown of thorns does on a head: pricks it now and then, and strikes back at attackers as the Thorns enchantment does. */
public final class CrownOfThorns {
	public static ItemStack worn(LivingEntity who) {
		ItemStack head = who.getEquippedStack(EquipmentSlot.HEAD);
		return head.isOf(ModBlocks.CROWN_OF_THORNS) ? head : ItemStack.EMPTY;
	}

	/** Each tick of every living thing. */
	public static void tick(ServerWorld world, LivingEntity who) {
		if (!worn(who).isEmpty() && who.getRandom().nextInt(Thorns.CROWN_PRICK_CHANCE) == 0) prick(world, who);
	}

	public static void prick(ServerWorld world, LivingEntity who) {
		if (who.damage(world, world.getDamageSources().create(Briars.CROWN), Thorns.CROWN_PRICK_DAMAGE) && who instanceof PlayerEntity) PackCore.signal("briars:crown_pricked");
	}

	/** Vanilla's own Thorns, rolled at the crown's level (its odds, damage and wear on the crown), unless it is enchanted with at least as much. */
	public static void strikeBack(ServerWorld world, Entity target, DamageSource source) {
		if (!(target instanceof LivingEntity who)) return;
		ItemStack crown = worn(who);
		if (crown.isEmpty()) return;
		RegistryEntry<Enchantment> thorns = enchantment(world, Enchantments.THORNS);
		if (thorns == null || EnchantmentHelper.getLevel(thorns, crown) >= Thorns.CROWN_THORNS_LEVEL) return;
		thorns.value().onTargetDamaged(world, Thorns.CROWN_THORNS_LEVEL, new EnchantmentEffectContext(crown, EquipmentSlot.HEAD, who), EnchantmentEffectTarget.VICTIM, who, source);
	}

	/** Null if a data pack took it out. */
	public static RegistryEntry<Enchantment> enchantment(ServerWorld world, RegistryKey<Enchantment> key) {
		return world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(key).orElse(null);
	}

	private CrownOfThorns() {}
}
