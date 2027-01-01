package org.devines.gunner.client;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.CrossbowPosing;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Arm;
import org.devines.gunner.Gun;
import org.devines.gunner.item.GunItem;

/**
 * How anything with a biped's arms holds a gun: leveled where it looks, the other hand under it; or with one in each hand, both arms out. Worked out
 * with the render state and applied at the end of {@code BipedEntityModel.setAngles}; a model that moves its arms after that (zombies) has to call
 * {@link #apply} again.
 */
public final class GunPoses {
	public enum Pose { NONE, RIGHT, LEFT, BOTH }

	/** Every biped's render state ({@code mixin/client/BipedStateMixin}). */
	public interface Holder {
		Pose gunner$pose();
		void gunner$setPose(Pose pose);
	}

	public static Pose of(LivingEntity who) {
		if (Gun.of(who.getMainHandStack()) == null || who.isUsingItem()) return Pose.NONE;
		if (GunItem.isAkimbo(who.getMainHandStack(), who.getOffHandStack())) return Pose.BOTH;
		return who.getMainArm() == Arm.RIGHT ? Pose.RIGHT : Pose.LEFT;
	}

	public static void apply(BipedEntityModel<?> model, BipedEntityRenderState state) {
		Pose pose = ((Holder) state).gunner$pose();
		if (pose == Pose.NONE || state.leaningPitch > 0) return;
		ModelPart right = model.rightArm, left = model.leftArm;
		right.roll = left.roll = 0;
		if (pose == Pose.BOTH) {
			right.pitch = left.pitch = -1.5707964f + model.head.pitch;
			right.yaw = model.head.yaw - 0.06f;
			left.yaw = model.head.yaw + 0.06f;
		} else CrossbowPosing.hold(right, left, model.head, pose == Pose.RIGHT);
	}

	private GunPoses() {}
}
