package org.devines.paratech.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.devines.paratech.Armor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Scrantonum Armor, right after armor points and before effects and enchantments. Players and mobs both come through here. */
@Mixin(LivingEntity.class)
public abstract class WardMixin {
	@ModifyVariable(method = "modifyAppliedDamage", at = @At("HEAD"), argsOnly = true)
	private float paratech$ward(float amount, DamageSource source) { return Armor.ward((LivingEntity) (Object) this, source, amount); }
}
