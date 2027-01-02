package org.devines.gunner.mixin.client;

import net.minecraft.client.render.entity.state.IronGolemEntityRenderState;
import net.minecraft.client.render.entity.state.SnowGolemEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import org.devines.gunner.client.Holders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin({IronGolemEntityRenderState.class, SnowGolemEntityRenderState.class})
public abstract class GolemStateMixin implements Holders.Holder {
	@Unique private final ItemRenderState gunner$gun = new ItemRenderState();

	@Override public ItemRenderState gunner$gun() { return gunner$gun; }
}
