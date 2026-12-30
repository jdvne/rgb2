package org.devines.briars.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.devines.briars.Bushwhacker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The two ways a block slows what is in or on it: brush does neither to who wears {@link Bushwhacker}. A bush still breaks their fall. */
@Mixin(Entity.class)
public abstract class EntityMixin {
	@Inject(method = "slowMovement", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;movementMultiplier:Lnet/minecraft/util/math/Vec3d;"), cancellable = true)
	private void briars$cutThrough(BlockState state, Vec3d multiplier, CallbackInfo ci) {
		if (Bushwhacker.cutsThrough((Entity) (Object) this, state)) ci.cancel();
	}

	@WrapOperation(method = "getVelocityMultiplier", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/Block;getVelocityMultiplier()F"))
	private float briars$cutThrough(Block block, Operation<Float> original) {
		float slow = original.call(block);
		return slow < 1 && Bushwhacker.cutsThrough((Entity) (Object) this, block.getDefaultState()) ? 1 : slow;
	}
}
