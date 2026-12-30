package org.devines.cheloniculture.behavior;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.FleeEntityGoal;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.ai.pathing.Path;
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
import java.util.function.Predicate;

/**
 * The goals behind the behavior types. Every turtle gets them; each checks the turtle's type when it runs. There is
 * deliberately no group revenge (except among Neutral-type turtles, like bees), and nothing picks another
 * turtle as a target except an owner's own attack, a player's goading rod ({@link Duel}) or, for the ones that fight back,
 * being hit by it.
 */
public final class TurtleBrain {
	private static final Identifier HURRY = Identifier.of("cheloniculture", "hurry");
	private static final Identifier FUSE_SWELL = Identifier.of("cheloniculture", "fuse_swell");
	/** A guardian turtle's beam charges this long (ticks) before it hits; a guardian takes 80. */
	public static final int BEAM_TICKS = 60;
	/** The furthest from its target's middle a turtle blows itself up, however big the target. */
	private static final double BLAST_REACH = 3;

	public static void addGoals(TurtleEntity t, GoalSelector goals) {
		// below zero: a provoked turtle fights instead of running off in vanilla's panic goal (priority 0)
		// fear and sunlight beat even a fight, as for creepers and skeletons
		goals.add(-2, new Flee(t));
		goals.add(-2, new Shelter(t));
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
		// a Passive turtle never fights, not even back when goaded into being a target; otherwise a duel comes before the other genes and the type
		Genome.Temper temper = temper(t);
		// babies leave fighting to the grown-ups, except with the Hostile gene (like a baby zombie)
		if (t.isBaby() && temper != Genome.Temper.HOSTILE) return null;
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
		}
		if (attacksOnSight(t)) {
			// whoever hit it comes first, whatever it is; then its usual prey
			LivingEntity grudge = provoker(t);
			return grudge != null ? grudge : nearest(t, e -> hunts(t, e));
		}
		// like an enderman: left alone it is harmless, hit it and it comes for you
		if (type == TurtleTypes.ENDER) return t.getWorld().getDifficulty() != Difficulty.PEACEFUL && valid(t, t.getAttacker(), false) ? t.getAttacker() : null;
		// like a wolf or a bee: hit one and it (and the others near it) hold a grudge
		if (type == TurtleTypes.NEUTRAL) return provoker(t);
		if (!Roles.tameable(type) || Loyalty.sitting(t)) return null;
		// the owner's command: whatever they last hit, by hand or by arrow (may be a turtle, or the dragon)
		LivingEntity ordered = t.getWorld() instanceof ServerWorld world ? Combat.order(world, Loyalty.owner(t)) : null;
		if (valid(t, ordered, true)) return ordered;
		PlayerEntity owner = Loyalty.ownerPlayer(t);
		if (owner != null && valid(t, owner.getAttacker(), false)) return owner.getAttacker();
		return type != TurtleTypes.MISSILE && valid(t, t.getAttacker(), false) ? t.getAttacker() : null;
	}

	/** Goes for some things unprovoked: a hostile type, or any type with the Hostile gene, unless its temper genes say otherwise. */
	public static boolean attacksOnSight(TurtleEntity t) {
		Genome.Temper temper = temper(t);
		return temper == Genome.Temper.HOSTILE || temper == Genome.Temper.TYPE && Roles.hostile(Roles.of(t));
	}

	/** Whether this turtle would start on this one unprovoked, right now, if it saw it nearby. */
	public static boolean hunts(TurtleEntity t, LivingEntity e) { return attacksOnSight(t) && !calmedByLight(t) && prey(t, e); }

	/** Neutral for now, as a spider is in light (the same brightness), unless a temper gene has the say (issue #14). */
	private static boolean calmedByLight(TurtleEntity t) {
		return temper(t) == Genome.Temper.TYPE && Roles.calmInLight(Roles.of(t)) && t.getBrightnessAtEyes() >= 0.5f;
	}

	/** Whether a turtle that {@link #attacksOnSight} goes for this one unprovoked. Never another turtle (issue #7). */
	private static boolean prey(TurtleEntity t, LivingEntity e) {
		if (e instanceof TurtleEntity || e instanceof ArmorStandEntity) return false;
		boolean peaceful = t.getWorld().getDifficulty() == Difficulty.PEACEFUL;
		if (e instanceof PlayerEntity p) return !peaceful && huntable(p);
		// the Hostile gene and the Hostile type hate everything alive around them, not just players
		if (temper(t) == Genome.Temper.HOSTILE || Roles.of(t) == TurtleTypes.HOSTILE) return true;
		// like a zombie: players and villagers
		return !peaceful && Roles.of(t) == TurtleTypes.UNDEAD && e instanceof MerchantEntity;
	}

	/** Whoever this turtle holds a grudge against, if it can go for them now. May be a turtle. */
	@Nullable
	private static LivingEntity provoker(TurtleEntity t) {
		LivingEntity grudge = Combat.grudge(t);
		return valid(t, grudge, true) ? grudge : null;
	}

	private static boolean huntable(PlayerEntity p) { return !p.isCreative() && !p.isSpectator() && p.isAlive(); }

	/** The nearest living thing within 12 blocks that it can see and that passes the test. */
	@Nullable
	private static LivingEntity nearest(TurtleEntity t, Predicate<LivingEntity> test) {
		LivingEntity best = null;
		for (LivingEntity e : t.getWorld().getEntitiesByClass(LivingEntity.class, t.getBoundingBox().expand(12), e -> e != t && e.isAlive()
				&& test.test(e))) {
			if ((best == null || t.squaredDistanceTo(e) < t.squaredDistanceTo(best)) && t.canSee(e)) best = e;
		}
		return best;
	}

	private static Genome.Temper temper(TurtleEntity t) {
		Genome g = TurtleHooks.genomeOf(t);
		return g == null ? Genome.Temper.TYPE : g.temper();
	}

	private static boolean valid(TurtleEntity t, @Nullable LivingEntity e, boolean commanded) {
		if (e == null || e == t || !e.isAlive() || Combat.gap(t, e) > Combat.range(e)) return false;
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
		private int cooldown, fuse, draw, beam;
		/** Which way a ranged turtle circles its target (1 or -1), and where it is on the circle. */
		private int strafe = 1;
		private double orbit;
		/** A climber with no way to walk to its target: it goes straight there, up whatever is in between. */
		private boolean straight;
		/** The current target is a goading rod opponent. */
		private boolean dueling;

		Attack(TurtleEntity t) {
			this.t = t;
			setControls(EnumSet.of(Control.MOVE, Control.LOOK));
		}

		@Override public boolean canStart() { return (target = pickTarget(t)) != null; }

		@Override
		public boolean shouldContinue() {
			if (target == null || !target.isAlive() || Loyalty.sitting(t) || temper(t) == Genome.Temper.PASSIVE || Combat.gap(t, target) > Combat.range(target)) return false;
			// a duel starting or ending (broken up, tagged, timed out) changes who to go for
			TurtleEntity rival = Duel.opponent(t);
			if (rival != null ? rival != target : dueling) return false;
			if (rival == null && target instanceof TurtleEntity other && TurtleHooks.isTagged(other)) return false;
			// a Neutral turtle calms down when its grudge runs out
			if (rival == null && temper(t) == Genome.Temper.TYPE && Roles.of(t) == TurtleTypes.NEUTRAL && Combat.grudge(t) != target) return false;
			if (rival == null && attacksOnSight(t)) {
				// turn on whoever hit it last, and leave them be once that is forgotten, unless they are its prey anyway
				LivingEntity grudge = provoker(t);
				if (grudge != null ? grudge != target : !prey(t, target)) return false;
				// a chase that comes out into the light is given up sooner or later, at a spider's odds
				if (grudge == null && calmedByLight(t) && t.getRandom().nextInt(100) == 0) return false;
			}
			return !(target instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()));
		}

		@Override public boolean shouldRunEveryTick() { return true; }

		@Override
		public void start() {
			dueling = target == Duel.opponent(t);
			hurry(t, true);
			orbit = Math.atan2(t.getZ() - target.getZ(), t.getX() - target.getX());
		}

		@Override
		public void stop() {
			hurry(t, false);
			setDraw(0);
			setBeam(null);
			target = null;
			straight = false;
			setFuse(0);
			t.getNavigation().stop();
			land(t);
		}

		@Override
		public void tick() {
			if (!(t.getWorld() instanceof ServerWorld world) || target == null) return;
			TurtleType type = Roles.of(t);
			Genome genome = TurtleHooks.ensureGenome(t);
			float damage = Roles.hit(type, genome);
			// a Safe turtle never blows up: it bites for its half heart like anyone else
			boolean safe = genome.has(Trait.SAFE);
			boolean dragon = target instanceof net.minecraft.entity.boss.dragon.EnderDragonEntity;
			Vec3d aim = Combat.aimPoint(target, t.getPos());
			t.getLookControl().lookAt(aim.x, aim.y, aim.z, 30, 30);
			double reach = t.getWidth() * 0.5 + (dragon ? 2.5 : target.getWidth() * 0.5) + 0.8;
			double distance = Combat.distance(t, target);
			// a blast is measured from the middle of its victim, so with a huge one (the World turtle) go right in
			boolean blast = !safe && (type == TurtleTypes.CREEPER || type == TurtleTypes.MISSILE);
			if (blast && !dragon) reach = Math.min(reach, BLAST_REACH);
			// how far a huge target sticks out: archers and beams keep their distance from its edge
			double girth = dragon ? 0 : Math.max(0, target.getWidth() * 0.5 - 1);
			if (cooldown > 0) cooldown--;

			if (type == TurtleTypes.MISSILE) {
				flyToward(t, dragon ? aim : target.getPos().add(0, Math.min(1, target.getHeight() * 0.5), 0), 1.8); // homes straight in
			} else if (Roles.ranged(type) && Roles.flies(type)) {
				circleAbove(distance - girth);
			} else if (Roles.flies(type)) {
				if (distance > reach * 0.7) flyToward(t, dragon ? aim : target.getPos().add(0, target.getHeight() * 0.6, 0), 1.0);
				else t.setVelocity(t.getVelocity().multiply(0.6));
			} else if (Roles.ranged(type)) {
				keepAway(distance, 6 + girth, 12 + girth);
			} else if (Roles.beam(type)) {
				if (beam > 0) t.getNavigation().stop(); // holds still while the beam charges
				else keepAway(distance, 5 + girth, 11 + girth);
			} else if (distance > reach * 0.7) {
				if (Roles.climbs(type)) crawl();
				// right to its block: startMovingTo(target) stops a block short, which can be just out of reach of one that stands still
				else if (t.age % 5 == 0) t.getNavigation().startMovingAlong(t.getNavigation().findPathTo(target, 0), 2.0);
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
				if (cooldown == 0 && distance < 16 + girth && t.canSee(target)) {
					setDraw(draw + 1);
					if (draw >= 15) {
						shoot(world, damage, aim);
						setDraw(0);
					}
				} else setDraw(0);
			} else if (Roles.beam(type)) {
				// a guardian's laser: lock on, charge, then it hits wherever the target went
				if (cooldown == 0 && distance < 14 + girth && t.canSee(target)) {
					if (++beam == 1) {
						t.playSound(SoundEvents.ENTITY_GUARDIAN_ATTACK, 1f, 1.2f);
						setBeam(world);
					}
					if (beam >= BEAM_TICKS) {
						setBeam(null);
						cooldown = 40;
						if (target.damage(world, Combat.hitSource(world, t, target, true), damage) && !safe) onHit(type);
					}
				} else setBeam(null);
			} else if (cooldown == 0 && distance < reach) {
				cooldown = 20;
				if (target.damage(world, Combat.hitSource(world, t, target, false), damage) && !safe) onHit(type);
			}
		}

		/** A spider's way of getting there: on foot if there is a path, else straight at it, and up the walls (isClimbing does the lifting). */
		private void crawl() {
			if (t.age % 10 == 0) {
				Path path = t.getNavigation().findPathTo(target, 0);
				straight = path == null || !path.reachesTarget();
				if (straight) t.getNavigation().stop();
				else t.getNavigation().startMovingAlong(path, 2.0);
			}
			if (!straight) return;
			Vec3d way = target.getPos().subtract(t.getPos()).multiply(1, 0, 1);
			if (way.lengthSquared() < 0.04) return;
			way = way.normalize().multiply(0.2);
			// swimming ignores ladders, so out of a pool it needs a hand
			t.setVelocity(way.x, t.isTouchingWater() && t.horizontalCollision ? 0.2 : t.getVelocity().y, way.z);
			float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
			t.setYaw(yaw);
			t.bodyYaw = yaw;
		}

		/** Stay between {@code near} and {@code far} blocks from the target, sidestepping around it so it is hard to hit. */
		private void keepAway(double distance, double near, double far) {
			if (t.age % 10 != 0) return;
			if (t.getRandom().nextInt(5) == 0) strafe = -strafe;
			if (distance > far) {
				t.getNavigation().startMovingTo(target, 2.0);
				return;
			}
			Vec3d away = t.getPos().subtract(target.getPos()).multiply(1, 0, 1);
			if (away.lengthSquared() < 1e-3) away = new Vec3d(1, 0, 0);
			Vec3d spot = target.getPos().add(away.normalize().rotateY(strafe * 0.6f).multiply((near + far) / 2));
			t.getNavigation().startMovingTo(spot.x, t.getY(), spot.z, distance < near ? 2.4 : 1.6);
		}

		/** A winged archer circles well above its target, out of reach. */
		private void circleAbove(double distance) {
			if (t.getRandom().nextInt(200) == 0) strafe = -strafe;
			double radius = 7 + target.getWidth() * 0.5;
			orbit += strafe * 0.035;
			Vec3d center = target.getPos();
			flyToward(t, center.add(Math.cos(orbit) * radius, 5 + target.getHeight() * 0.5, Math.sin(orbit) * radius), distance > 14 ? 1.4 : 0.9);
		}

		/** Starts (world given) or ends (null) the vanilla-style beam the clients draw from this turtle to its target. */
		private void setBeam(@org.jetbrains.annotations.Nullable ServerWorld world) {
			if (world == null) {
				beam = 0;
				if (t.hasAttached(ModAttachments.BEAM)) t.removeAttached(ModAttachments.BEAM);
				return;
			}
			t.setAttached(ModAttachments.BEAM, (long) target.getId() << 32 | (world.getTime() & 0xFFFFFFFFL));
		}


		private void onHit(TurtleType type) {
			if (type == TurtleTypes.WITHER) target.addStatusEffect(new StatusEffectInstance(StatusEffects.WITHER, Roles.WITHER_TICKS), t);
			if (type == TurtleTypes.BLAZING) target.setOnFireFor(4);
		}

		private void shoot(ServerWorld world, float damage, Vec3d at) {
			cooldown = 15;
			ArrowEntity arrow = new ArrowEntity(world, t, new ItemStack(Items.ARROW), null);
			arrow.setDamage(damage / 2.0); // arrow damage is multiplied by its speed
			arrow.pickupType = PersistentProjectileEntity.PickupPermission.DISALLOWED;
			// the dragon only takes damage from players: these arrows fly in the owner's name
			PlayerEntity owner = Loyalty.ownerPlayer(t);
			if (target instanceof net.minecraft.entity.boss.dragon.EnderDragonEntity && owner != null) arrow.setOwner(owner);
			Vec3d aim = (target instanceof net.minecraft.entity.boss.dragon.EnderDragonEntity ? at : target.getPos().add(0, target.getHeight() * 0.6, 0)).subtract(arrow.getPos());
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
			TurtleEntity rival = Duel.opponent(t);
			t.discard();
			Duel.blast(t, rival, () -> world.createExplosion(t, at.x, at.y + 0.2, at.z, power, World.ExplosionSourceType.MOB));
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
			boolean flier = followsByAir(Roles.of(t));
			if (t.squaredDistanceTo(owner) > 16 * 16 && (owner.isOnGround() || flier)) {
				t.refreshPositionAndAngles(owner.getX(), owner.getY(), owner.getZ(), t.getYaw(), 0); // like a dog catching up
			} else if (flier) {
				flyToward(t, owner.getPos().add(0, 2.5, 0), 1.0);
			} else if (t.age % 10 == 0) {
				t.getNavigation().startMovingTo(owner, 2.0);
			}
		}
	}

	/** A missile only takes off to strike; it walks after its owner like any turtle. */
	public static boolean followsByAir(TurtleType type) { return Roles.flies(type) && type != TurtleTypes.MISSILE; }

	/** Creeper turtles run from cats, wither turtles from wolves. */
	private static final class Flee extends FleeEntityGoal<LivingEntity> {
		private final TurtleEntity t;

		Flee(TurtleEntity t) {
			super(t, LivingEntity.class, e -> Combat.fears(Roles.of(t), e), 8f, 1.4, 2.0, EntityPredicates.EXCEPT_CREATIVE_OR_SPECTATOR::test);
			this.t = t;
		}

		@Override
		public boolean canStart() {
			TurtleType type = Roles.of(t);
			return (type == TurtleTypes.CREEPER || type == TurtleTypes.WITHER) && !Loyalty.sitting(t) && super.canStart();
		}

		@Override
		public void start() {
			hurry(t, true);
			super.start();
		}

		@Override
		public void stop() {
			hurry(t, false);
			super.stop();
		}
	}

	/** An undead turtle in daylight heads for water or shade, as a skeleton does. */
	private static final class Shelter extends Goal {
		private final TurtleEntity t;
		private BlockPos spot;

		Shelter(TurtleEntity t) {
			this.t = t;
			setControls(EnumSet.of(Control.MOVE));
		}

		/** Out in the sun, where it burns (see {@link TypeTicks}). */
		static boolean exposed(TurtleEntity t) {
			World w = t.getWorld();
			return Roles.of(t) == TurtleTypes.UNDEAD && w.isDay() && !t.isTouchingWaterOrRain() && underSky(w, t.getBlockPos());
		}

		@Override
		public boolean canStart() { return t.age % 20 == 0 && !Loyalty.sitting(t) && exposed(t) && (spot = findShelter(t)) != null; }

		@Override public boolean shouldContinue() { return exposed(t) && !t.getNavigation().isIdle(); }

		@Override
		public void start() {
			hurry(t, true);
			t.getNavigation().startMovingTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 2.0);
		}

		@Override
		public void stop() {
			hurry(t, false);
			t.getNavigation().stop();
		}
	}

	/** Nothing overhead at all (leaves count as shade). The heightmap, not sky light, so it is right the moment a block is placed. */
	public static boolean underSky(World w, BlockPos p) { return w.getTopY(Heightmap.Type.MOTION_BLOCKING, p.getX(), p.getZ()) <= p.getY() + 1; }

	/** The nearest water or shaded floor within about 10 blocks, or null. */
	@Nullable
	public static BlockPos findShelter(TurtleEntity t) {
		World w = t.getWorld();
		BlockPos at = t.getBlockPos(), best = null;
		for (BlockPos p : BlockPos.iterateOutwards(at, 10, 3, 10)) {
			boolean water = w.getFluidState(p).isIn(FluidTags.WATER);
			boolean shade = !water && w.getBlockState(p).getCollisionShape(w, p).isEmpty() && w.getBlockState(p.up()).getCollisionShape(w, p.up()).isEmpty()
				&& w.getBlockState(p.down()).isSolidBlock(w, p.down()) && !underSky(w, p);
			if (water || shade) {
				best = p.toImmutable();
				break; // outwards: the first is about the nearest
			}
		}
		return best;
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
