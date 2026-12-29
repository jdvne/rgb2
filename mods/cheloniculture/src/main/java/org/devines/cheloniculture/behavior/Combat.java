package org.devines.cheloniculture.behavior;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.OcelotEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Who hit whom, for the target rules in {@link TurtleBrain}: what each player last struck (melee, arrows, tridents, any
 * damage they are credited with, and the ender dragon through its body parts), and the grudges of Neutral turtles and of
 * the ones that attack on sight ({@link TurtleBrain#attacksOnSight}).
 * Kept in memory only: a restart forgets both, like vanilla anger.
 */
public final class Combat {
	/** How long a player's strike stays an order for their turtles (ticks). */
	public static final int ORDER_TICKS = 200;
	/** How long a turtle holds a grudge (ticks), like a bee or a wolf. */
	public static final int ANGER_TICKS = 600;
	/** Neutral turtles this close to one that was hit join in. */
	public static final double ANGER_RADIUS = 10;

	private record Strike(LivingEntity target, long time) {}

	private record Grudge(UUID target, long until) {}

	private static final Map<UUID, Strike> STRIKES = new HashMap<>();
	private static final Map<TurtleEntity, Grudge> GRUDGES = new WeakHashMap<>();

	/**
	 * An undead turtle that kills a villager turns it into a zombie villager, as a zombie does: always on Hard, half the time
	 * on Normal, never on Easy. Returns true if it converted (so there is no death to count).
	 */
	public static boolean infect(ServerWorld world, TurtleEntity t, LivingEntity victim) {
		if (Roles.of(t) != org.devines.cheloniculture.genetics.TurtleTypes.UNDEAD || !(victim instanceof net.minecraft.entity.passive.VillagerEntity villager)) return false;
		var difficulty = world.getDifficulty();
		if (difficulty != net.minecraft.world.Difficulty.HARD && (difficulty != net.minecraft.world.Difficulty.NORMAL || t.getRandom().nextBoolean())) return false;
		var zombie = villager.convertTo(net.minecraft.entity.EntityType.ZOMBIE_VILLAGER, net.minecraft.entity.conversion.EntityConversionContext.create(villager, true, true), z -> {
			z.initialize(world, world.getLocalDifficulty(z.getBlockPos()), net.minecraft.entity.SpawnReason.CONVERSION, new net.minecraft.entity.mob.ZombieEntity.ZombieData(false, true));
			z.setVillagerData(villager.getVillagerData());
			z.setGossipData(villager.getGossip().serialize(net.minecraft.nbt.NbtOps.INSTANCE));
			z.setOfferData(villager.getOffers().copy());
			z.setExperience(villager.getExperience());
			if (!t.isSilent()) world.syncWorldEvent(null, net.minecraft.world.WorldEvents.ZOMBIE_INFECTS_VILLAGER, t.getBlockPos(), 0);
		});
		return zombie != null;
	}

	public static void register() {
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> onDamaged(entity, source));
	}

	static void onDamaged(LivingEntity hurt, DamageSource source) {
		if (!(hurt.getWorld() instanceof ServerWorld world)) return;
		Entity by = source.getAttacker();
		// the dragon's parts pass their damage on to the dragon itself, so this sees the dragon
		if (by instanceof PlayerEntity p && hurt != p) STRIKES.put(p.getUuid(), new Strike(hurt, world.getTime()));
		if (!(hurt instanceof TurtleEntity t) || !(by instanceof LivingEntity attacker) || attacker == t || !t.isAlive()) return;
		if (attacker instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) return;
		// a type that hunts some things fights back against all the rest (issue #20), on its own. A duel is no grudge: it ends when told to
		if (TurtleBrain.attacksOnSight(t) && Duel.opponent(t) != attacker) anger(t, attacker, world);
		else if (Roles.of(t) == TurtleTypes.NEUTRAL) {
			anger(t, attacker, world);
			// like bees from one hive: the others nearby take it up too
			for (TurtleEntity other : world.getEntitiesByClass(TurtleEntity.class, t.getBoundingBox().expand(ANGER_RADIUS),
					o -> o != t && o != attacker && Roles.of(o) == TurtleTypes.NEUTRAL && !o.isBaby() && Loyalty.owner(o) == null)) {
				anger(other, attacker, world);
			}
		}
	}

	private static void anger(TurtleEntity t, LivingEntity at, ServerWorld world) {
		GRUDGES.put(t, new Grudge(at.getUuid(), world.getTime() + ANGER_TICKS));
	}

	/** What this player told their turtles to go for, by hitting it in the last {@link #ORDER_TICKS} ticks. */
	@Nullable
	public static LivingEntity order(ServerWorld world, @Nullable UUID player) {
		Strike s = player == null ? null : STRIKES.get(player);
		if (s == null) return null;
		if (world.getTime() - s.time > ORDER_TICKS || s.target.isRemoved() || s.target.getWorld() != world) {
			STRIKES.remove(player);
			return null;
		}
		return s.target;
	}

	/** Whoever this turtle is angry at, or null. */
	@Nullable
	public static LivingEntity grudge(TurtleEntity t) {
		Grudge g = GRUDGES.get(t);
		if (g == null || !(t.getWorld() instanceof ServerWorld world)) return null;
		Entity e = world.getTime() > g.until ? null : world.getEntity(g.target);
		if (!(e instanceof LivingEntity living) || !living.isAlive()) {
			GRUDGES.remove(t);
			return null;
		}
		if (living instanceof PlayerEntity && world.getDifficulty() == Difficulty.PEACEFUL) return null;
		return living;
	}

	public static void forgive(TurtleEntity t) { GRUDGES.remove(t); }

	/** The point to aim at or fly to: for the dragon, its nearest body part, since its own position is far from most of it. */
	public static Vec3d aimPoint(LivingEntity target, Vec3d from) {
		if (target instanceof EnderDragonEntity dragon) {
			Vec3d best = null;
			for (EnderDragonPart part : dragon.getBodyParts()) {
				Vec3d c = part.getBoundingBox().getCenter();
				if (best == null || c.squaredDistanceTo(from) < best.squaredDistanceTo(from)) best = c;
			}
			if (best != null) return best;
		}
		return target.getPos().add(0, target.getHeight() * 0.5, 0);
	}

	/** Distance from the turtle to the target's nearest surface-ish point (the dragon's nearest part). */
	public static double distance(TurtleEntity t, LivingEntity target) {
		if (target instanceof EnderDragonEntity) return aimPoint(target, t.getPos()).distanceTo(t.getPos().add(0, t.getHeight() * 0.5, 0));
		return t.distanceTo(target);
	}

	/** Distance between two bodies' sides rather than their middles: a World turtle's middle is 18 blocks inside it. */
	public static double gap(LivingEntity a, LivingEntity b) { return Math.max(0, a.distanceTo(b) - (a.getWidth() + b.getWidth()) * 0.5); }

	/** How far away a target can be and still be chased. The dragon circles wide. */
	public static double range(LivingEntity target) { return target instanceof EnderDragonEntity ? 128 : 24; }

	/**
	 * The damage a turtle's bite or beam does. The dragon only takes damage from players (or explosions), so a turtle
	 * fighting it on its owner's orders strikes in the owner's name.
	 */
	public static DamageSource hitSource(ServerWorld world, TurtleEntity t, LivingEntity target, boolean magic) {
		PlayerEntity owner = Loyalty.ownerPlayer(t);
		if (target instanceof EnderDragonEntity && owner != null) return world.getDamageSources().create(magic ? DamageTypes.INDIRECT_MAGIC : DamageTypes.MOB_ATTACK, t, owner);
		return magic ? world.getDamageSources().indirectMagic(t, t) : world.getDamageSources().mobAttack(t);
	}

	/** Like a creeper, a creeper turtle runs from cats; like a skeleton, a wither turtle runs from wolves. */
	public static boolean fears(TurtleType type, LivingEntity e) {
		if (type == TurtleTypes.CREEPER) return e instanceof CatEntity || e instanceof OcelotEntity;
		if (type == TurtleTypes.WITHER) return e instanceof WolfEntity;
		return false;
	}

	private Combat() {}
}
