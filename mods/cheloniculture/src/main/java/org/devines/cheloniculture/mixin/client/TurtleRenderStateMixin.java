package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import org.devines.cheloniculture.client.TypeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(TurtleEntityRenderState.class)
public class TurtleRenderStateMixin implements TypeHolder {
	@Unique private String chelo$type = "";

	@Override public String chelo$getType() { return chelo$type; }

	@Override public void chelo$setType(String typeId) { this.chelo$type = typeId; }
}
