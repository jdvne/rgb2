package org.devines.gunner.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.move.Lean;
import org.devines.gunner.move.Moves;
import org.joml.Vector3f;

/** How a body looks that leans, slides or aims a gun lying down. The crawling itself is vanilla's. */
public final class MovePoses {
	/** How far back a slider lies, in degrees, and how far forward that puts the feet. */
	private static final float BACK = 76, FEET = 0.75f;

	/** What a player's render state carries ({@code mixin/client/MoveStateMixin}). */
	public static final class Look {
		/** Turning round this by {@code angle} puts the head over where the eye is. */
		final Vector3f ahead = new Vector3f();
		float angle, slid;
	}

	public interface Holder { Look gunner$look(); }

	public static void fill(PlayerEntity player, Look look, float delta) {
		Vec3d lean = Lean.offset(player, delta);
		look.angle = lean == Vec3d.ZERO ? 0 : (float) Math.asin(Math.min(0.9, lean.length() / player.getStandingEyeHeight()));
		if (look.angle != 0) { // ahead is a quarter turn to the left of where it leans
			Vec3d way = lean.normalize();
			look.ahead.set((float) way.z, 0, (float) -way.x);
		}
		float s = Moves.slid(player, delta);
		look.slid = s * s * (3 - 2 * s);
	}

	/** Before the body is turned the way it faces. */
	public static void lean(Look look, MatrixStack matrices) { if (look.angle != 0) matrices.multiply(RotationAxis.of(look.ahead).rotation(look.angle)); }

	/** And after. */
	public static void slide(Look look, MatrixStack matrices) {
		if (look.slid == 0) return;
		matrices.translate(0, 0.12f * look.slid, -FEET * look.slid);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(BACK * look.slid));
	}

	/** Lying on the back, the head up to look ahead and one knee bent. Before the gun's pose, which follows the head. */
	static void slide(BipedEntityModel<?> model, BipedEntityRenderState state) {
		if (!(state instanceof Holder holder) || holder.gunner$look().slid == 0) return;
		float s = holder.gunner$look().slid;
		model.head.pitch += s * BACK * MathHelper.RADIANS_PER_DEGREE;
		model.rightLeg.pitch = MathHelper.lerp(s, model.rightLeg.pitch, 0.1f);
		model.leftLeg.pitch = MathHelper.lerp(s, model.leftLeg.pitch, -0.5f);
	}

	static boolean isProne(BipedEntityRenderState state) { return state.isSwimming && !state.touchingWater; }

	/** On the belly with a gun: the head up, and the arms straight ahead, which is over the head. To the side is a roll here, since the body's back is up. */
	static void prone(BipedEntityModel<?> model, BipedEntityRenderState state, GunPoses.Pose pose) {
		float down = state.leaningPitch, look = state.pitch * MathHelper.RADIANS_PER_DEGREE, side = -state.yawDegrees * MathHelper.RADIANS_PER_DEGREE;
		set(model.head, down, look - MathHelper.HALF_PI, side);
		boolean both = pose == GunPoses.Pose.BOTH, right = pose == GunPoses.Pose.RIGHT || pose == GunPoses.Pose.AIMED_RIGHT;
		set(model.rightArm, down, look - MathHelper.PI, side + (both ? 0 : right ? 0.1f : 0.65f));
		set(model.leftArm, down, look - MathHelper.PI, side - (both ? 0 : right ? 0.65f : 0.1f));
	}

	private static void set(ModelPart part, float down, float pitch, float roll) {
		part.pitch = MathHelper.lerp(down, part.pitch, pitch);
		part.yaw = MathHelper.lerp(down, MathHelper.wrapDegrees(part.yaw * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE, 0);
		part.roll = MathHelper.lerp(down, MathHelper.wrapDegrees(part.roll * MathHelper.DEGREES_PER_RADIAN) * MathHelper.RADIANS_PER_DEGREE, roll);
	}

	private MovePoses() {}
}
