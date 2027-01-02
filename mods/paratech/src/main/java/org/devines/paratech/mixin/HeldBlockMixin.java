package org.devines.paratech.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.paratech.heart.IronHearts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nor do withers and dragons, which break and remove blocks without asking how hard they are, get at a running Iron Heart. Commands put blocks in its place, and so do. */
@Mixin(World.class)
abstract class HeldBlockMixin {
	@Inject(method = "breakBlock", at = @At("HEAD"), cancellable = true)
	private void paratech$held(BlockPos pos, boolean drop, Entity breaker, int depth, CallbackInfoReturnable<Boolean> info) { if (IronHearts.holds((World) (Object) this, pos)) info.setReturnValue(false); }

	@Inject(method = "removeBlock", at = @At("HEAD"), cancellable = true)
	private void paratech$held(BlockPos pos, boolean move, CallbackInfoReturnable<Boolean> info) { if (IronHearts.holds((World) (Object) this, pos)) info.setReturnValue(false); }
}
