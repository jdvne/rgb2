package org.devines.gunner.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.devines.gunner.Gun;

/** The gun in your own hand: a shot kicks it back and up, a reload dips it, and aiming raises it to the eye. */
public final class GunHand {
	public static void move(MatrixStack matrices, Gun gun, Hand hand, float delta) {
		float aim = hand == Hand.MAIN_HAND ? Scope.raised(delta) : 0;
		Sights.raise(matrices, gun, MinecraftClient.getInstance().player.getMainArm() == Arm.LEFT, aim, delta);
		float kick = GunControl.kick(hand, delta), dip = 0;
		if (GunControl.reloadLeft > 0) {
			float done = GunControl.reloadTotal - GunControl.reloadLeft + delta, left = GunControl.reloadLeft - delta;
			dip = MathHelper.clamp(Math.min(done, left) / 5, 0, 1);
		}
		if (kick < 0.01f && dip == 0) return;
		matrices.translate(0, 0.02f * kick - 0.18f * dip, (0.16f - 0.1f * aim) * kick + 0.05f * dip);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees((5 - 3 * aim) * kick - 22 * dip));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees((hand == Hand.MAIN_HAND ? 10 : -10) * dip));
	}

	private GunHand() {}
}
