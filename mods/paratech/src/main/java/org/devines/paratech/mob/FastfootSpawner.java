package org.devines.paratech.mob;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.devines.paratech.Tuning;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;

/** Puts a fastfoot on the surface near a player, very rarely. Its own spawner, since vanilla's weights can't make anything this rare. */
public final class FastfootSpawner {
	private static final int TRIES = 12;

	static void register() {
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			if (world.getRegistryKey() != World.OVERWORLD || world.getTime() % Tuning.FASTFOOT_INTERVAL != 0 || !world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) return;
			for (ServerPlayerEntity player : world.getPlayers()) if (!player.isSpectator() && world.random.nextFloat() < Tuning.FASTFOOT_CHANCE && nearest(world, player.getBlockPos()) == null) spawn(world, player.getBlockPos());
		});
	}

	/** The nearest one alive. */
	@Nullable
	public static Fastfoot nearest(ServerWorld world, BlockPos to) {
		Fastfoot best = null;
		for (Fastfoot f : world.getEntitiesByType(ModMobs.FASTFOOT, f -> true)) if (best == null || f.squaredDistanceTo(to.toCenterPos()) < best.squaredDistanceTo(to.toCenterPos())) best = f;
		return best;
	}

	/** One somewhere around, out of sight; null if no spot does. */
	@Nullable
	public static Fastfoot spawn(ServerWorld world, BlockPos around) {
		for (int i = 0; i < TRIES; i++) {
			BlockPos at = spot(world, around, world.random, world::shouldTickEntity);
			if (at == null) continue;
			Fastfoot f = ModMobs.FASTFOOT.create(world, SpawnReason.NATURAL);
			if (f == null) return null;
			f.refreshPositionAndAngles(at, world.random.nextFloat() * 360, 0);
			if (f.isSeen() || !world.isSpaceEmpty(f)) continue;
			world.spawnEntity(f);
			return f;
		}
		return null;
	}

	/** Dry, solid ground under the open sky (or leaves), in a chunk that {@code runs}, or null. Loads nothing. */
	@Nullable
	public static BlockPos spot(ServerWorld world, BlockPos around, Random random, Predicate<BlockPos> runs) {
		double angle = random.nextDouble() * 2 * Math.PI, away = Tuning.FASTFOOT_SPAWN_MIN + random.nextDouble() * (Tuning.FASTFOOT_SPAWN_MAX - Tuning.FASTFOOT_SPAWN_MIN);
		BlockPos column = around.add((int) (Math.cos(angle) * away), 0, (int) (Math.sin(angle) * away));
		if (!runs.test(column)) return null;
		BlockPos at = world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, column), ground = at.down();
		return world.getFluidState(ground).isEmpty() && world.getFluidState(at).isEmpty() && world.getBlockState(ground).isSideSolidFullSquare(world, ground, Direction.UP) ? at : null;
	}

	private FastfootSpawner() {}
}
