package org.devines.cheloniculture.mixin.client;

import net.minecraft.client.render.entity.state.TurtleEntityRenderState;
import org.devines.cheloniculture.client.TypeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(TurtleEntityRenderState.class)
public class TurtleRenderStateMixin implements TypeHolder {
	@Unique private String chelo$type = "";
	@Unique private int chelo$tagSide = 0;

	@Unique private TypeHolder.Look chelo$look = TypeHolder.Look.NONE;

	@Override public TypeHolder.Look chelo$look() { return chelo$look; }

	@Override public void chelo$setLook(TypeHolder.Look look) { this.chelo$look = look; }

	@Unique private float chelo$lid = 0f;

	@Override public float chelo$lid() { return chelo$lid; }

	@Override public void chelo$setLid(float lid) { this.chelo$lid = lid; }

	@Override public String chelo$getType() { return chelo$type; }

	@Override public void chelo$setType(String typeId) { this.chelo$type = typeId; }

	@Override public int chelo$getTagSide() { return chelo$tagSide; }

	@Override public void chelo$setTagSide(int side) { this.chelo$tagSide = side; }
}
