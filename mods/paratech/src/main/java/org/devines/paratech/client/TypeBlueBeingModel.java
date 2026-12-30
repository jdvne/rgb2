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

/** A person drawn out to nearly three blocks, thin-limbed and with nothing for a face. The boxes match {@code BEING} in the texture generator. */
public class TypeBlueBeingModel extends EntityModel<LivingEntityRenderState> {
	private final ModelPart head, rightArm, leftArm, rightLeg, leftLeg;

	public TypeBlueBeingModel(ModelPart root) {
		super(root);
		head = root.getChild("head");
		rightArm = root.getChild("right_arm");
		leftArm = root.getChild("left_arm");
		rightLeg = root.getChild("right_leg");
		leftLeg = root.getChild("left_leg");
	}

	/** Feet at 24, the top of the head at -23. */
	public static TexturedModelData textured() {
		ModelData data = new ModelData();
		ModelPartData root = data.getRoot();
		root.addChild("head", ModelPartBuilder.create().uv(0, 0).cuboid(-3.5f, -10, -3.5f, 7, 10, 7), ModelTransform.pivot(0, -13, 0));
		root.addChild("torso", ModelPartBuilder.create().uv(28, 0).cuboid(-4, 0, -2, 8, 15, 4), ModelTransform.pivot(0, -13, 0));
		root.addChild("right_arm", ModelPartBuilder.create().uv(0, 19).cuboid(-1.5f, -1, -1.5f, 3, 24, 3), ModelTransform.pivot(-5.5f, -12, 0));
		root.addChild("left_arm", ModelPartBuilder.create().uv(0, 19).mirrored().cuboid(-1.5f, -1, -1.5f, 3, 24, 3), ModelTransform.pivot(5.5f, -12, 0));
		root.addChild("right_leg", ModelPartBuilder.create().uv(12, 19).cuboid(-1.5f, 0, -1.5f, 3, 22, 3), ModelTransform.pivot(-2.2f, 2, 0));
		root.addChild("left_leg", ModelPartBuilder.create().uv(12, 19).mirrored().cuboid(-1.5f, 0, -1.5f, 3, 22, 3), ModelTransform.pivot(2.2f, 2, 0));
		return TexturedModelData.of(data, 64, 64);
	}

	@Override
	public void setAngles(LivingEntityRenderState state) {
		super.setAngles(state);
		float stride = MathHelper.cos(state.limbFrequency * 0.5f), far = Math.min(1, state.limbAmplitudeMultiplier), sway = MathHelper.cos(state.age * 0.05f) * 0.05f;
		head.yaw = state.yawDegrees * MathHelper.RADIANS_PER_DEGREE;
		head.pitch = state.pitch * MathHelper.RADIANS_PER_DEGREE;
		rightLeg.pitch = stride * 0.7f * far;
		leftLeg.pitch = -stride * 0.7f * far;
		rightArm.pitch = -stride * 0.5f * far + sway;
		leftArm.pitch = stride * 0.5f * far - sway;
		rightArm.roll = 0.05f + sway * 0.5f;
		leftArm.roll = -0.05f - sway * 0.5f;
	}
}
