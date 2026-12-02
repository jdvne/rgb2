package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import org.devines.cheloniculture.client.TintHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(TurtleEntityRenderState.class)
public class TurtleRenderStateMixin implements TintHolder {
	@Unique private int chelo$tint = -1;

	@Override public int chelo$getTint() { return chelo$tint; }

	@Override public void chelo$setTint(int argb) { this.chelo$tint = argb; }
}
