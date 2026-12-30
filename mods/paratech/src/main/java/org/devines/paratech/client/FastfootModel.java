package org.devines.paratech.client;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.math.MathHelper;

/** Heavy shoulders, no neck, arms to the knees, a crested head and very big feet. The boxes match {@code FASTFOOT} in the texture generator. */
public class FastfootModel extends EntityModel<FastfootModel.State> {
	/** {@code lean}: 0 upright, 1 flat in the water. {@link FastfootRenderer} lays the whole model down. */
	public static class State extends LivingEntityRenderState { public float lean; }

	private final ModelPart body, head, rightArm, leftArm, rightLeg, leftLeg;

	public FastfootModel(ModelPart root) {
		super(root);
		body = root.getChild("body");
		head = body.getChild("head");
		rightArm = body.getChild("right_arm");
		leftArm = body.getChild("left_arm");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
	}

	public static TexturedModelData textured() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		ModelPartData body = root.addChild("body", ModelPartBuilder.create().uv(0, 0).cuboid(-7, -18, -4, 14, 18, 9).uv(46, 0).cuboid(-9, -19, -4.5f, 18, 9, 10), ModelTransform.pivot(0, 7, 0));
		body.addChild("head", ModelPartBuilder.create().uv(80, 27).cuboid(-4.5f, -8, -5, 9, 9, 9).uv(80, 45).cuboid(-3.5f, -10, -4, 7, 2, 7).uv(108, 45).cuboid(-4.5f, -5, -6, 9, 2, 1), ModelTransform.pivot(0, -18, -2));
		body.addChild("right_arm", ModelPartBuilder.create().uv(58, 27).cuboid(-2.5f, -2, -3, 5, 25, 6), ModelTransform.pivot(-11, -16, 0));
		body.addChild("left_arm", ModelPartBuilder.create().uv(58, 27).mirrored().cuboid(-2.5f, -2, -3, 5, 25, 6), ModelTransform.pivot(11, -16, 0));
		root.addChild("right_leg", ModelPartBuilder.create().uv(0, 27).cuboid(-3, 0, -3, 6, 17, 6).uv(24, 27).cuboid(-3.5f, 14, -7, 7, 3, 10), ModelTransform.pivot(-3.6f, 7, 0));
		root.addChild("left_leg", ModelPartBuilder.create().uv(0, 27).mirrored().cuboid(-3, 0, -3, 6, 17, 6).uv(24, 27).cuboid(-3.5f, 14, -7, 7, 3, 10), ModelTransform.pivot(3.6f, 7, 0));
		return TexturedModelData.of(data, 128, 64);
	}

	@Override
	public void setAngles(State state) {
		super.setAngles(state);
		float stride = MathHelper.cos(state.limbFrequency * 0.6662f), far = state.limbAmplitudeMultiplier;
		body.pitch = 0.12f + 0.3f * far;
		head.yaw = state.yawDegrees * MathHelper.RADIANS_PER_DEGREE;
		head.pitch = state.pitch * MathHelper.RADIANS_PER_DEGREE - body.pitch;
		rightLeg.pitch = stride * 0.95f * far;
		leftLeg.pitch = -stride * 0.95f * far;
		float sway = MathHelper.cos(state.age * 0.06f) * 0.04f;
		rightArm.pitch = -stride * 1.05f * far - body.pitch + sway;
		leftArm.pitch = stride * 1.05f * far - body.pitch - sway;
		rightArm.roll = 0.07f;
		leftArm.roll = -0.07f;
		if (state.lean > 0) swim(state);
	}

	/** A front crawl: each arm goes round, down through the water and back over it, and the feet kick. */
	private void swim(State state) {
		float lean = state.lean, stroke = state.limbFrequency * 0.45f + state.age * 0.08f, kick = MathHelper.cos(stroke * 3) * 0.4f;
		body.pitch *= 1 - lean;
		body.yaw = MathHelper.sin(stroke) * 0.15f * lean;
		head.pitch = MathHelper.lerp(lean, head.pitch, -1.1f);
		rightArm.pitch = MathHelper.lerpAngleRadians(lean, rightArm.pitch, stroke);
		leftArm.pitch = MathHelper.lerpAngleRadians(lean, leftArm.pitch, stroke + MathHelper.PI);
		rightLeg.pitch = MathHelper.lerp(lean, rightLeg.pitch, kick);
		leftLeg.pitch = MathHelper.lerp(lean, leftLeg.pitch, -kick);
	}
}
