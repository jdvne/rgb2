package org.devines.gunner.mixin.client;

import net.minecraft.client.render.entity.state.ArmedEntityRenderState;
import org.devines.gunner.client.GunPoses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ArmedEntityRenderState.class)
public abstract class ArmedStateMixin implements GunPoses.Holder {
	@Unique private GunPoses.Pose gunner$pose = GunPoses.Pose.NONE;

	@Override public GunPoses.Pose gunner$pose() { return gunner$pose; }
	@Override public void gunner$setPose(GunPoses.Pose pose) { gunner$pose = pose; }
}
