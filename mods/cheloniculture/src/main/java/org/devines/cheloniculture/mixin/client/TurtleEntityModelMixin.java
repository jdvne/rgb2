package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.TurtleEntityModel;
import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import org.devines.cheloniculture.client.SpiderLegs;
import org.devines.cheloniculture.client.TurtleGearFeature;
import org.devines.cheloniculture.client.TypeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Storage, barrel and large storage turtles ARE their container: the shell is hidden and TurtleGearFeature draws a turtle-sized one instead. An arthropod turtle's flippers make way for its eight legs. */
@Mixin(TurtleEntityModel.class)
public class TurtleEntityModelMixin {
	@Unique private static final String[] FLIPPERS = {"left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg"};

	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/TurtleEntityRenderState;)V", at = @At("TAIL"))
	private void chelo$chestBody(TurtleEntityRenderState state, CallbackInfo ci) {
		String type = ((TypeHolder) state).chelo$getType();
		ModelPart root = ((TurtleEntityModel) (Object) this).getRootPart();
		root.getChild("body").visible = !TurtleGearFeature.isContainer(type);
		for (String flipper : FLIPPERS) root.getChild(flipper).visible = !SpiderLegs.has(type);
	}
}
