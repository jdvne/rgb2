package org.devines.briars.client;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;

/**
 * The crown of thorns on a head, player or mob: two canes laid around it above the eyes, tilted against each other so that they cross, with thorns
 * standing up and out of them. A model of its own, because a helmet's texture is stretched over the whole head and ends just above it.
 * The head is 8 pixels across from y -8 (its top) to 0, and faces -z. The texture is {@code crown_worn} in {@code tools/gen_briars_textures.py}.
 */
final class CrownRenderer {
	private static final Identifier TEXTURE = Identifier.of(Briars.MOD_ID, "textures/entity/crown_of_thorns.png");
	/** For each cane its height, tilt forward and sideways (degrees), and distance from the middle of the head to its outer face: clear of a skin's hat layer (4.5). */
	private static final float[][] CANES = {{-6.6f, 5, 4, 5.6f}, {-6.4f, -5, -4, 5.8f}};
	/** Each thorn's side (0 front, then around by quarter turns), place along it, height of its foot, and lean outward and along the side (degrees). */
	private static final float[][] THORNS = {
		{0, -4.6f, -7.0f, 22, -24}, {0, -1.7f, -7.0f, 12, 10}, {0, 1.4f, -7.0f, 26, -8}, {0, 4.3f, -7.0f, 14, 20}, {0, -3.0f, -6.0f, 112, -14}, {0, 3.0f, -6.0f, 104, 16},
		{1, -3.6f, -7.0f, 26, -12}, {1, -0.4f, -7.0f, 12, 14}, {1, 2.8f, -7.0f, 24, 6}, {1, 1.2f, -6.0f, 108, 10},
		{2, -4.4f, -7.0f, 20, -20}, {2, -1.3f, -7.0f, 26, 12}, {2, 1.8f, -7.0f, 12, -10}, {2, 4.6f, -7.0f, 22, 22}, {2, -2.8f, -6.0f, 106, 12},
		{3, -3.0f, -7.0f, 14, -16}, {3, 0.3f, -7.0f, 26, 8}, {3, 3.4f, -7.0f, 14, 14}, {3, -1.4f, -6.0f, 110, -12}};

	static void register() {
		ModelPart crown = model().createModel();
		Model model = new Model.SinglePartModel(crown, RenderLayer::getArmorCutoutNoCull);
		ArmorRenderer.register((matrices, vertices, stack, entity, slot, light, wearer) -> {
			crown.copyTransform(wearer.head); // where the head is, how it is turned, and how big it is on a baby
			ArmorRenderer.renderPart(matrices, vertices, light, stack, model, TEXTURE);
		}, ModBlocks.CROWN_OF_THORNS);
	}

	private static TexturedModelData model() {
		ModelData data = new ModelData();
		for (int c = 0; c < CANES.length; c++) {
			float[] cane = CANES[c];
			ModelPartData ring = data.getRoot().addChild("cane" + c, ModelPartBuilder.create(), turned(0, cane[0], 0, cane[1], 0, cane[2]));
			for (int side = 0; side < 4; side++) // every other side a hair lower, so that they don't flicker where they overlap in the corners
				ring.addChild("side" + side, ModelPartBuilder.create().uv(0, c * 8 + side * 2).cuboid(-5.5f, -0.5f + side % 2 * 0.05f, -cane[3], 11, 1, 1), turned(0, 0, 0, 0, side * 90, 0));
		}
		for (int i = 0; i < THORNS.length; i++) {
			float[] t = THORNS[i];
			ModelPartData side = data.getRoot().addChild("thorn" + i, ModelPartBuilder.create(), turned(0, 0, 0, 0, t[0] * 90, 0));
			side.addChild("thorn", ModelPartBuilder.create().uv(24, 0).cuboid(-0.5f, -1, -0.5f, 1, 1, 1).uv(24, 2).cuboid(-0.5f, -2.7f, -0.5f, 1, 2, 1, new Dilation(-0.3f)),
				turned(t[1], t[2], -5.2f, t[3], 0, t[4]));
		}
		return TexturedModelData.of(data, 32, 16);
	}

	/** Angles in degrees. */
	private static ModelTransform turned(float x, float y, float z, float pitch, float yaw, float roll) {
		return ModelTransform.of(x, y, z, pitch * MathHelper.RADIANS_PER_DEGREE, yaw * MathHelper.RADIANS_PER_DEGREE, roll * MathHelper.RADIANS_PER_DEGREE);
	}

	private CrownRenderer() {}
}
