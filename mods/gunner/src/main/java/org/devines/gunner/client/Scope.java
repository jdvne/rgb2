package org.devines.gunner.client;

/** Whether your scope is up, or a gun without one is raised to look along its sights. By itself, because the mixins ask it even when Gunner is off, and {@link GunControl} would register its keys. */
public final class Scope {
	/** Ticks to raise a gun. */
	private static final float RAISING = 3;
	static boolean up, aimed;
	private static float raised, lastRaised;

	public static boolean isUp() { return up; }

	public static boolean isAimed() { return aimed; }

	static void tick() {
		lastRaised = raised;
		raised = Math.clamp(raised + (aimed ? 1 : -1) / RAISING, 0, 1);
	}

	/** How far the gun is raised, 0 to 1. */
	static float raised(float delta) {
		float x = lastRaised + (raised - lastRaised) * delta;
		return x * x * (3 - 2 * x);
	}

	private Scope() {}
}
