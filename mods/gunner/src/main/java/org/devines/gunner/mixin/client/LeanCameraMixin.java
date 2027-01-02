package org.devines.gunner.mixin.client;

import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.devines.gunner.move.Lean;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The eye goes round the corner, and never into a block: how much room there is, is asked each frame. */
@Mixin(Camera.class)
public abstract class LeanCameraMixin {
	@Shadow private Vec3d pos;
	@Shadow protected abstract void setPos(Vec3d pos);

	@Inject(method = "update", at = @At("TAIL"))
	private void gunner$lean(BlockView area, Entity focused, boolean thirdPerson, boolean inverse, float delta, CallbackInfo ci) {
		if (thirdPerson) return;
		Vec3d out = Lean.offset(focused, pos, delta);
		if (out != Vec3d.ZERO) setPos(pos.add(out));
	}
}
