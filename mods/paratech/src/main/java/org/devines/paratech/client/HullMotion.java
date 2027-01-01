package org.devines.paratech.client;

/** How fast the gears of a finished Processing Experiment 2 turn. The speed comes from what the server says; the angle is added up here, so a new speed never makes them jump. */
final class HullMotion {
	/** Degrees a tick with all the power, and while it works. */
	static final float CHARGED = 4, WORKING = 15;
	/** Ticks that aren't worth catching up on, after which it starts over. */
	private static final int TOO_LONG = 200;

	private boolean started;
	private long tick;
	private float angle, before, speed;

	/** In degrees, at this moment. {@code fill}: 0 to 1. {@code stuck}: what it made has jammed it. */
	float angle(long time, float delta, float fill, boolean working, boolean stuck) {
		float want = stuck ? 0 : working ? WORKING : CHARGED * fill;
		if (!started || time < tick || time - tick > TOO_LONG) {
			started = true;
			tick = time;
			speed = want;
			before = angle = steady(time, want);
		}
		for (; tick < time; tick++) {
			speed += Math.clamp(want - speed, stuck ? -4 : -0.25f, 0.45f);
			before = angle;
			// Everyone ends up with the same angle: a little faster or slower until it is the one that the time gives.
			float off = speed == want ? wrap(steady(tick + 1, want) - angle - speed) : 0;
			angle = wrap(angle + speed + Math.clamp(off * 0.05f, -0.15f * speed, 0.15f * speed));
		}
		return before + wrap(angle - before) * delta;
	}

	private static float steady(long time, float speed) { return wrap((float) (time % 360_000 * (double) speed % 360)); }
	private static float wrap(float degrees) { float r = degrees % 360; return r > 180 ? r - 360 : r <= -180 ? r + 360 : r; }
}
