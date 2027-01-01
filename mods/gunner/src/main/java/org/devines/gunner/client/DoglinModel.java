package org.devines.gunner.client;

import net.minecraft.client.model.Dilation;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.math.MathHelper;

/** A biped with a dog's head and tail, in fatigues and a vest; each outfit has its own headgear and pack. Its boxes are BOXES in tools/gen_gunner_doglin.py: change both together. */
public class DoglinModel extends BipedEntityModel<DoglinModel.State> {
	public static final class State extends BipedEntityRenderState {
		public int outfit;
	}

	private final ModelPart rightEar, leftEar, helmet, band, knot, beret, pack, antenna, tail;

	public DoglinModel(ModelPart root) {
		super(root);
		rightEar = head.getChild("right_ear");
		leftEar = head.getChild("left_ear");
		helmet = head.getChild("helmet");
		band = head.getChild("band");
		knot = head.getChild("knot");
		beret = head.getChild("beret");
		pack = body.getChild("pack");
		antenna = body.getChild("antenna");
		tail = body.getChild("tail");
	}

	private static ModelPartBuilder box(int u, int v, float x, float y, float z, float w, float h, float d, float fat) {
		return ModelPartBuilder.create().uv(u, v).cuboid(x, y, z, w, h, d, new Dilation(fat));
	}

	static TexturedModelData textured() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		ModelPartData head = root.addChild("head", box(0, 0, -4, -8, -4, 8, 8, 8, 0).uv(64, 0).cuboid(-2, -4, -8, 4, 3, 4).uv(64, 8).cuboid(-1.5f, -1, -7, 3, 1, 3).uv(76, 8).cuboid(-1, -4.6f, -8.5f, 2, 2, 1), ModelTransform.NONE);
		head.addChild("hat", ModelPartBuilder.create(), ModelTransform.NONE);
		head.addChild("right_ear", box(80, 0, -1.5f, -5, -0.5f, 3, 5, 1, 0), ModelTransform.of(-3.6f, -7, -0.5f, 0, 0.2f, -0.35f));
		head.addChild("left_ear", box(80, 0, -1.5f, -5, -0.5f, 3, 5, 1, 0), ModelTransform.of(3.6f, -7, -0.5f, 0, -0.2f, 0.35f));
		head.addChild("helmet", box(64, 16, -4.5f, -9, -4.5f, 9, 4, 9, 0), ModelTransform.NONE);
		head.addChild("band", box(32, 0, -4, -8, -4, 8, 8, 8, 0.3f), ModelTransform.NONE);
		head.addChild("knot", box(106, 0, -1, 0, 0, 2, 5, 1, 0), ModelTransform.of(3.2f, -6, 4.2f, 0.25f, 0, -0.3f));
		head.addChild("beret", box(64, 44, -5, -1.5f, -5, 10, 2, 10, 0), ModelTransform.of(0.7f, -8, 0, 0, 0, 0.14f));
		ModelPartData body = root.addChild("body", box(16, 16, -4, 0, -2, 8, 12, 4, 0).uv(0, 32).cuboid(-4, 0.6f, -2, 8, 9, 4, new Dilation(0.55f))
			.uv(24, 32).cuboid(-3.4f, 6, -3.7f, 2, 3, 1, new Dilation(0.1f)).uv(24, 32).cuboid(-1, 6, -3.7f, 2, 3, 1, new Dilation(0.1f)).uv(24, 32).cuboid(1.4f, 6, -3.7f, 2, 3, 1, new Dilation(0.1f)), ModelTransform.NONE);
		body.addChild("pack", box(32, 32, -3, 1, 2.6f, 6, 8, 3, 0), ModelTransform.NONE);
		body.addChild("antenna", box(100, 0, 1.5f, -8, 4, 1, 9, 1, -0.2f), ModelTransform.NONE);
		body.addChild("tail", box(90, 0, -1, 0, -1, 2, 8, 2, 0), ModelTransform.of(0, 10.5f, 2, 0.75f, 0, 0));
		root.addChild("right_arm", box(40, 16, -3, -2, -2, 4, 12, 4, 0), ModelTransform.pivot(-5, 2, 0));
		root.addChild("left_arm", box(40, 48, -1, -2, -2, 4, 12, 4, 0), ModelTransform.pivot(5, 2, 0));
		root.addChild("right_leg", box(0, 16, -2, 0, -2, 4, 12, 4, 0).uv(50, 32).cuboid(-2, 8, -2, 4, 4, 4, new Dilation(0.3f)), ModelTransform.pivot(-1.9f, 12, 0));
		root.addChild("left_leg", box(0, 16, -2, 0, -2, 4, 12, 4, 0).uv(50, 32).cuboid(-2, 8, -2, 4, 4, 4, new Dilation(0.3f)), ModelTransform.pivot(1.9f, 12, 0));
		return TexturedModelData.of(data, 128, 64);
	}

	@Override
	public void setAngles(State state) {
		super.setAngles(state);
		helmet.visible = state.outfit == 0;
		band.visible = knot.visible = state.outfit == 1;
		beret.visible = antenna.visible = state.outfit == 2;
		pack.visible = state.outfit != 1;
		float step = state.limbFrequency * 0.6662f, speed = state.limbAmplitudeMultiplier;
		tail.yaw = MathHelper.cos(step) * 0.5f * speed + MathHelper.sin(state.age * 0.12f) * 0.12f;
		float flick = MathHelper.sin(state.age * 0.07f);
		rightEar.roll = -0.35f - 0.1f * Math.max(0, flick);
		leftEar.roll = 0.35f + 0.1f * Math.max(0, -flick);
		rightEar.pitch = leftEar.pitch = -0.25f * speed;
	}
}
