package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeRegistry;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.mob.Fastfoot;
import org.devines.paratech.mob.FastfootSpawner;
import org.devines.paratech.mob.ModMobs;

import java.util.List;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for the fastfoot: what scares it, how fast it goes, and when it is gone. */
final class FastfootChecks {
	/** One with a given player to fear, in a world that goes on everywhere (or nowhere): the test server's chunks load, but don't run. */
	private static final class Watched extends Fastfoot {
		private final PlayerEntity player;
		private final boolean endless;

		private Watched(Rig r, PlayerEntity player, boolean endless, double f, double right, double up) {
			super(ModMobs.FASTFOOT, r.world);
			this.player = player;
			this.endless = endless;
			setPosition(at(r, f, right, up));
		}

		@Override protected List<? extends PlayerEntity> players() { return List.of(player); }
		@Override protected boolean goesOn(BlockPos pos) { return endless; }
		/** The world would count its age. */
		private Watched ran(int ticks) { for (int i = 0; i < ticks && !isRemoved(); i++) { age++; tick(); } return this; }
	}

	private static Vec3d at(Rig r, double f, double right, double up) {
		return Vec3d.ofBottomCenter(r.origin).add(Vec3d.of(r.forward.getVector()).multiply(f)).add(Vec3d.of(r.right.getVector()).multiply(right)).add(0, up, 0);
	}

	/** The fake player at a spot, looking along the rig or back out of it. */
	private static FakePlayer stand(Rig r, double f, double right, boolean forward) {
		FakePlayer p = FakePlayer.get(r.world);
		Vec3d to = at(r, f, right, 0);
		p.refreshPositionAndAngles(to.x, to.y, to.z, (forward ? r.forward : r.forward.getOpposite()).getPositiveHorizontalDegrees(), 0);
		p.setHeadYaw(p.getYaw());
		return p;
	}

	static void run(Rig land, Rig pool, Rig shore, BiConsumer<Boolean, String> check) {
		ServerWorld world = land.world;
		check.accept(DefaultAttributeRegistry.get(ModMobs.FASTFOOT).getBaseValue(EntityAttributes.MAX_HEALTH) == DefaultAttributeRegistry.get(EntityType.WITHER).getBaseValue(EntityAttributes.MAX_HEALTH), "a fastfoot has the Wither's health");
		check.accept(ModMobs.FASTFOOT.getLootTableKey().isEmpty() && !ModMobs.FASTFOOT.isSaveable(), "it drops nothing, and isn't saved");
		check.accept(SpawnEggItem.forEntity(ModMobs.FASTFOOT) == ModMobs.FASTFOOT_SPAWN_EGG, "its egg is its own");
		check.accept(AnomalyData.of(ModMobs.FASTFOOT.create(world, SpawnReason.COMMAND)) == null, "it holds no data");
		scared(land, check);
		double ran = flight(land, 2, check, "on land"), swam = flight(pool, 6, check, "in water");
		check.accept(ran >= 10 * Tuning.FASTFOOT_SPEED * 0.95 && Math.abs(swam - ran) < 0.5, "it swims as fast as it runs: " + swam + " and " + ran + " blocks in half a second");
		swims(shore, check);
		obstacles(land, check);
		gone(land, check);
		spots(world, check);
		stand(land, 0, 0, true).refreshPositionAndAngles(world.getSpawnPos(), 0, 0);
	}

	private static void scared(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 28, -6, 6, 6);
		check.accept(!new Watched(r, stand(r, 2, 0, false), true, 22, 0, 0).ran(20).isFleeing(), "20 blocks behind someone's back it stays");
		check.accept(new Watched(r, stand(r, 2, 0, true), true, 22, 0, 0).ran(Tuning.FASTFOOT_LOOK_INTERVAL).isFleeing(), "seen, it runs");
		check.accept(!new Watched(r, stand(r, 2, 0, false), true, 18.5, 0, 0).ran(1).isFleeing() && new Watched(r, stand(r, 2, 0, false), true, 16.5, 0, 0).ran(1).isFleeing(), "nobody needs to look within 15 blocks");
		r.fill(12, 12, -6, 6, 0, 5, Blocks.SMOOTH_STONE);
		check.accept(!new Watched(r, stand(r, 2, 0, true), true, 22, 0, 0).ran(Tuning.FASTFOOT_LOOK_INTERVAL * 2).isFleeing(), "a wall hides it");
		r.fill(12, 12, -6, 6, 0, 5, Blocks.AIR);
		Watched hit = new Watched(r, stand(r, 2, 0, false), true, 22, 0, 0);
		hit.damage(r.world, r.world.getDamageSources().playerAttack(FakePlayer.get(r.world)), 1);
		check.accept(hit.isFleeing() && hit.getHealth() == 299, "an arrow in the back does it too");
	}

	/** Blocks covered in ten ticks, once it is under way. */
	private static double flight(Rig r, int from, BiConsumer<Boolean, String> check, String where) {
		Watched f = new Watched(r, stand(r, from - 3, 0, true), true, from, 0, 0).ran(4);
		Vec3d a = f.getPos();
		f.ran(10);
		double far = f.getPos().subtract(a).horizontalLength();
		check.accept(f.isFleeing() && f.distanceTo(FakePlayer.get(r.world)) > 14 && Math.abs(f.getPos().subtract(at(r, from, 0, 0)).dotProduct(Vec3d.of(r.right.getVector()))) < 3, where + " it runs straight away, to " + f.getPos().subtract(at(r, 0, 0, 0)));
		return far;
	}

	/** From the ground into a pool and out on the far side: in the water, flat, never out of breath, and as fast all the way. */
	private static void swims(Rig r, BiConsumer<Boolean, String> check) {
		Watched f = new Watched(r, stand(r, 2, 0, true), true, 5, 0, 0);
		Vec3d ahead = Vec3d.of(r.forward.getVector());
		double surface = r.origin.getY() - 1 + 8 / 9.0, slowest = 9, highest = -9, lowest = 9;
		int wet = 0, flat = 0, air = f.getMaxAir();
		double far = 5;
		for (int i = 0; i < 60 && far < 50; i++) {
			f.ran(1);
			double now = f.getPos().subtract(at(r, 0, 0, 0)).dotProduct(ahead);
			if (i > 1) slowest = Math.min(slowest, now - far);
			far = now;
			air = Math.min(air, f.getAir());
			if (far < 18 || far > 40) continue; // once it is in, and before it climbs out
			wet++;
			if (f.swims() && f.getHeight() == 1) flat++;
			highest = Math.max(highest, f.getY() - surface);
			lowest = Math.min(lowest, f.getY() - surface);
		}
		check.accept(wet > 15 && flat == wet, "in deep water it lies flat to swim, got " + flat + " of " + wet + " ticks");
		check.accept(highest < -0.5 && lowest > -1.2, "it swims in the water, not on it, and doesn't sink: from " + lowest + " to " + highest + " of the surface");
		check.accept(far >= 50 && f.getY() > r.origin.getY() - 0.5 && !f.swims() && f.getHeight() == 2.8f, "it gets out at the shore and runs on, got to " + far + " at height " + (f.getY() - r.origin.getY()));
		check.accept(slowest > 0.9 * Tuning.FASTFOOT_SPEED, "in, across and out it never slows down, got " + slowest + " blocks a tick");
		check.accept(air == f.getMaxAir(), "it breathes as it swims, got " + air);

		// left in the middle of one, it neither sinks nor drowns; and one block of water it wades through on its feet
		Watched idle = new Watched(r, stand(r, 0, 0, false), true, 27, 0, -3).ran(400);
		check.accept(!idle.isFleeing() && idle.getAir() == idle.getMaxAir() && idle.getHealth() == idle.getMaxHealth(), "one that strolled in stays afloat, got " + idle.getAir() + " air");
		r.fill(13, 41, -6, 6, -3, -2, Blocks.SMOOTH_STONE);
		Watched wades = new Watched(r, stand(r, 10, 0, true), true, 15, 0, -1).ran(10);
		check.accept(wades.isFleeing() && !wades.swims() && Math.abs(wades.getY() - (r.origin.getY() - 1)) < 0.05, "it wades where it can stand, got height " + (wades.getY() - r.origin.getY() + 1));
		r.fill(12, 42, -7, 7, -3, -1, Blocks.SMOOTH_STONE);
	}

	private static void obstacles(Rig r, BiConsumer<Boolean, String> check) {
		r.fill(8, 28, -6, 6, 0, 0, Blocks.SMOOTH_STONE); // a step up,
		r.fill(14, 14, -4, 4, 1, 4, Blocks.SMOOTH_STONE); // a wall to go round,
		r.fill(20, 20, -6, 6, 1, 1, Blocks.SMOOTH_STONE); // and a sill across the whole way
		Watched f = new Watched(r, stand(r, 0, 0, true), true, 3, 0, 0).ran(60);
		double far = f.getPos().subtract(at(r, 0, 0, 0)).dotProduct(Vec3d.of(r.forward.getVector()));
		check.accept(far > 21, "it gets up steps, round walls and over sills, got " + far + " blocks");
		r.clear(1, 28, -6, 6, 6);
	}

	private static void gone(Rig r, BiConsumer<Boolean, String> check) {
		Watched edge = new Watched(r, stand(r, 0, 0, true), false, 5, 0, 0).ran(2);
		check.accept(edge.isRemoved(), "at the edge of the running world it is gone");
		FakePlayer p = stand(r, 0, 0, false);
		Watched near = new Watched(r, p, true, Tuning.FASTFOOT_GONE - 2, 0, 0), far = new Watched(r, p, true, Tuning.FASTFOOT_GONE + 2, 0, 0);
		near.checkDespawn();
		far.checkDespawn();
		check.accept(!near.isRemoved() && far.isRemoved(), "it is gone " + Tuning.FASTFOOT_GONE + " blocks away, whether it ran or was left");

		// the real thing, beside chunks that aren't loaded: it runs at them, and they stay unloaded
		ServerWorld world = r.world;
		ChunkPos out = new ChunkPos(r.origin.add(0, 0, 4_000));
		Fastfoot wild = new Fastfoot(ModMobs.FASTFOOT, world) { @Override protected List<? extends PlayerEntity> players() { return List.of(p); } };
		BlockPos start = r.at(10, 0, 0);
		wild.setPosition(start.toBottomCenterPos());
		p.refreshPositionAndAngles(start.add(-4, 0, 0), 0, 0);
		int before = world.getChunkManager().getLoadedChunkCount();
		for (int i = 0; i < 400 && !wild.isRemoved(); i++) { wild.age++; wild.tick(); }
		check.accept(wild.isRemoved() && world.getChunkManager().getLoadedChunkCount() <= before && !world.isChunkLoaded(out.x, out.z), "fleeing loads no chunks");
	}

	/** Where wild ones turn up: on top of the ground, dry, and at the right distance. */
	static void spots(ServerWorld world, BiConsumer<Boolean, String> check) {
		BlockPos around = world.getSpawnPos().withY(0);
		int found = 0;
		for (int i = 0; i < 40; i++) {
			BlockPos at = FastfootSpawner.spot(world, around, world.random, p -> world.getChunk(p) != null);
			if (at == null) continue;
			found++;
			double far = Math.sqrt(at.withY(0).getSquaredDistance(around));
			check.accept(at.getY() == world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) && world.getFluidState(at.down()).isEmpty() && far > Tuning.FASTFOOT_SPAWN_MIN - 2 && far < Tuning.FASTFOOT_SPAWN_MAX + 2, "a wild fastfoot stands on the surface, got " + at);
		}
		check.accept(found > 0, "there is somewhere for a wild fastfoot");
		check.accept(FastfootSpawner.spot(world, around.add(100_000, 0, 0), world.random, world::shouldTickEntity) == null, "and none where the world isn't running");
	}

	private FastfootChecks() {}
}
