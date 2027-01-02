package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.IronGolemEntityRenderer;
import net.minecraft.client.render.entity.SnowGolemEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gun;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * How those who aren't shaped like a player hold a gun: vexes and allays with the arms they have, golems in a fist or on a stick, for which vanilla draws no items at all. Called at the
 * end of each model's {@code setAngles}. {@code tools/gunner_holders_sheet.py} reads the numbers from here and draws them all.
 */
public final class Holders {
	/** An allay's two arms meet on the grip: radians. */
	static final float ALLAY_IN = 0.25f;
	/** An iron golem's right arm, forward; where on it the grip is, in pixels; and how large the gun. */
	static final float GOLEM_RIGHT = -0.9f, GOLEM_HAND_X = -11, GOLEM_HAND_Y = 26, GOLEM_HAND_Z = 0, GOLEM_SCALE = 1.5f;
	/** A snow golem's sticks: pixels from the middle, how far they turn in and hang, how far out on the right one the grip is, and how large the gun. */
	static final float SNOW_ARM_X = 4.5f, SNOW_RIGHT_IN = 0.15f, SNOW_LEFT_IN = 0.6f, SNOW_DROOP = 0.2f, SNOW_HAND = 9, SNOW_SCALE = 1;

	/** A golem's render state ({@code mixin/client/GolemStateMixin}). */
	public interface Holder { ItemRenderState gunner$gun(); }

	static void register() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof IronGolemEntityRenderer golem) helper.register(new InHand(golem, GOLEM_SCALE));
			if (renderer instanceof SnowGolemEntityRenderer golem) helper.register(new InHand(golem, SNOW_SCALE));
		});
	}

	/** Takes note of a golem's gun; of nothing else it may have in its hand. */
	public static void see(LivingEntity golem, Holder state) {
		ItemStack stack = golem.getMainHandStack();
		MinecraftClient.getInstance().getItemModelManager().updateForLivingEntity(state.gunner$gun(), Gun.of(stack) == null ? ItemStack.EMPTY : stack, ModelTransformationMode.THIRD_PERSON_RIGHT_HAND, false, golem);
	}

	/** The body turns with the head, both arms out. Its model takes the gun along with the right one. */
	public static void vex(ModelPart head, ModelPart body, ModelPart right, ModelPart left, boolean leftHanded) {
		body.yaw = head.yaw;
		level(right, leftHanded ? -0.6f : -0.3f, 0.1f, head, body);
		level(left, leftHanded ? 0.3f : 0.6f, 0.07f, head, body);
	}

	/** An allay's model hangs what it holds between its arms, and turns it by the right one's pitch. */
	public static void allay(ModelPart head, ModelPart body, ModelPart right, ModelPart left) {
		body.yaw = head.yaw;
		level(right, -ALLAY_IN, 0, head, body);
		level(left, ALLAY_IN, 0, head, body);
	}

	private static void level(ModelPart arm, float in, float down, ModelPart head, ModelPart body) {
		arm.pitch = -MathHelper.HALF_PI + down + head.pitch - body.pitch;
		arm.yaw = in;
		arm.roll = 0;
	}

	/** @param swings it is punching, which the gun goes along with */
	public static void ironGolem(ModelPart head, ModelPart right, boolean swings) {
		if (!swings) right.pitch = GOLEM_RIGHT + head.pitch;
		right.yaw = head.yaw;
	}

	public static void snowGolem(ModelPart head, ModelPart right, ModelPart left) {
		stick(right, head.yaw, -SNOW_ARM_X, -SNOW_RIGHT_IN);
		stick(left, head.yaw, SNOW_ARM_X, SNOW_LEFT_IN);
	}

	/** A stick runs along its own x: this points it ahead. */
	private static void stick(ModelPart arm, float yaw, float x, float in) {
		arm.pivotX = x * MathHelper.cos(yaw);
		arm.pivotZ = -x * MathHelper.sin(yaw);
		arm.yaw = yaw + MathHelper.HALF_PI + in;
		arm.roll = Math.signum(x) * SNOW_DROOP;
	}

	/** About where the gun of one of these ends, for the flash and the streaks: null for anybody else. */
	static Vec3d muzzle(LivingEntity who, float delta) {
		double ahead, side, down;
		switch (who) {
			case IronGolemEntity g -> { ahead = 2.6; side = 0.69; down = 1.1; }
			case SnowGolemEntity g -> { ahead = 1.2; side = 0.25; down = 0.6; }
			case VexEntity v -> { ahead = 0.5; side = 0.1; down = 0.05; }
			case AllayEntity a -> { ahead = 0.6; side = 0; down = 0.03; }
			default -> { return null; }
		}
		return who.getCameraPosVec(delta).add(who.getRotationVec(delta).multiply(ahead)).add(Vec3d.fromPolar(0, who.getYaw(delta) + 90).multiply(side)).add(0, -down, 0);
	}

	/** The gun, its grip where the hand is, pointing where the golem looks whatever the arm does. */
	private static final class InHand extends FeatureRenderer<LivingEntityRenderState, EntityModel<LivingEntityRenderState>> {
		private final float scale;

		@SuppressWarnings("unchecked") InHand(FeatureRendererContext<?, ?> golem, float scale) {
			super((FeatureRendererContext<LivingEntityRenderState, EntityModel<LivingEntityRenderState>>) golem);
			this.scale = scale;
		}

		@Override
		public void render(MatrixStack matrices, VertexConsumerProvider consumers, int light, LivingEntityRenderState state, float yaw, float pitch) {
			ItemRenderState gun = ((Holder) state).gunner$gun();
			if (gun.isEmpty() || state.invisible) return;
			MatrixStack arm = new MatrixStack();
			((Arms) getContextModel()).gunner$toHand(arm);
			Vector3f hand = new Matrix4f(arm.peek().getPositionMatrix()).transformPosition(new Vector3f());
			matrices.push();
			matrices.translate(hand.x, hand.y, hand.z);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch - 90));
			matrices.scale(scale, scale, scale);
			matrices.translate(1 / 16f, -0.606f, 0.0375f); // what follows, HeldItemFeatureRenderer's own, puts the grip there
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
			matrices.translate(1 / 16f, 0.125f, -0.625f);
			gun.render(matrices, consumers, light, OverlayTexture.DEFAULT_UV);
			matrices.pop();
		}
	}

	/** A golem's model, which knows where its hand is ({@code mixin/client/IronGolemPoseMixin}, {@code SnowGolemPoseMixin}). */
	public interface Arms { void gunner$toHand(MatrixStack matrices); }

	public static void toIronHand(MatrixStack matrices, ModelPart right) {
		right.rotate(matrices);
		matrices.translate(GOLEM_HAND_X / 16, GOLEM_HAND_Y / 16, GOLEM_HAND_Z / 16);
	}

	public static void toSnowHand(MatrixStack matrices, ModelPart right) {
		right.rotate(matrices);
		matrices.translate(SNOW_HAND / 16, 1 / 16f, 0);
	}

	private Holders() {}
}
