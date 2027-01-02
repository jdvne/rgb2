package org.devines.gunner.mixin.client;

import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import org.devines.gunner.client.DragonGunView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EnderDragonEntityRenderState.class)
public abstract class DragonStateMixin implements DragonGunView.Holder {
	@Unique private final DragonGunView.Shown gunner$guns = new DragonGunView.Shown();

	@Override public DragonGunView.Shown gunner$guns() { return gunner$guns; }
}
