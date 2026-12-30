package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.devines.paratech.Paratech;
import org.devines.paratech.mob.Fastfoot;
import org.devines.paratech.mob.ModMobs;

public class FastfootRenderer extends MobEntityRenderer<Fastfoot, FastfootModel.State, FastfootModel> {
	private static final EntityModelLayer LAYER = new EntityModelLayer(Paratech.id("fastfoot"), "main");
	private static final Identifier TEXTURE = Paratech.id("textures/entity/fastfoot.png");

	private FastfootRenderer(EntityRendererFactory.Context context) { super(context, new FastfootModel(context.getPart(LAYER)), 0.7f); }

	static void register() {
		EntityModelLayerRegistry.registerModelLayer(LAYER, FastfootModel::textured);
		EntityRendererRegistry.register(ModMobs.FASTFOOT, FastfootRenderer::new);
	}

	@Override public FastfootModel.State createRenderState() { return new FastfootModel.State(); }
	@Override public Identifier getTexture(FastfootModel.State state) { return TEXTURE; }

	@Override
	public void updateRenderState(Fastfoot entity, FastfootModel.State state, float tickDelta) {
		super.updateRenderState(entity, state, tickDelta);
		state.lean = entity.lean(tickDelta);
	}

	/** Face down in the water, head a little higher than the feet, and the middle over where it is. */
	@Override
	protected void setupTransforms(FastfootModel.State state, MatrixStack matrices, float bodyYaw, float baseHeight) {
		super.setupTransforms(state, matrices, bodyYaw, baseHeight);
		if (state.lean == 0) return;
		matrices.translate(0, 0.4f * state.lean, 0);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-82 * state.lean));
		matrices.translate(0, -1.3f * state.lean, 0);
	}
}
