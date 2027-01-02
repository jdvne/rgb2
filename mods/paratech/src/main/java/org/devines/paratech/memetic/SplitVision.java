package org.devines.paratech.memetic;

import org.jetbrains.annotations.Nullable;

import java.util.SplittableRandom;

/**
 * The geometry of the Split Vision cognitohazard, without anything of the client, so that the self test can check it. The world is drawn
 * once, with a flat projection wide enough for both eyes, and the shader {@code post/split_vision} then fills each half of the screen with
 * what the eye on that side sees: an ordinary flat picture, but turned outward. {@link View#source} is the same mapping as the shader's: change both.
 *
 * <p>Angles are in radians unless they say otherwise. An eye's yaw is outward, so to the left for the left one. Points on the screen go from
 * -1 to 1, left to right and bottom to top. Lengths such as {@code wide} are tangents: how far to the side something is, one block ahead.
 */
public final class SplitVision {
	/** Ticks for the eyes to turn apart, or together again. */
	public static final int EASE = 20;
	/** Half of what an eye sees from side to side, on a screen of 16:9: 35 degrees each way. A broader screen shows less above and below instead, and on a narrow one {@link #RISE} is the limit. */
	static final double REACH = 0.7;
	/** The most of what it sees up or down: 40 degrees. */
	static final double RISE = 0.85;
	/** How far across its half of the screen, from the middle out, an eye at rest sees what is straight ahead. */
	static final double AHEAD = 0.035;
	/** How far the lazy eye strays, in degrees: towards the nose, away from it, and up or down. */
	public static final double STRAY_IN = 8, STRAY_OUT = 1, STRAY_UP = 3;
	/** Seconds: in each stretch of this length it strays once at most. Then, to get there and to get back, each; and at most to start and to stay. */
	static final double STRETCH = 16, DRIFT = 3.5, START = 4, STAY = 4;
	/** How often it does, but for the first stretch, when it always does. */
	static final double OFTEN = 0.75;
	/** Zoomed in or aiming, you look with one eye: at this share of your usual field of view they are fully together, and at this one fully apart. A drawn bow (0.85) and water (0.86) leave them apart, a raised gun (0.75) and a spyglass don't. */
	static final double ONE_EYE = 0.75, TWO_EYES = 0.84;

	/** Where an eye has turned. */
	public record Eye(double yaw, double pitch) {}

	/**
	 * One frame of it.
	 * @param inner what an eye sees at the middle of the screen, sideways from where it looks
	 * @param outer and at the screen's edge
	 * @param rise  and at the top
	 * @param wide  how far the picture the world is drawn in has to reach to either side
	 * @param high  and up and down
	 * @param split 0 for an ordinary view, 1 for the eyes fully apart
	 */
	public record View(double inner, double outer, double rise, Eye left, Eye right, double wide, double high, double split) {
		private Eye eye(boolean onRight) { return onRight ? right : left; }

		/** Where in the picture that is drawn this point of the screen comes from, both -1 to 1. */
		public double[] source(boolean onRight, double x, double y) {
			double[] to = ahead(eye(onRight), inner + (outer - inner) * Math.abs(x), rise * y);
			return new double[]{(onRight ? to[0] : -to[0]) / wide, to[1] / high};
		}

		/** Where on the screen an eye sees what the player truly looks at; null if it doesn't. */
		@Nullable
		public double[] aim(boolean onRight) {
			Eye eye = eye(onRight);
			double across = (-Math.tan(eye.yaw) / Math.cos(eye.pitch) - inner) / (outer - inner), up = -Math.tan(eye.pitch) / rise;
			return across < 0 || across > 1 || Math.abs(up) > 1 ? null : new double[]{onRight ? across : -across, up};
		}
	}

	/** What an eye sees so far outward and up from its own middle, as the player's head has it: how far outward and up, one block ahead. */
	private static double[] ahead(Eye eye, double out, double up) {
		double y = up * Math.cos(eye.pitch) + Math.sin(eye.pitch), z = Math.cos(eye.pitch) - up * Math.sin(eye.pitch);
		double x = out * Math.cos(eye.yaw) + z * Math.sin(eye.yaw), deep = z * Math.cos(eye.yaw) - out * Math.sin(eye.yaw);
		return new double[]{x / deep, y / deep};
	}

	/**
	 * @param wide    the ordinary view, from its middle to the side, and {@code high} to the top
	 * @param split   how far apart the eyes are, 0 to 1; at 0 it is the ordinary view exactly
	 * @param motion  vanilla's Distortion Effects option: at 0 the lazy eye keeps still
	 * @param seconds since they got it
	 */
	public static View view(double wide, double high, double split, double motion, double seconds, long seed) {
		double half = wide / high / 2, rise = Math.min(REACH / half, RISE), reach = rise * half;
		double inner = -reach * split, outer = wide + (reach - wide) * split, up = high + (rise - high) * split;
		double apart = Math.atan(reach * (1 - 2 * AHEAD)) * split, much = split * motion;
		Eye rest = new Eye(apart, 0), stray = stray(seconds, seed), lazy = new Eye(apart + stray.yaw * much, stray.pitch * much);
		double reachX = 0, reachY = 0;
		// wide enough for wherever the lazy eye may turn, so that the picture doesn't get finer and coarser as it does
		for (double yaw : new double[]{-STRAY_IN, STRAY_OUT}) for (double pitch : new double[]{-STRAY_UP, STRAY_UP}) for (double out : new double[]{inner, outer}) for (double y : new double[]{-up, up}) {
			for (Eye eye : new Eye[]{rest, new Eye(apart + Math.toRadians(yaw) * much, Math.toRadians(pitch) * much)}) {
				double[] to = ahead(eye, out, y);
				reachX = Math.max(reachX, Math.abs(to[0]));
				reachY = Math.max(reachY, Math.abs(to[1]));
			}
		}
		boolean left = leftIsLazy(seed);
		return new View(inner, outer, up, left ? lazy : rest, left ? rest : lazy, reachX, reachY, split);
	}

	/** Everybody has their own lazy eye. */
	public static boolean leftIsLazy(long seed) { return new SplittableRandom(seed).nextBoolean(); }

	/** Where the lazy eye has turned from its place: now and then it drifts off, stays a while, and drifts back. The same for the same time and seed. */
	public static Eye stray(double seconds, long seed) {
		if (seconds <= 0) return new Eye(0, 0);
		long stretch = (long) (seconds / STRETCH);
		SplittableRandom dice = new SplittableRandom(seed * 31 + stretch);
		boolean strays = dice.nextDouble() < OFTEN || stretch == 0;
		double since = seconds - stretch * STRETCH - dice.nextDouble() * START, stay = dice.nextDouble() * STAY;
		double yaw = -STRAY_IN + dice.nextDouble() * (STRAY_IN + STRAY_OUT), pitch = STRAY_UP * (0.5 + dice.nextDouble() / 2) * (dice.nextBoolean() ? 1 : -1);
		double far = strays ? smooth(since / DRIFT) * smooth((2 * DRIFT + stay - since) / DRIFT) : 0;
		return new Eye(Math.toRadians(yaw) * far, Math.toRadians(pitch) * far);
	}

	/** How much of the split is left at this field of view, as a share of the usual one. */
	public static double twoEyes(double fov) { return smooth((fov - ONE_EYE) / (TWO_EYES - ONE_EYE)); }

	/** From 0 to 1, slow at both ends. */
	public static double smooth(double x) {
		double in = Math.clamp(x, 0, 1);
		return in * in * (3 - 2 * in);
	}

	private SplitVision() {}
}
