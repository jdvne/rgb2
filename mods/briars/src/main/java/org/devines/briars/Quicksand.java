package org.devines.briars;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Flutterer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.FlyingEntity;
import net.minecraft.entity.passive.GolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.devines.briars.mixin.LivingEntityAccessor;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * What quicksand does. You sink slowly: slower if you keep still, much faster if you sprint or jump with nothing to
 * hold. The way out is to wade to the edge and hold jump against it, or a friend with a fishing rod. Once your eyes are
 * under, your air goes, then your health.
 *
 * <p>Movement runs only on the side that moves the entity (a player's own client, the server for mobs), like the rest of
 * vanilla's movement. The server must not slow a player as well: it would then disagree with the moves the client sends.
 */
public final class Quicksand {
	public static boolean is(BlockState state) { return state.isOf(ModBlocks.QUICKSAND); }

	/** Called for each quicksand block an entity touches, each tick, so everything here can safely happen more than once. */
	public static void hold(BlockState state, World world, BlockPos pos, Entity entity) {
		if (entity instanceof ProjectileEntity || entity.hasVehicle() || entity.hasNoGravity() || entity.isSpectator()) return;
		if (entity instanceof Flutterer || entity instanceof FlyingEntity) return;
		if (entity instanceof PlayerEntity player && player.getAbilities().flying) return;
		entity.onLanding();
		// things that aren't alive move on both sides (the client predicts them), except a boat somebody else is steering
		boolean moves = entity.isLocalPlayerOrLogicalSideForUpdatingMovement() || world.isClient && !(entity instanceof LivingEntity);
		if (!moves) {
			// the server's copy of a player isn't slowed, but mustn't build up falling speed either
			Vec3d v = entity.getVelocity();
			if (v.y < -0.1) entity.setVelocity(v.x, -0.1, v.z);
			return;
		}
		entity.slowMovement(state, slowing(entity));
		if (!(entity instanceof LivingEntity living)) return; // sinks by its own gravity, slowed
		double rise = rise(living);
		Vec3d v = living.getVelocity();
		living.setVelocity(v.x, rise / Thorns.QUICKSAND_SLOW_Y, v.z);
		if (living.age % 14 == 0 && pos.equals(living.getBlockPos()) && rise != -Thorns.QUICKSAND_SINK * Thorns.QUICKSAND_STILL)
			living.playSound(rise > 0 ? SoundEvents.BLOCK_MUD_STEP : SoundEvents.BLOCK_MUD_FALL, 0.6f, rise > 0 ? 0.9f : 0.6f);
	}

	/** What an entity's speed is multiplied by in quicksand. Feet on the bottom push five times harder, so that is slowed more. */
	private static Vec3d slowing(Entity entity) {
		double xz = entity instanceof LivingEntity ? entity.isOnGround() ? Thorns.QUICKSAND_WADE / 5 : Thorns.QUICKSAND_WADE : Thorns.QUICKSAND_THING_SLOW;
		return new Vec3d(xz, Thorns.QUICKSAND_SLOW_Y, xz);
	}

	/** How far it moves up (or, below 0, sinks) this tick. */
	private static double rise(LivingEntity entity) {
		boolean player = entity instanceof PlayerEntity, jumping = ((LivingEntityAccessor) entity).briars$isJumping();
		// hauling yourself up the edge; mobs do it whenever they push against one
		if (entity.horizontalCollision && (jumping || !player)) return Thorns.QUICKSAND_CLIMB;
		if (!player) return -Thorns.QUICKSAND_SINK;
		if (jumping || entity.isSprinting()) return -Thorns.QUICKSAND_SINK * Thorns.QUICKSAND_STRUGGLE;
		boolean still = entity.forwardSpeed == 0 && entity.sidewaysSpeed == 0;
		return -Thorns.QUICKSAND_SINK * (still ? Thorns.QUICKSAND_STILL : 1);
	}

	/** Reeling in a fishing rod hauls whatever it hooked up and toward the angler, a bit per catch. */
	public static void haul(Entity entity, Entity angler) {
		if (!is(entity.getBlockStateAtPos())) return;
		if (entity instanceof LivingEntity && !entity.isLocalPlayerOrLogicalSideForUpdatingMovement()) return;
		Vec3d to = angler.getPos().subtract(entity.getPos()).multiply(1, 0, 1);
		if (to.lengthSquared() > Thorns.QUICKSAND_HAUL * Thorns.QUICKSAND_HAUL) to = to.normalize().multiply(Thorns.QUICKSAND_HAUL);
		Vec3d slow = slowing(entity);
		entity.setVelocity(to.x / slow.x, Thorns.QUICKSAND_HAUL_UP / slow.y, to.z / slow.z);
	}

	public static boolean overHead(LivingEntity entity) {
		return is(entity.getWorld().getBlockState(BlockPos.ofFloored(entity.getX(), entity.getEyeY(), entity.getZ())));
	}

	/** Whether quicksand takes this entity's breath: not the undead or what lives in water, golems or creative players. */
	public static boolean smothers(LivingEntity entity) {
		return entity.isAlive() && overHead(entity) && !entity.getType().isIn(EntityTypeTags.CAN_BREATHE_UNDER_WATER) && !(entity instanceof GolemEntity)
			&& !entity.isSpectator() && !(entity instanceof PlayerEntity p && p.getAbilities().invulnerable);
	}

	/** Each tick, on the server, for every living thing: uses up air under quicksand, then hurts. */
	public static void breathe(ServerWorld world, LivingEntity entity) {
		if (!smothers(entity) || !world.getGameRules().getBoolean(Briars.QUICKSAND)) return;
		int air = entity.getAir();
		if (air > 0) {
			entity.setAir(Math.max(0, air - Thorns.QUICKSAND_AIR));
		} else if (air > -20) {
			entity.setAir(air - 1);
		} else {
			entity.setAir(0);
			entity.damage(world, world.getDamageSources().create(Briars.QUICKSAND_DAMAGE), Thorns.QUICKSAND_DAMAGE);
		}
	}

	// ---- pools: for the self test and /briars find quicksand ----
	/** The whole pool that {@code from} is part of (at most a few hundred blocks). */
	public static Set<BlockPos> pool(BlockView world, BlockPos from) {
		Set<BlockPos> pool = new HashSet<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>();
		next.add(from.toImmutable());
		while (!next.isEmpty() && pool.size() < 600) {
			BlockPos p = next.poll();
			if (!is(world.getBlockState(p)) || !pool.add(p)) continue;
			for (Direction d : Direction.values()) next.add(p.offset(d));
		}
		return pool;
	}

	/** How many of the pool's sides and bottoms aren't against something solid (0: sealed). */
	public static int leaks(BlockView world, Set<BlockPos> pool) {
		int n = 0;
		for (BlockPos p : pool) for (Direction d : Direction.values()) {
			if (d != Direction.UP && !pool.contains(p.offset(d)) && !world.getBlockState(p.offset(d)).isOpaqueFullCube()) n++;
		}
		return n;
	}

	private Quicksand() {}
}
