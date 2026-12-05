package org.devines.cheloniculture.client;

import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.ModAttachments;

import java.util.Map;
import java.util.WeakHashMap;

/** The storage turtle's chest lid swinging open while someone has it open, at the vanilla chest's pace. */
public final class StorageLid {
	private static final class Lid { float prev, now; int age = Integer.MIN_VALUE; }

	private static final Map<TurtleEntity, Lid> LIDS = new WeakHashMap<>();

	/** 0 = shut, 1 = wide open, eased like a vanilla chest. */
	public static float progress(TurtleEntity t, float tickDelta) {
		Lid lid = LIDS.computeIfAbsent(t, k -> new Lid());
		if (lid.age != t.age) {
			boolean open = Boolean.TRUE.equals(t.getAttached(ModAttachments.STORAGE_OPEN));
			lid.prev = lid.now;
			lid.now = Math.max(0f, Math.min(1f, lid.now + (open ? 0.1f : -0.1f)));
			lid.age = t.age;
		}
		float g = 1f - (lid.prev + (lid.now - lid.prev) * tickDelta);
		return 1f - g * g * g;
	}

	private StorageLid() {}
}
