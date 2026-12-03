package org.devines.cheloniculture.client;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;

import java.util.Map;
import java.util.WeakHashMap;

/** Eases a mining turtle's drawn yaw toward its heading, so quarter turns sweep instead of snapping. */
public final class SmoothTurn {
	private static final float DEGREES_PER_TICK = 18; // a quarter turn in a quarter of a second

	/** {yaw, time it was last drawn} */
	private static final Map<Entity, float[]> DRAWN = new WeakHashMap<>();

	public static float yaw(Entity entity, float heading, float tickDelta) {
		float now = entity.age + tickDelta;
		float[] d = DRAWN.computeIfAbsent(entity, e -> new float[] {heading, now});
		float most = Math.max(0, now - d[1]) * DEGREES_PER_TICK;
		d[0] += MathHelper.clamp(MathHelper.wrapDegrees(heading - d[0]), -most, most);
		d[1] = now;
		return d[0];
	}

	private SmoothTurn() {}
}
