package org.devines.gunner.move;

import net.minecraft.entity.EntityPose;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.ModData;
import org.devines.gunner.Tuning;
import org.devines.gunner.mixin.VelocityMultiplierInvoker;
import org.jetbrains.annotations.Nullable;

/**
 * What a player's own game does with the keys each tick, before the player moves: crawling, sliding, dashing and leaning. It knows nothing of the client, so the self-test
 * moves a player with it on the server.
 */
public final class Motion {
	/**
	 * @param sprintPress the sprint key has just been pressed
	 * @param crawlPress  the crawl key has just been pressed
	 * @param holdToCrawl crawling lasts as long as the key is held
	 * @param dashes      whether a double tap dashes
	 */
	public record Keys(boolean left, boolean right, boolean jump, boolean sneak, boolean sprintPress, boolean crawlPress, boolean crawlHeld, boolean holdToCrawl, boolean aiming, boolean dashes) {
		public static final Keys NONE = new Keys(false, false, false, false, false, false, false, false, false, true);
	}

	/** Two presses of the same key within {@code Tuning.DASH_TAP} ticks, and none of the other between them. */
	public static final class DoubleTap {
		private int last;
		private long at;

		/** @param side -1, 1, or 0 for no press; true if this press is the second */
		public boolean press(int side, long now) {
			if (side == 0) return false;
			boolean second = side == last && now - at <= Tuning.DASH_TAP;
			last = second ? 0 : side;
			at = now;
			return second;
		}

		void forget() { last = 0; }
	}

	/** Which of the movement keys do nothing this tick. */
	public boolean noForward, noSideways, noJump;

	private Keys was = Keys.NONE;
	private final DoubleTap taps = new DoubleTap();
	private long now;
	private boolean jumpSpent;
	/** Ticks of sprinting on the ground; of this slide, and of being in the air in it; of this dash, -1 for none; and till the next may start. */
	private int ran, slid, aloft, dashed = -1, rest;
	private Vec3d way = Vec3d.ZERO, from = Vec3d.ZERO;
	/** How fast this one is, compared with the usual, and how far it should have got since the last tick. */
	private double pace, expected;

	/** Speed after this many ticks of a slide, in blocks a tick. */
	public static double slideSpeed(int tick) { return MathHelper.lerp(tick / (double) (Tuning.SLIDE_TICKS - 1), Tuning.SLIDE_FAST, Tuning.SLIDE_SLOW); }

	/** And of a dash. */
	public static double dashSpeed(int tick) { return MathHelper.lerp(tick / (double) (Tuning.DASH_TICKS - 1), Tuning.DASH_FAST, Tuning.DASH_SLOW); }

	public boolean isDashing() { return dashed >= 0; }

	public void step(PlayerEntity player, Keys keys) {
		now++;
		noForward = noSideways = noJump = false;
		boolean sneak = keys.sneak && !was.sneak, jump = keys.jump && !was.jump;
		int tap = keys.left && !was.left ? -1 : keys.right && !was.right ? 1 : 0;
		was = keys;
		if (!keys.jump) jumpSpent = false;
		if (rest > 0) rest--;
		ran = !player.isSprinting() ? 0 : player.isOnGround() ? ran + 1 : ran;

		Posture posture = Moves.posture(player);
		boolean can = Moves.can(player);
		if (posture != null && !can) posture = stand(player);
		posture = crawl(player, keys, posture, can, jump);
		if (posture == null && dashed < 0 && can && sneak && !keys.jump && ran >= Tuning.SLIDE_RUN_UP && player.isOnGround()) {
			Vec3d v = player.getVelocity().multiply(1, 0, 1);
			way = v.length() > 0.05 ? v.normalize() : Vec3d.fromPolar(0, player.getYaw());
			pace = MathHelper.clamp(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) / 0.13, 0.2, Tuning.SLIDE_MOST);
			slid = aloft = ran = 0;
			Moves.set(player, posture = Posture.SLIDING);
		}
		if (posture == Posture.SLIDING) slide(player, jump);

		int side = Lean.side(player, keys.left, keys.right, keys.aiming);
		Moves.setLean(player, side);
		if (side != 0) noSideways = true;
		if (keys.sneak || Moves.posture(player) != null) taps.forget();
		else if (taps.press(tap, now) && keys.dashes && rest == 0 && dashed < 0 && can && player.isOnGround() && !player.isCrawling() && !player.isTouchingWater()) {
			way = Vec3d.fromPolar(0, player.getYaw() + 90 * tap);
			pace = MathHelper.clamp(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) / (player.isSprinting() ? 0.13 : 0.1), 0.2, 1);
			dashed = 0;
			rest = Tuning.DASH_REST;
		}
		if (dashed >= 0) dash(player, keys, can);
		if (jumpSpent) noJump = true;
	}

	@Nullable private static Posture stand(PlayerEntity player) { Moves.set(player, null); return null; }

	/** The key goes down and up again. A jump or a sprint gets up too, if there is room; then that jump is used up. */
	@Nullable private Posture crawl(PlayerEntity player, Keys keys, @Nullable Posture posture, boolean can, boolean jump) {
		boolean crawling = posture == Posture.CRAWLING;
		if (crawling && (keys.holdToCrawl ? !keys.crawlHeld : keys.crawlPress)) return stand(player);
		if (crawling && (jump || keys.sprintPress) && Moves.fits(player, EntityPose.CROUCHING)) {
			jumpSpent = jump;
			return stand(player);
		}
		if (!crawling && keys.crawlPress && can && player.isOnGround()) {
			Moves.set(player, Posture.CRAWLING);
			dashed = -1;
			return Posture.CRAWLING;
		}
		return posture;
	}

	private void slide(PlayerEntity player, boolean jump) {
		noForward = noSideways = true;
		aloft = player.isOnGround() ? 0 : aloft + 1;
		Vec3d moved = player.getPos().subtract(from).multiply(1, 0, 1), v = player.getVelocity();
		boolean out = jump && player.isOnGround() && Moves.fits(player, EntityPose.STANDING), stopped = slid > 0 && moved.length() < expected * 0.4 || player.hurtTime > 0 && player.hurtTime == player.maxHurtTime;
		if (out || stopped || slid >= Tuning.SLIDE_TICKS || aloft > 4) {
			stand(player);
			// stopped at a ledge: whoever lets go of crouching there must not drift over it. Out with a jump: no faster than a sprint
			double most = stopped ? 0 : Tuning.SPRINT, speed = v.horizontalLength();
			if (speed > most) player.setVelocity(v.multiply(most / speed, 1, most / speed));
			return;
		}
		noJump = true;
		double speed = slideSpeed(slid++) * pace * ((VelocityMultiplierInvoker) player).gunner$velocityMultiplier();
		player.setVelocity(way.x * speed, v.y, way.z * speed);
		from = player.getPos();
		expected = speed;
	}

	/** Sideways only: what the player does forward goes on. */
	private void dash(PlayerEntity player, Keys keys, boolean can) {
		Vec3d v = player.getVelocity();
		boolean stopped = dashed > 0 && player.getPos().subtract(from).dotProduct(way) < expected * 0.4;
		double speed;
		if (!can || stopped || keys.sneak || dashed >= Tuning.DASH_TICKS) {
			dashed = -1;
			speed = Math.min(v.dotProduct(way), stopped || keys.sneak ? 0 : Tuning.DASH_AFTER);
		} else {
			noSideways = true;
			speed = expected = dashSpeed(dashed++) * pace * ((VelocityMultiplierInvoker) player).gunner$velocityMultiplier();
			from = player.getPos();
		}
		player.setVelocity(v.add(way.multiply(speed - v.dotProduct(way))));
	}
}
