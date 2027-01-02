package org.devines.gunner.mixin.client;

import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.devines.gunner.client.MovePoses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PlayerEntityRenderState.class)
public abstract class MoveStateMixin implements MovePoses.Holder {
	@Unique private final MovePoses.Look gunner$look = new MovePoses.Look();

	@Override public MovePoses.Look gunner$look() { return gunner$look; }
}
