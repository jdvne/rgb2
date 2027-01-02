package org.devines.paratech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.explosion.ExplosionImpl;
import org.devines.paratech.heart.IronHearts;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/** An explosion leaves a running Iron Heart whole, whatever made it. */
@Mixin(ExplosionImpl.class)
abstract class HeldExplosionMixin {
	@Shadow @Final private ServerWorld world;

	@ModifyReturnValue(method = "getBlocksToDestroy", at = @At("RETURN"))
	private List<BlockPos> paratech$held(List<BlockPos> blocks) { return blocks.stream().anyMatch(p -> IronHearts.holds(world, p)) ? new java.util.ArrayList<>(blocks.stream().filter(p -> !IronHearts.holds(world, p)).toList()) : blocks; }
}
