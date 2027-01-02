package org.devines.gunner.shoot;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gun;
import org.devines.gunner.Tuning;
import org.devines.gunner.move.Lean;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where the living were in the last few ticks. A player sees others a little in the past (the game glides them from one position to the next, and the
 * network takes its time), so a shot is tested against where its target was then, not where it is now. Kept only while a player in that world holds a gun.
 */
public final class Rewind {
	private static final int KEPT = Tuning.REWIND_MOST + 1;
	/** Further than this in those ticks is a teleport. */
	private static final double TELEPORT = 10;

	private static final class Track {
		final Vec3d[] at = new Vec3d[KEPT], lean = new Vec3d[KEPT];
		long last;
	}

	private static final Map<Entity, Track> TRACKS = new WeakHashMap<>();

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			if (world.getPlayers().stream().noneMatch(p -> Gun.of(p.getMainHandStack()) != null)) return;
			for (Entity e : world.iterateEntities()) if (e instanceof LivingEntity) note(e, world.getTime());
		});
	}

	/** Notes where an entity is at this time. */
	static void note(Entity e, long time) {
		Track t = TRACKS.computeIfAbsent(e, x -> new Track());
		if (t.last != time - 1) java.util.Arrays.fill(t.at, null); // what it holds is older than it says
		t.at[(int) (time % KEPT)] = e.getPos();
		t.lean[(int) (time % KEPT)] = Lean.offset(e);
		t.last = time;
	}

	/** How many ticks ago this shooter sees the world. Mobs see it as it is. */
	static int of(LivingEntity shooter) {
		if (!(shooter instanceof ServerPlayerEntity player)) return 0;
		return MathHelper.clamp(Tuning.REWIND + Math.round(player.networkHandler.getLatency() / 50f), 0, Tuning.REWIND_MOST);
	}

	/** From where an entity is now to where it was, {@code ticks} before its last noted position; zero if that isn't known. */
	static Vec3d back(ServerWorld world, Entity e, int ticks) {
		Track t = TRACKS.get(e);
		if (ticks <= 0 || t == null || world.getTime() - t.last > 1) return Vec3d.ZERO;
		Vec3d then = t.at[(int) Math.floorMod(t.last - ticks, (long) KEPT)];
		if (then == null) return Vec3d.ZERO;
		Vec3d way = then.subtract(e.getPos());
		return way.lengthSquared() > TELEPORT * TELEPORT ? Vec3d.ZERO : way;
	}

	/** How far out it leaned then, or leans now if that isn't known. */
	static Vec3d lean(ServerWorld world, Entity e, int ticks) {
		Track t = TRACKS.get(e);
		int i = t == null ? 0 : (int) Math.floorMod(t.last - ticks, (long) KEPT);
		return ticks <= 0 || t == null || world.getTime() - t.last > 1 || t.at[i] == null ? Lean.offset(e) : t.lean[i];
	}

	private Rewind() {}
}
