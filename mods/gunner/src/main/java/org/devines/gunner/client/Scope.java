package org.devines.gunner.client;

/** Whether your scope is up. By itself, because the mixins ask it even when Gunner is off, and {@link GunControl} would register its keys. */
public final class Scope {
	static boolean up;

	public static boolean isUp() { return up; }

	private Scope() {}
}
