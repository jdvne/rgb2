package org.devines.cheloniculture.behavior;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * The goals behind the behavior types. Every turtle gets them; each checks the turtle's type when it runs. There is
 * deliberately no group revenge, and nothing picks another
 * turtle as a target except an owner's own attack, a player's goading rod ({@link Duel}) or the Hostile gene.
 */
public final class TurtleBrain {
	private static final Identifier HURRY = Identifier.of("cheloniculture", "hurry");
	private static final Identifier FUSE_SWELL = Identifier.of("cheloniculture", "fuse_swell");

	public static void addGoals(TurtleEntity t, GoalSelector goals) {
		// below zero: a provoked turtle fights instead of running off in vanilla's panic goal (priority 0)
		goals.add(-1, new Sit(t));
		goals.add(-1, new Attack(t));
		goals.add(1, new Follow(t));
		goals.add(2, new Soar(t));
		goals.add(2, new org.devines.cheloniculture.automation.SeekTidePortalGoal(t)); // with the tempt goal, before wandering
	}

	/** Who this turtle wants to hurt right now, or null. */
	@Nullable
	public static LivingEntity pickTarget(TurtleEntity t) {
		TurtleType type = Roles.of(t);
		if (t.isBaby()) return null;
		// the Passive gene beats even a goading rod; otherwise a duel comes before the other genes and the type
		Genome.Temper temper = temper(t);
		if (temper == Genome.Temper.PASSIVE) return null;
		TurtleEntity rival = Duel.opponent(t);
		if (rival != null) return rival;
		// slot genes override the type's temper
		if (temper != Genome.Temper.TYPE) {
			if (Loyalty.sitting(t) || Miner.isMiner(t)) return null;
			boolean peaceful = t.getWorld().getDifficulty() == Difficulty.PEACEFUL;
			if (temper == Genome.Temper.NEUTRAL) {
				LivingEntity by = t.getAttacker();
				return valid(t, by, true) && !(peaceful && by instanceof PlayerEntity) ? by : null;
			}
			return anything(t, peaceful);
		}
		if (Roles.hostile(type)) {
			if (t.getWorld().getDifficulty() == Difficulty.PEACEFUL) return null;
			PlayerEntity p = t.getWorld().getClosestPlayer(t.getX(), t.getY(), t.getZ(), 12, e -> e instanceof PlayerEntity q && !q.isCreative() && !q.isSpectator() && q.isAlive());
			return p != null && t.canSee(p) ? p : null;
		}
		// like an enderman: left alone it is harmless, hit it and it comes for you
		if (type == TurtleTypes.ENDER) return t.getWorld().getDifficulty() != Difficulty.PEACEFUL && valid(t, t.getAttacker(), false) ? t.getAttacker() : null;
		if (!Roles.tameable(type) || Loyalty.sitting(t)) return null;
		PlayerEntity owner = Loyalty.ownerPlayer(t);
		if (owner != null) {
			LivingEntity attacked = owner.getAttacking(); // the owner's command; may be a turtle
			if (valid(t, attacked, true) && owner.age - owner.getLastAttackTime() < 200) return attacked;
			if (valid(t, owner.getAttacker(), false)) return owner.getAttacker();
		}
		return type != TurtleTypes.MISSILE && valid(t, t.getAttacker(), false) ? t.getAttacker() : null;
	}

	private static Genome.Temper temper(TurtleEntity t) {
		Genome g = TurtleHooks.genomeOf(t);
		return g == null ? Genome.Temper.TYPE : g.temper();
	}

	/** The Hostile gene: the nearest living thing it can see, owner and other turtles included. */
	@Nullable
	private static LivingEntity anything(TurtleEntity t, boolean peaceful) {
		LivingEntity best = null;
		for (LivingEntity e : t.getWorld().getEntitiesByClass(LivingEntity.class, t.getBoundingBox().expand(12), e -> e != t && e.isAlive()
				&& !(e instanceof ArmorStandEntity) && !(e instanceof PlayerEntity p && (peaceful || p.isCreative() || p.isSpectator())))) {
			if ((best == null || t.squaredDistanceTo(e) < t.squaredDistanceTo(best)) && t.canSee(e)) best = e;
		}
		return best;
	}

	private static boolean valid(TurtleEntity t, @Nullable LivingEntity e, boolean commanded) {
		if (e == null || e == t || !e.isAlive() || e.squaredDistanceTo(t) > 24 * 24) return false;
		if (e.getUuid().equals(Loyalty.owner(t))) return false;
		if (e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator())) return false;
		if (e instanceof TurtleEntity other) {
			// turtles only fight each other on command, never a stablemate and never a tagged turtle
			return commanded && !TurtleHooks.isTagged(other) && (Loyalty.owner(other) == null || !Loyalty.owner(other).equals(Loyalty.owner(t)));
		}
		return true;
	}

	/** Turtles crawl on land (about 0.06 blocks a tick); chasing and following need to be much quicker. */
	private static void hurry(TurtleEntity t, boolean on) {
		EntityAttributeInstance speed = t.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
		if (speed == null) return;
		if (on) speed.updateModifier(new EntityAttributeModifier(HURRY, 3.0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		else speed.removeModifier(HURRY);
	}

	/** Steer through the air toward a point. */
	private static void flyToward(TurtleEntity t, Vec3d to, double speed) {
		((Flyer) t).chelo$setGoalFlying(true);
		t.setNoGravity(true);
		t.getNavigation().stop();
		Vec3d d = to.subtract(t.getPos());
		if (d.lengthSquared() < 0.01) return;
		Vec3d v = t.getVelocity().multiply(0.7).add(d.normalize().multiply(speed * 0.3));
		if (t.horizontalCollision) v = new Vec3d(v.x, 0.2, v.z); // climb over whatever is in the way
		t.setVelocity(v);
		t.velocityDirty = true;
		float yaw = (float) Math.toDegrees(Math.atan2(-v.x, v.z));
		t.setYaw(yaw);
		t.bodyYaw = t.headYaw = yaw;
	}

	private static void land(TurtleEntity t) {
		((Flyer) t).chelo$setGoalFlying(false);
		t.setNoGravity(false);
	}

	private static final class Sit extends Goal {
		private final TurtleEntity t;

		Sit(TurtleEntity t) {
			this.t = t;
			setControls(EnumSet.of(Control.MOVE, Control.JUMP));
		}

		@Override public boolean canStart() { return Loyalty.sitting(t); }

		@Override public void start() { t.getNavigation().stop(); }

		@Override public void tick() { t.getNavigation().stop(); }
	}

	private static final class Attack extends Goal {
		private final TurtleEntity t;
		private LivingEntity target;
		private int cooldown, fuse, draw;
		/** The current target is a goading rod opponent. */
		private boolean dueling;

		Attack(TurtleEntity t) {
			this.t = t;
			setControls(EnumSet.of(Control.MOVE, Control.LOOK));
		}

		@Override public boolean canStart() { return (target = pickTarget(t)) != null; }

		@Override
		public boolean shouldContinue() {
			if (target == null || !target.isAlive() || Loyalty.sitting(t) || temper(t) == Genome.Temper.PASSIVE || t.squaredDistanceTo(target) > 24 * 24) return false;
			// a duel starting or ending (broken up, tagged, timed out) changes who to go for
			TurtleEntity rival = Duel.opponent(t);
			if (rival != null ? rival != target : dueling) return false;
			// the Hostile gene goes for tagged turtles too
			if (rival == null && temper(t) != Genome.Temper.HOSTILE && target instanceof TurtleEntity other && TurtleHooks.isTagged(other)) return false;
			return !(target instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()));
		}

		@Override public boolean shouldRunEveryTick() { return true; }

		@Override
		public void start() {
			dueling = target == Duel.opponent(t);
			hurry(t, true);
		}

		@Override
		public void stop() {
			hurry(t, false);
			setDraw(0);
			target = null;
			setFuse(0);
			t.getNavigation().stop();
			land(t);
		}

		@Override
		public void tick() {
			if (!(t.getWorld() instanceof ServerWorld world) || target == null) return;
			TurtleType type = Roles.of(t);
			Genome genome = TurtleHooks.ensureGenome(t);
			float damage = genome.attackDamage(Roles.damage(type));
			// a Safe turtle never blows up: it bites for its half heart like anyone else
			boolean safe = genome.has(Trait.SAFE);
			t.getLookControl().lookAt(target, 30, 30);
			double reach = t.getWidth() * 0.5 + target.getWidth() * 0.5 + 0.8;
			double distance = t.distanceTo(target);
			if (cooldown > 0) cooldown--;

			double keep = Roles.ranged(type) ? 9 : reach * 0.7;
			if (Roles.flies(type)) {
				double above = type == TurtleTypes.MISSILE ? target.getHeight() * 0.5 : Roles.ranged(type) ? 3.5 : target.getHeight() * 0.6;
				if (distance > keep) flyToward(t, target.getPos().add(0, above, 0), type == TurtleTypes.MISSILE ? 1.8 : 1.0);
				else t.setVelocity(t.getVelocity().multiply(0.6));
			} else if (distance > keep) {
				if (t.age % 5 == 0) t.getNavigation().startMovingTo(target, 2.0);
			} else {
				t.getNavigation().stop();
			}

			if (type == TurtleTypes.CREEPER && !safe) {
				if (distance < reach + 1.2) setFuse(fuse + 1);
				else if (fuse > 0) setFuse(distance > 6 ? 0 : fuse - 1);
				if (fuse >= 30) explode(world, 3.0f);
			} else if (type == TurtleTypes.MISSILE && !safe) {
				if (distance < reach) explode(world, 3.0f);
			} else if (Roles.ranged(type)) {
				// raise the bow, hold it a moment, loose
				if (cooldown == 0 && distance < 16 && t.canSee(target)) {
					setDraw(draw + 1);
					if (draw >= 15) {
						shoot(world, damage);
						setDraw(0);
					}
				} else setDraw(0);
			} else if (cooldown == 0 && distance < reach) {
				cooldown = 20;
				if (target.damage(world, world.getDamageSources().mobAttack(t), damage) && !safe) onHit(type);
			}
		}

		private void onHit(TurtleType type) {
			if (type == TurtleTypes.WITHER) target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, 100), t);
			if (type == TurtleTypes.BLAZING) target.setOnFireFor(4);
		}

		private void shoot(ServerWorld world, float damage) {
			cooldown = 15;
			ArrowEntity arrow = new ArrowEntity(world, t, new ItemStack(Items.ARROW), null);
			arrow.setDamage(damage / 2.0); // arrow damage is multiplied by its speed
			arrow.pickupType = PersistentProjectileEntity.PickupPermission.DISALLOWED;
			Vec3d aim = target.getPos().add(0, target.getHeight() * 0.6, 0).subtract(arrow.getPos());
			arrow.setVelocity(aim.x, aim.y + aim.horizontalLength() * 0.12, aim.z, 1.8f, 3f);
			world.spawnEntity(arrow);
			t.playSound(SoundEvents.ENTITY_SKELETON_SHOOT, 1f, 1.1f);
		}

		private void setDraw(int value) {
			if (value == 1) t.playSound(SoundEvents.ITEM_CROSSBOW_LOADING_MIDDLE.value(), 0.7f, 1.2f);
			draw = value;
			if (value > 0) t.setAttached(ModAttachments.DRAWING, true);
			else t.removeAttached(ModAttachments.DRAWING);
		}

		/** The creeper's fuse: it hisses and swells before going off. */
		private void setFuse(int value) {
			if (value > 0 && fuse == 0) t.playSound(SoundEvents.ENTITY_CREEPER_PRIMED, 1f, 0.5f);
			fuse = Math.max(0, value);
			EntityAttributeInstance scale = t.getAttributeInstance(EntityAttributes.SCALE);
			if (scale == null) return;
			if (fuse == 0) scale.removeModifier(FUSE_SWELL);
			else {
				scale.updateModifier(new EntityAttributeModifier(FUSE_SWELL, fuse / 100.0, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
				if (t.getWorld() instanceof ServerWorld world) world.spawnParticles(ParticleTypes.SMOKE, t.getX(), t.getBodyY(0.8), t.getZ(), 2, 0.2, 0.1, 0.2, 0.01);
			}
		}

		/** Kills the turtle. Block damage follows the mobGriefing game rule. */
		private void explode(ServerWorld world, float power) {
			Vec3d at = t.getPos();
			t.discard();
			world.createExplosion(t, at.x, at.y + 0.2, at.z, power, World.ExplosionSourceType.MOB);
		}
	}

	private static final class Follow extends Goal {
		private final TurtleEntity t;

		Follow(TurtleEntity t) {
			this.t = t;
			setControls(EnumSet.of(Control.MOVE, Control.LOOK));
		}

		private boolean far(double d) {
			if (!Roles.tameable(Roles.of(t))) return false; // a tamed mount or pegasus stays put, like a horse
			PlayerEntity owner = Loyalty.ownerPlayer(t);
			return owner != null && !owner.isSpectator() && !Loyalty.sitting(t) && t.squaredDistanceTo(owner) > d * d;
		}

		@Override public boolean canStart() { return far(7); }

		@Override public boolean shouldContinue() { return far(3.5); }

		@Override public boolean shouldRunEveryTick() { return true; }

		@Override public void start() { hurry(t, true); }

		@Override
		public void stop() {
			hurry(t, false);
			t.getNavigation().stop();
			land(t);
		}

		@Override
		public void tick() {
			PlayerEntity owner = Loyalty.ownerPlayer(t);
			if (owner == null) return;
			if (t.squaredDistanceTo(owner) > 16 * 16 && (owner.isOnGround() || Roles.flies(Roles.of(t)))) {
				t.refreshPositionAndAngles(owner.getX(), owner.getY(), owner.getZ(), t.getYaw(), 0); // like a dog catching up
			} else if (Roles.flies(Roles.of(t))) {
				flyToward(t, owner.getPos().add(0, 2.5, 0), 1.0);
			} else if (t.age % 10 == 0) {
				t.getNavigation().startMovingTo(owner, 2.0);
			}
		}
	}

	/** Pegasus and untamed winged turtles take off and wander through the air on their own. */
	private static final class Soar extends Goal {
		private final TurtleEntity t;
		private Vec3d point;
		private int time;

		Soar(TurtleEntity t) {
			this.t = t;
			setControls(EnumSet.of(Control.MOVE));
		}

		private boolean may() {
			TurtleType type = Roles.of(t);
			boolean kept = Roles.tameable(type) && Loyalty.owner(t) != null; // a tamed fighter stays with its owner
			boolean free = breaking() || !t.hasPassengers();
			return Roles.flies(type) && type != TurtleTypes.MISSILE && !t.isBaby() && free && !kept && !Saddles.isSaddled(t);
		}

		/** Someone is clinging to it, untamed. */
		private boolean breaking() { return Roles.rideable(Roles.of(t)) && Loyalty.owner(t) == null && t.getFirstPassenger() instanceof PlayerEntity; }

		@Override public boolean canStart() { return may() && (breaking() || t.getRandom().nextInt(120) == 0); }

		@Override public boolean shouldContinue() { return may() && (time > 0 || breaking()); }

		@Override public boolean shouldRunEveryTick() { return true; }

		@Override
		public void start() {
			time = 140 + t.getRandom().nextInt(160);
			pick();
		}

		private void pick() {
			int x = t.getBlockX() + t.getRandom().nextBetween(-8, 8), z = t.getBlockZ() + t.getRandom().nextBetween(-8, 8);
			int ground = t.getWorld().getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
			int y = Math.min(ground + t.getRandom().nextBetween(3, 7), t.getBlockY() + 6);
			point = new Vec3d(x + 0.5, y, z + 0.5);
		}

		@Override
		public void tick() {
			time--;
			if (point.squaredDistanceTo(t.getPos()) < 4) pick();
			flyToward(t, point, breaking() ? 1.3 : 0.7);
		}

		@Override
		public void stop() { land(t); } // then glides down: flyers take no fall damage
	}

	private TurtleBrain() {}
}
