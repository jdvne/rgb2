package org.devines.gunner.mixin.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.DragonEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.devines.gunner.client.DragonGunView;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(DragonEntityModel.class)
public abstract class DragonBackMixin extends EntityModel<EnderDragonEntityRenderState> implements DragonGunView.Back {
	@Shadow @Final private ModelPart body;

	private DragonBackMixin(ModelPart root) { super(root); }

	@Override
	public void gunner$toBack(MatrixStack matrices) {
		root.rotate(matrices);
		body.rotate(matrices);
	}
}
