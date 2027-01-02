package org.devines.gunner.mixin.client;

import net.minecraft.client.Mouse;
import org.devines.gunner.Tuning;
import org.devines.gunner.client.Scope;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Vanilla slows the mouse for a spyglass, which zooms further than the scope: so the scope turns a little faster than that. Aiming slows it as much as it zooms. */
@Mixin(Mouse.class)
public abstract class ScopeLookMixin {
	@ModifyArg(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), index = 0)
	private double gunner$sideways(double by) { return by * gunner$turn(); }

	@ModifyArg(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"), index = 1)
	private double gunner$upAndDown(double by) { return by * gunner$turn(); }

	private static double gunner$turn() { return Scope.isUp() ? Tuning.SCOPE_TURN : Scope.isAimed() ? Tuning.AIMED_VIEW : 1; }
}
