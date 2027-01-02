package org.devines.gunner.move;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.gunner.Tuning;

/**
 * Leaning round a corner: aiming and crouching, left and right lean instead of stepping. The eye goes out sideways, as far as there is room, and with it what can be hit.
 * The collision box stays where the feet are. Worked out the same on both sides from where the player is, where they look and {@code ModData.LEAN}.
 */
public final class Lean {
	/** To which side these keys lean: 1 right, -1 left, 0 neither. */
	public static int side(PlayerEntity player, boolean left, boolean right, boolean aiming) {
		if (left == right || !aiming || !player.isSneaking() || player.getPose() != EntityPose.CROUCHING || player.getAbilities().flying || player.hasVehicle()) return 0;
		return right ? 1 : -1;
	}

	/** How far out the eye is now, sideways. */
	public static Vec3d offset(Entity who) { return offset(who, 1); }

	public static Vec3d offset(Entity who, float delta) { return out(who, delta) == 0 ? Vec3d.ZERO : offset(who, who.getCameraPosVec(delta), delta); }

	/** The same from an eye that is somewhere else (the camera lags behind when its height changes). */
	public static Vec3d offset(Entity who, Vec3d eye, float delta) {
		double out = out(who, delta);
		if (out == 0) return Vec3d.ZERO;
		// with a tick's share it is the head's yaw, which the server turns a tick later than the look that aims a shot
		float yaw = who.getWorld().isClient ? who.getYaw(delta) : who.getYaw();
		Vec3d way = Vec3d.fromPolar(0, yaw + (out < 0 ? -90 : 90));
		return way.multiply(room(who.getWorld(), who, eye, way, Math.abs(out) * Tuning.LEAN));
	}

	/** -1 to 1, eased: how far over, if nothing is in the way. */
	public static double out(Entity who, float delta) {
		Moves.State s = who instanceof PlayerEntity ? who.getAttached(Moves.STATE) : null;
		if (s == null || s.out == 0 && s.lastOut == 0) return 0;
		double x = MathHelper.lerp(delta, s.lastOut, s.out), a = Math.abs(x);
		return Math.signum(x) * a * a * (3 - 2 * a);
	}

	/** From where a player looks and shoots. */
	public static Vec3d eye(LivingEntity who) { return who.getEyePos().add(offset(who)); }

	/** What others can hit: from where the player stands to where they lean. Never less than when upright, so that leaning isn't a way to dodge. */
	public static Box reach(Entity who, Box box) {
		Vec3d offset = offset(who);
		return offset == Vec3d.ZERO ? box : box.stretch(offset);
	}

	/** How much of {@code want} a head can go that way before something solid is in its way. */
	public static double room(World world, Entity who, Vec3d eye, Vec3d way, double want) {
		Box head = Box.of(eye, Tuning.LEAN_HEAD, Tuning.LEAN_HEAD, Tuning.LEAN_HEAD);
		double free = 0;
		while (free < want) {
			double next = Math.min(want, free + 0.05);
			if (!world.isSpaceEmpty(who, head.offset(way.multiply(next)))) break;
			free = next;
		}
		return free;
	}

	/** One tick nearer to that side. */
	static float step(float out, int side) { return out < side ? Math.min(side, out + 1f / Tuning.LEAN_TICKS) : Math.max(side, out - 1f / Tuning.LEAN_TICKS); }

	private Lean() {}
}
