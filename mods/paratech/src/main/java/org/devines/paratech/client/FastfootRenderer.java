package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;
import org.devines.paratech.Paratech;
import org.devines.paratech.mob.Fastfoot;
import org.devines.paratech.mob.ModMobs;

public class FastfootRenderer extends MobEntityRenderer<Fastfoot, LivingEntityRenderState, FastfootModel> {
	private static final EntityModelLayer LAYER = new EntityModelLayer(Paratech.id("fastfoot"), "main");
	private static final Identifier TEXTURE = Paratech.id("textures/entity/fastfoot.png");

	private FastfootRenderer(EntityRendererFactory.Context context) { super(context, new FastfootModel(context.getPart(LAYER)), 0.7f); }

	static void register() {
		EntityModelLayerRegistry.registerModelLayer(LAYER, FastfootModel::textured);
		EntityRendererRegistry.register(ModMobs.FASTFOOT, FastfootRenderer::new);
	}

	@Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
	@Override public Identifier getTexture(LivingEntityRenderState state) { return TEXTURE; }
}
