package org.devines.gunner.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.world.explosion.ExplosionImpl;
import org.devines.gunner.move.Lean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** A wall shelters from a blast only what is behind it. */
@Mixin(ExplosionImpl.class)
public abstract class LeanBlastMixin {
	@WrapOperation(method = "calculateReceivedDamage", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getBoundingBox()Lnet/minecraft/util/math/Box;"))
	private static Box gunner$exposed(Entity target, Operation<Box> box) { return Lean.reach(target, box.call(target)); }
}
