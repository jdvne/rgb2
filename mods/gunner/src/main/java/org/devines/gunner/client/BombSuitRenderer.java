package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import org.devines.gunner.Armor;
import org.devines.gunner.Gunner;

/** The Bomb Suit on a body, player or mob: thicker than armor can be made to look. Its boxes are BOXES in {@code tools/gen_gunner_armor.py}: change both together. */
final class BombSuitRenderer {
	private static final Identifier TEXTURE = Gunner.id("textures/entity/equipment/bomb_suit.png");

	static void register() {
		ModelPart helmet = model(ModelPartBuilder.create().uv(0, 0).cuboid(-5, -10, -5, 10, 10, 10), null);
		ArmorRenderer.register((matrices, vertices, stack, entity, slot, light, wearer) -> {
			helmet.getChild("one").copyTransform(wearer.head);
			ArmorRenderer.renderPart(matrices, vertices, light, stack, whole(helmet), TEXTURE);
		}, Armor.BOMB_SUIT_HELMET.item());

		ModelPart body = model(ModelPartBuilder.create().uv(0, 34).cuboid(-5, 0, -3.5f, 10, 13, 7).uv(0, 20).cuboid(-6, -2, -4.5f, 12, 5, 9).uv(34, 34).cuboid(-3, 2, 3.5f, 6, 7, 2).uv(34, 43).cuboid(-4, 12, -4, 8, 5, 2), null),
			arms = model(ModelPartBuilder.create().uv(40, 0).cuboid(-3.5f, -2.5f, -3, 6, 12, 6), ModelPartBuilder.create().uv(40, 0).mirrored().cuboid(-2.5f, -2.5f, -3, 6, 12, 6));
		ArmorRenderer.register((matrices, vertices, stack, entity, slot, light, wearer) -> {
			body.getChild("one").copyTransform(wearer.body);
			arms.getChild("one").copyTransform(wearer.rightArm);
			arms.getChild("other").copyTransform(wearer.leftArm);
			for (ModelPart m : new ModelPart[]{body, arms}) ArmorRenderer.renderPart(matrices, vertices, light, stack, whole(m), TEXTURE);
		}, Armor.BOMB_SUIT_JACKET.item());

		legs(Armor.BOMB_SUIT_TROUSERS, model(ModelPartBuilder.create().uv(64, 0).cuboid(-2.5f, 0, -3, 5, 10, 6), ModelPartBuilder.create().uv(64, 0).mirrored().cuboid(-2.5f, 0, -3, 5, 10, 6)));
		legs(Armor.BOMB_SUIT_BOOTS, model(ModelPartBuilder.create().uv(64, 18).cuboid(-3, 8, -4, 6, 4, 7), ModelPartBuilder.create().uv(64, 18).mirrored().cuboid(-3, 8, -4, 6, 4, 7)));
	}

	private static void legs(Armor piece, ModelPart legs) {
		ArmorRenderer.register((matrices, vertices, stack, entity, slot, light, wearer) -> {
			legs.getChild("one").copyTransform(wearer.rightLeg);
			legs.getChild("other").copyTransform(wearer.leftLeg);
			ArmorRenderer.renderPart(matrices, vertices, light, stack, whole(legs), TEXTURE);
		}, piece.item());
	}

	static Model whole(ModelPart root) { return new Model.SinglePartModel(root, RenderLayer::getArmorCutoutNoCull); }

	private static ModelPart model(ModelPartBuilder one, ModelPartBuilder other) { return model(one, other, 96, 64); }

	static ModelPart model(ModelPartBuilder one, ModelPartBuilder other, int wide, int high) {
		ModelData data = new ModelData();
		data.getRoot().addChild("one", one, ModelTransform.NONE);
		if (other != null) data.getRoot().addChild("other", other, ModelTransform.NONE);
		return TexturedModelData.of(data, wide, high).createModel();
	}

	private BombSuitRenderer() {}
}
