package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;
import org.devines.gunner.Gunner;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.ModMobs;

public class DoglinRenderer extends BipedEntityRenderer<Doglin, DoglinModel.State, DoglinModel> {
	private static final EntityModelLayer LAYER = new EntityModelLayer(Gunner.id("doglin"), "main");
	private static final Identifier[] TEXTURES = {texture("grunt"), texture("raider"), texture("sergeant")};

	private DoglinRenderer(EntityRendererFactory.Context context) { super(context, new DoglinModel(context.getPart(LAYER)), 0.5f); }

	private static Identifier texture(String outfit) { return Gunner.id("textures/entity/doglin_" + outfit + ".png"); }

	static void register() {
		EntityModelLayerRegistry.registerModelLayer(LAYER, DoglinModel::textured);
		EntityRendererRegistry.register(ModMobs.DOGLIN, DoglinRenderer::new);
	}

	@Override public DoglinModel.State createRenderState() { return new DoglinModel.State(); }
	@Override public Identifier getTexture(DoglinModel.State state) { return TEXTURES[state.outfit]; }

	@Override
	public void updateRenderState(Doglin entity, DoglinModel.State state, float tickDelta) {
		super.updateRenderState(entity, state, tickDelta);
		state.outfit = entity.outfit();
	}
}
