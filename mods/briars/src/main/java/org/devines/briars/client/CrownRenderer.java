package org.devines.briars.client;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;

/**
 * The crown of thorns on a head, player or mob: a flat ring with a looser, thorny strand just outside it, like a helmet's two layers but worn
 * {@link #RAISED} pixels higher, so that it stays above the eyes. The texture is {@code crown_worn} in {@code tools/gen_briars_textures.py}.
 */
final class CrownRenderer {
	private static final Identifier TEXTURE = Identifier.of(Briars.MOD_ID, "textures/entity/crown_of_thorns.png");
	/** The eyes start 4 pixels below the top of the head; the lowest thorn on the front ends 7 below the top of the texture. */
	private static final float RAISED = 3;

	static void register() {
		ModelPart crown = model().createModel();
		Model model = new Model.SinglePartModel(crown, RenderLayer::getArmorCutoutNoCull);
		ArmorRenderer.register((matrices, vertices, stack, entity, slot, light, wearer) -> {
			crown.copyTransform(wearer.head); // where the head is, how it is turned, and how big it is on a baby
			ArmorRenderer.renderPart(matrices, vertices, light, stack, model, TEXTURE);
		}, ModBlocks.CROWN_OF_THORNS);
	}

	/** Wider than the head, as a helmet is, but no taller, or the thorns would be stretched down over the eyes. */
	private static TexturedModelData model() {
		ModelData data = new ModelData();
		data.getRoot().addChild("crown", ModelPartBuilder.create()
			.uv(0, 0).cuboid(-4, -8 - RAISED, -4, 8, 8, 8, new Dilation(1, 0, 1))
			.uv(32, 0).cuboid(-4, -8 - RAISED, -4, 8, 8, 8, new Dilation(1.5f, 0, 1.5f)), ModelTransform.NONE);
		return TexturedModelData.of(data, 64, 32);
	}

	private CrownRenderer() {}
}
