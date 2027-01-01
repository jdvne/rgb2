package org.devines.paratech.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.world.ServerWorld;
import org.devines.paratech.Tools;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The Scrantonum Sword, whoever swings it. */
@Mixin(LivingEntity.class)
public abstract class StrikeMixin {
	@ModifyVariable(method = "damage", at = @At("HEAD"), argsOnly = true)
	private float paratech$strike(float amount, ServerWorld world, DamageSource source) { return Tools.strike((LivingEntity) (Object) this, source, amount); }
}
