package org.devines.gunner.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.CrossbowPosing;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;
import org.devines.gunner.item.GunItem;

/**
 * How anything with a biped's arms holds a gun: leveled where it looks, the other hand under it; or with one in each hand, both arms out. Worked out
 * with the render state and applied at the end of {@code BipedEntityModel.setAngles}; a model that moves its arms after that (zombies) has to call
 * {@link #apply} again.
 */
public final class GunPoses {
	public enum Pose { NONE, RIGHT, LEFT, BOTH, AIMED_RIGHT, AIMED_LEFT }

	/** The render state of everybody with arms ({@code mixin/client/ArmedStateMixin}). */
	public interface Holder {
		Pose gunner$pose();
		void gunner$setPose(Pose pose);
	}

	public static Pose of(LivingEntity who) {
		if (Gun.of(who.getMainHandStack()) == null || who.isUsingItem()) return Pose.NONE;
		if (GunItem.isAkimbo(who.getMainHandStack(), who.getOffHandStack())) return Pose.BOTH;
		boolean right = who.getMainArm() == Arm.RIGHT;
		if (who.hasAttached(ModData.SCOPED)) return right ? Pose.AIMED_RIGHT : Pose.AIMED_LEFT;
		return right ? Pose.RIGHT : Pose.LEFT;
	}

	public static void apply(BipedEntityModel<?> model, BipedEntityRenderState state) {
		Pose pose = ((Holder) state).gunner$pose();
		MovePoses.slide(model, state);
		if (pose == Pose.NONE) return;
		if (state.leaningPitch > 0) {
			if (MovePoses.isProne(state)) MovePoses.prone(model, state, pose);
			return;
		}
		ModelPart right = model.rightArm, left = model.leftArm;
		right.roll = left.roll = 0;
		if (pose == Pose.BOTH) {
			right.pitch = left.pitch = -1.5707964f + model.head.pitch;
			right.yaw = model.head.yaw - 0.06f;
			left.yaw = model.head.yaw + 0.06f;
		} else {
			boolean mainRight = pose == Pose.RIGHT || pose == Pose.AIMED_RIGHT;
			CrossbowPosing.hold(right, left, model.head, mainRight);
			if (pose == Pose.RIGHT || pose == Pose.LEFT) return;
			// aiming: the gun up at the eye, and level
			ModelPart holds = mainRight ? right : left;
			right.pivotY -= 2;
			left.pivotY -= 2;
			holds.pitch = -1.5707964f + model.head.pitch;
			holds.yaw = model.head.yaw + (mainRight ? -0.12f : 0.12f);
		}
	}

	private GunPoses() {}
}
