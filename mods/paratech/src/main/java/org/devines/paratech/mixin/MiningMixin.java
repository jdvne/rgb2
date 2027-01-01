package org.devines.paratech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import org.devines.paratech.Tools;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Scrantonum tools on anomalous blocks. Client and server both ask this, so they agree. */
@Mixin(PlayerEntity.class)
public abstract class MiningMixin {
	@ModifyReturnValue(method = "getBlockBreakingSpeed", at = @At("RETURN"))
	private float paratech$mine(float speed, BlockState state) { return Tools.mine(((PlayerEntity) (Object) this).getMainHandStack(), state, speed); }
}
