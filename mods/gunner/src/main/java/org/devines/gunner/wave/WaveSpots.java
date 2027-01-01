package org.devines.gunner.wave;

import net.minecraft.block.BlockState;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.block.Block;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.RaycastContext;
import org.devines.gunner.Gunner;
import org.devines.gunner.Tuning;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.ModMobs;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a wave comes from: natural ground at a distance, all in one place, in loaded land only. In the open that is the top of the ground. Deep under it, a dark
 * cave, sooner one with a way to the player; no light and a floor of natural rock are how a cave is told from a room somebody built.
 */
public final class WaveSpots {
	public static final TagKey<Block> GROUND = TagKey.of(RegistryKeys.BLOCK, Gunner.id("wave_ground"));
	/** Deeper than this under the ground round about is underground. */
	private static final int DEEP = 8;
	private static final int TRIES = 240, PATHS = 8;

	/** @param angle which way, in radians; only if nothing is there do they come from elsewhere. Empty if there is nowhere. */
	public static List<BlockPos> find(ServerWorld world, PlayerEntity player, double angle, int count) {
		BlockPos lead = underground(world, player) ? cave(world, player, angle) : null;
		if (lead == null) lead = open(world, player, angle);
		return lead == null ? List.of() : round(world, player, lead, count);
	}

	public static boolean underground(ServerWorld world, PlayerEntity player) {
		if (world.isSkyVisible(player.getBlockPos().up())) return false;
		List<Integer> tops = new ArrayList<>();
		for (int[] o : new int[][]{{0, 0}, {10, 0}, {-10, 0}, {0, 10}, {0, -10}}) {
			BlockPos p = player.getBlockPos().add(o[0], 0, o[1]);
			if (!loaded(world, p)) continue;
			tops.add(world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()));
		}
		tops.sort(null);
		return !tops.isEmpty() && tops.get(tops.size() / 2) - player.getBlockY() > DEEP;
	}

	@Nullable private static BlockPos open(ServerWorld world, PlayerEntity player, double angle) {
		Random random = world.getRandom();
		for (int i = 0; i < TRIES; i++) {
			BlockPos p = toward(player, angle, i, random, Tuning.WAVE_NEAR, Tuning.WAVE_FAR);
			if (!loaded(world, p)) continue;
			p = p.withY(world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()));
			if (Math.abs(p.getY() - player.getBlockY()) < 48 && fits(world, p) && hidden(world, player, p, Tuning.WAVE_NEAR)) return p;
		}
		return null;
	}

	@Nullable private static BlockPos cave(ServerWorld world, PlayerEntity player, double angle) {
		Random random = world.getRandom();
		BlockPos any = null;
		int paths = 0;
		for (int i = 0; i < TRIES && paths < PATHS; i++) {
			BlockPos column = toward(player, angle, i, random, Tuning.WAVE_CAVE_NEAR, Tuning.WAVE_CAVE_FAR);
			if (!loaded(world, column)) continue;
			BlockPos spot = null;
			for (int up = 0; up <= 2 * Tuning.WAVE_CAVE_HEIGHT && spot == null; up++) {
				BlockPos p = column.up(up % 2 == 0 ? up / 2 : -(up + 1) / 2);
				if (isCave(world, p) && hidden(world, player, p, Tuning.WAVE_CAVE_NEAR)) spot = p;
			}
			if (spot == null) continue;
			paths++;
			if (reaches(world, spot, player)) return spot;
			if (any == null) any = spot;
		}
		return any;
	}

	/** At first within an eighth of a turn of where they are heard, then all round. */
	private static BlockPos toward(PlayerEntity player, double angle, int attempt, Random random, int near, int far) {
		double wide = attempt < TRIES / 2 ? Math.PI / 4 : Math.TAU, a = angle + (random.nextDouble() - 0.5) * wide, d = near + random.nextDouble() * (far - near);
		return BlockPos.ofFloored(player.getX() + Math.cos(a) * d, player.getY(), player.getZ() + Math.sin(a) * d);
	}

	private static boolean loaded(ServerWorld world, BlockPos p) { return world.isChunkLoaded(p.getX() >> 4, p.getZ() >> 4); }

	/** Natural ground with room over it for a Doglin to stand. */
	public static boolean fits(ServerWorld world, BlockPos p) {
		BlockState ground = world.getBlockState(p.down());
		return ground.isIn(GROUND) && ground.isSideSolidFullSquare(world, p.down(), Direction.UP) && free(world, p) && free(world, p.up());
	}

	private static boolean free(ServerWorld world, BlockPos p) {
		BlockState s = world.getBlockState(p);
		return s.getCollisionShape(world, p).isEmpty() && s.getFluidState().isEmpty();
	}

	static boolean isCave(ServerWorld world, BlockPos p) { return fits(world, p) && world.getLightLevel(LightType.BLOCK, p) == 0 && world.getLightLevel(LightType.SKY, p) == 0; }

	/** To everyone in the world, the player it is for among them: nobody is nearer than {@code near}, nor sees it from nearer than {@link Tuning#WAVE_UNSEEN}. */
	private static boolean hidden(ServerWorld world, PlayerEntity whose, BlockPos p, int near) {
		Vec3d head = Vec3d.ofBottomCenter(p).add(0, 1.7, 0);
		List<PlayerEntity> all = new ArrayList<>(world.getPlayers());
		if (!all.contains(whose)) all.add(whose);
		for (PlayerEntity player : all) {
			double d = player.getPos().distanceTo(Vec3d.ofBottomCenter(p));
			if (d < near) return false;
			if (d < Tuning.WAVE_UNSEEN && world.raycast(new RaycastContext(player.getEyePos(), head, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, player)).getType() == HitResult.Type.MISS) return false;
		}
		return true;
	}

	private static boolean reaches(ServerWorld world, BlockPos from, PlayerEntity player) {
		Doglin scout = ModMobs.DOGLIN.create(world, SpawnReason.EVENT);
		scout.hunt(player.getUuid(), 0);
		scout.refreshPositionAndAngles(from, 0, 0);
		scout.setOnGround(true);
		Path path = scout.getNavigation().findPathTo(player.getBlockPos(), 2);
		return path != null && path.reachesTarget();
	}

	/** The leader's spot, and others close by; where there is no room, some share one. */
	private static List<BlockPos> round(ServerWorld world, PlayerEntity player, BlockPos lead, int count) {
		Random random = world.getRandom();
		List<BlockPos> out = new ArrayList<>(List.of(lead));
		boolean dark = isCave(world, lead);
		for (int i = 0; out.size() < count; i++) {
			BlockPos p = i < 20 * count ? lead.add(random.nextBetween(-4, 4), random.nextBetween(-2, 2), random.nextBetween(-4, 4)) : out.get(random.nextInt(out.size()));
			if (i < 20 * count && (out.contains(p) || !loaded(world, p) || !(dark ? isCave(world, p) : fits(world, p)) || !hidden(world, player, p, Tuning.WAVE_CAVE_NEAR))) continue;
			out.add(p);
		}
		return out;
	}

	private WaveSpots() {}
}
