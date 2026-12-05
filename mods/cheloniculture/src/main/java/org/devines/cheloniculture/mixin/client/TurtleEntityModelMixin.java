package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.model.TurtleEntityModel;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import org.devines.cheloniculture.client.TypeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A storage turtle IS a chest: its shell is hidden and TurtleGearFeature draws a turtle-sized chest in its place. */
@Mixin(TurtleEntityModel.class)
public class TurtleEntityModelMixin {
	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/TurtleEntityRenderState;)V", at = @At("TAIL"))
	private void chelo$chestBody(TurtleEntityRenderState state, CallbackInfo ci) {
		((TurtleEntityModel) (Object) this).getRootPart().getChild("body").visible = !"storage".equals(((TypeHolder) state).chelo$getType());
	}
}
