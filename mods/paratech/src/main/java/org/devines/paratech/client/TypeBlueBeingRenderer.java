package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;
import org.devines.paratech.Paratech;
import org.devines.paratech.mob.ModMobs;
import org.devines.paratech.mob.TypeBlueBeing;

public class TypeBlueBeingRenderer extends MobEntityRenderer<TypeBlueBeing, LivingEntityRenderState, TypeBlueBeingModel> {
	private static final EntityModelLayer LAYER = new EntityModelLayer(Paratech.id("type_blue_being"), "main");
	private static final Identifier TEXTURE = Paratech.id("textures/entity/type_blue_being.png");

	private TypeBlueBeingRenderer(EntityRendererFactory.Context context) { super(context, new TypeBlueBeingModel(context.getPart(LAYER)), 0.4f); }

	static void register() {
		EntityModelLayerRegistry.registerModelLayer(LAYER, TypeBlueBeingModel::textured);
		EntityRendererRegistry.register(ModMobs.TYPE_BLUE_BEING, TypeBlueBeingRenderer::new);
	}

	@Override public LivingEntityRenderState createRenderState() { return new LivingEntityRenderState(); }
	@Override public Identifier getTexture(LivingEntityRenderState state) { return TEXTURE; }
}
