package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.util.Identifier;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModItems;

/** The Ammunition Satchel worn: a strap of cartridges across the chest and the bag low on the back, clear of the arms. Its boxes are SATCHEL in {@code tools/gen_gunner_armor.py}: change both together. */
final class SatchelRenderer {
	private static final Identifier TEXTURE = Gunner.id("textures/entity/equipment/ammunition_satchel.png");

	static void register() {
		ModelPart bag = BombSuitRenderer.model(ModelPartBuilder.create().uv(16, 16).cuboid(-4, 0, -2, 8, 12, 4, new Dilation(0.6f)).uv(0, 0).cuboid(-2.5f, 6, 2.6f, 7, 6, 3), null, 64, 32);
		ArmorRenderer.register((matrices, vertices, stack, entity, slot, light, wearer) -> {
			bag.getChild("one").copyTransform(wearer.body);
			ArmorRenderer.renderPart(matrices, vertices, light, stack, BombSuitRenderer.whole(bag), TEXTURE);
		}, ModItems.AMMUNITION_SATCHEL);
	}

	private SatchelRenderer() {}
}
