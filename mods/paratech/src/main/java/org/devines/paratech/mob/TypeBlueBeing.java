package org.devines.paratech.mob;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperimentBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a Thaumaturgy Experiment attracts. While its experiment ({@link #home}) runs, it makes for it, turns on players near it, and shuts it
 * down if left alone beside it. Without one it is an ordinary wanderer that only strikes back, until a running one near it {@link #call calls}.
 *
 * <p>It walks wherever there is a way. Where there is none it <i>phases</i>: no collisions, no gravity, straight at its goal, until it can walk
 * again. One that loses its goal inside a wall first makes for the nearest place to stand ({@link #settle}).
 */
public class TypeBlueBeing extends HostileEntity {
	private static final RegistryKey<DamageType> SAPPED = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id("sapped"));
	private static final ParticleEffect MIST = new DustParticleEffect(0x3E7BFF, 2.5f), THIN_MIST = new DustParticleEffect(0x9CC4FF, 1.5f);
	/** It stops this near to its goal: well within its reach, so that a step back doesn't get anyone out of it. */
	private static final double CLOSE = 0.5;
	/** Ticks between looks for a path, and without getting anywhere before it phases after all. */
	private static final int REPATH = 10, PATIENCE = 40;
	/** Blocks around in which it looks for a way out of a wall. */
	private static final int WAY_OUT = 12;

	@Nullable private BlockPos home;
	/** Which of its experiment's waves it belongs to, and whether that experiment sent it, rather than found it. */
	private int wave;
	private boolean sent;
	/** Whether the experiment ran last tick. */
	private boolean active;
	private boolean phasing, sapping;
	/** Ticks beside the experiment, and since the last hit point; ticks until the next curse, the next look for a path, and until it should have got somewhere. */
	private int beside, sap, curse, repath, patience = PATIENCE;
	private Vec3d mark = Vec3d.ZERO;
	@Nullable private Vec3d exit;

	public TypeBlueBeing(EntityType<? extends TypeBlueBeing> type, World world) { super(type, world); }

	static DefaultAttributeContainer.Builder attributes() {
		return HostileEntity.createHostileAttributes().add(EntityAttributes.MAX_HEALTH, Tuning.BEING_HEALTH).add(EntityAttributes.MOVEMENT_SPEED, Tuning.BEING_SPEED)
			.add(EntityAttributes.FOLLOW_RANGE, 48).add(EntityAttributes.STEP_HEIGHT, 1);
	}

	@Override
	protected void initGoals() {
		goalSelector.add(0, new SwimGoal(this));
		goalSelector.add(1, new Pursue());
		goalSelector.add(2, new WanderAroundFarGoal(this, 0.7));
		goalSelector.add(3, new LookAtEntityGoal(this, PlayerEntity.class, 8));
		goalSelector.add(3, new LookAroundGoal(this));
	}

	// ---- its experiment ------------------------------------------------------------------------------------------------

	/** Takes an experiment for its own. */
	public void follow(ThaumaturgyExperimentBlockEntity experiment, boolean sent) {
		home = experiment.getPos();
		wave = experiment.wave();
		this.sent = sent;
	}

	public boolean isAfter(ThaumaturgyExperimentBlockEntity experiment) { return experiment.getPos().equals(home); }

	/**
	 * A running experiment in range calls. Returns whether it is after that one now. One that was sent by another stays with that while it runs, and so does one in a fight;
	 * of several, any other goes to the nearest. One that this experiment has replaced in the meantime vanishes.
	 */
	public boolean call(ThaumaturgyExperimentBlockEntity by) {
		if (isAfter(by)) {
			if (wave == by.wave()) return true;
			if (getWorld() instanceof ServerWorld world) world.spawnParticles(MIST, getX(), getBodyY(0.5), getZ(), 30, 0.3, 0.8, 0.3, 0);
			discard();
			return false;
		}
		if (experiment() != null && (sent || getTarget() != null || squaredDistanceTo(home.toCenterPos()) <= squaredDistanceTo(by.getPos().toCenterPos()))) return false;
		follow(by, false);
		return true;
	}

	public boolean isPhasing() { return phasing; }
	/** Whether it is taking health from its target right now. */
	public boolean isSapping() { return sapping; }

	/** Its experiment, if that is running, and loaded. */
	@Nullable
	private ThaumaturgyExperimentBlockEntity experiment() {
		if (home == null || !(getWorld() instanceof ServerWorld world)) return null;
		var chunk = world.getChunkManager().getWorldChunk(home.getX() >> 4, home.getZ() >> 4);
		if (chunk == null) return null;
		if (chunk.getBlockEntity(home) instanceof ThaumaturgyExperimentBlockEntity e && e.running()) return e;
		home = null; // off or gone, so it is free; if it is started again with this one around, it calls
		return null;
	}

	/** Those it may turn on. */
	protected List<? extends PlayerEntity> players() { return getWorld().getPlayers(); }

	private boolean fromHome(Entity entity, double range) { return home != null && entity.squaredDistanceTo(home.toCenterPos()) <= range * range; }

	/** The nearest player within reach of the experiment, if it is there itself. */
	@Nullable
	private PlayerEntity intruder() {
		if (!fromHome(this, Tuning.BEING_GUARD)) return null;
		PlayerEntity best = null;
		for (PlayerEntity p : players()) if (p.isAlive() && p.canTakeDamage() && fromHome(p, Tuning.BEING_GUARD) && (best == null || squaredDistanceTo(p) < squaredDistanceTo(best))) best = p;
		return best;
	}

	/** Whether it stays with this target: until that is dead, or far enough from the experiment, or from here if there is none. */
	private boolean keeps(LivingEntity target) {
		return target.isAlive() && target.canTakeDamage() && target.getWorld() == getWorld() && (active ? fromHome(target, Tuning.BEING_KEEP) : squaredDistanceTo(target) <= Tuning.BEING_GIVE_UP * Tuning.BEING_GIVE_UP);
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		ThaumaturgyExperimentBlockEntity experiment = experiment();
		if (active != (experiment != null)) setTarget(null);
		active = experiment != null;
		if (getTarget() != null && !keeps(getTarget())) setTarget(null);
		if (active && !(getTarget() instanceof PlayerEntity)) {
			PlayerEntity p = intruder();
			if (p != null) setTarget(p);
		}
		harm(world, getTarget());
		if (!active || getTarget() != null || gap(getBoundingBox(), new Box(home)) > Tuning.BEING_BESIDE) beside = 0;
		else if (++beside >= Tuning.BEING_SHUTDOWN) {
			beside = 0;
			experiment.deactivate(world);
			PackCore.signal("paratech:being_shut_down");
		}
	}

	/** It strikes back, except at players it has no eyes for while its experiment runs. */
	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		boolean hurt = super.damage(world, source, amount);
		if (hurt && isAlive() && getTarget() == null && source.getAttacker() instanceof LivingEntity by && !(by instanceof TypeBlueBeing) && !(by instanceof PlayerEntity && experiment() != null) && keeps(by)) setTarget(by);
		return hurt;
	}

	// ---- what it does to its target --------------------------------------------------------------------------------------

	private void harm(ServerWorld world, @Nullable LivingEntity target) {
		if (curse > 0) curse--;
		sapping = target != null && gap(getBoundingBox(), target.getBoundingBox()) <= Tuning.BEING_REACH;
		if (!sapping) sap = 0;
		if (target == null) return;
		if (sapping) {
			if (age % 2 == 0) mist(world, target);
			if (++sap >= Tuning.BEING_SAP_INTERVAL) {
				sap = 0;
				target.damage(world, getDamageSources().create(SAPPED, this), Tuning.BEING_SAP);
				playSound(ModMobs.BEING_SAP, 0.7f, 0.9f + random.nextFloat() * 0.3f);
				PackCore.signal("paratech:sapped");
			}
		}
		if (curse == 0 && squaredDistanceTo(target) <= Tuning.BEING_CURSE_RANGE * Tuning.BEING_CURSE_RANGE) {
			curse = Tuning.BEING_CURSE_INTERVAL;
			afflict(target);
		}
	}

	private static void mist(ServerWorld world, LivingEntity of) {
		double wide = of.getWidth() * 0.5, high = of.getHeight() * 0.3;
		world.spawnParticles(MIST, of.getX(), of.getBodyY(0.5), of.getZ(), 3, wide, high, wide, 0);
		world.spawnParticles(THIN_MIST, of.getX(), of.getBodyY(0.5), of.getZ(), 2, wide, high, wide, 0);
	}

	/** One time in ten a class F cognitohazard, if there is one that does anything to them that they don't have; otherwise any harmful effect that lasts. */
	public void afflict(LivingEntity target) {
		List<Cognitohazard> hazards = random.nextFloat() >= Tuning.BEING_HAZARD_CHANCE ? List.of()
			: EnumSet.allOf(Cognitohazard.class).stream().filter(h -> h.hazardClass == 'F' && h.affects(target) && !Cognitohazards.has(target, h)).toList();
		if (!hazards.isEmpty()) { Cognitohazards.give(target, hazards.get(random.nextInt(hazards.size()))); return; }
		List<StatusEffectInstance> effects = Registries.STATUS_EFFECT.streamEntries()
			.filter(e -> e.value().getCategory() == StatusEffectCategory.HARMFUL && !e.value().isInstant()).map(e -> new StatusEffectInstance(e, Tuning.BEING_EFFECT)).filter(target::canHaveStatusEffect).toList();
		if (!effects.isEmpty()) target.addStatusEffect(effects.get(random.nextInt(effects.size())), this);
	}

	// ---- getting there -------------------------------------------------------------------------------------------------

	/** Blocks between two boxes; 0 if they touch. */
	public static double gap(Box a, Box b) {
		double x = Math.max(0, Math.max(a.minX - b.maxX, b.minX - a.maxX)), y = Math.max(0, Math.max(a.minY - b.maxY, b.minY - a.maxY)), z = Math.max(0, Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ));
		return Math.sqrt(x * x + y * y + z * z);
	}

	private final class Pursue extends Goal {
		private Pursue() { setControls(EnumSet.of(Control.MOVE, Control.LOOK)); }

		@Override public boolean canStart() { return phasing || getTarget() != null || experiment() != null; }
		@Override public boolean shouldRunEveryTick() { return true; }
		@Override public void start() { repath = 0; progress(); }
		@Override public void stop() { getNavigation().stop(); }

		@Override
		public void tick() {
			LivingEntity target = getTarget();
			if (target != null) {
				getLookControl().lookAt(target, 30, 30);
				go(target.getBoundingBox(), Set.of(target.getBlockPos()), 1, 1.5);
			} else if (experiment() != null) { // not active: that is a tick behind, and one just loaded in a wall must not leave it
				getLookControl().lookAt(home.toCenterPos());
				go(new Box(home), besideHome(), 0, Tuning.BEING_BESIDE);
			} else if (phasing) settle();
		}
	}

	/** Where its feet can be to stand next to the experiment. */
	private Set<BlockPos> besideHome() {
		Set<BlockPos> all = new HashSet<>();
		all.add(home.up());
		for (Direction side : Direction.Type.HORIZONTAL) for (int down = 0; down <= 2; down++) all.add(home.offset(side).down(down));
		return all;
	}

	/** A tick on the way to {@code goal}: a path must end within {@code distance} of one of {@code at}, and leave no more than {@code enough} between them. */
	private void go(Box goal, Set<BlockPos> at, int distance, double enough) {
		double gap = gap(getBoundingBox(), goal);
		if (phasing) {
			exit = null;
			if (gap <= CLOSE) {
				drift(getPos());
				if (canStand()) setPhasing(false);
			} else if (age % REPATH == 0 && canStand() && path(goal, at, distance, enough)) setPhasing(false);
			else drift(goal.getHorizontalCenter());
			return;
		}
		if (gap <= CLOSE) { getNavigation().stop(); progress(); return; }
		if (--patience <= 0) {
			boolean stuck = getPos().squaredDistanceTo(mark) < 1;
			progress();
			if (stuck) { setPhasing(true); return; }
		}
		if (--repath <= 0 && (isOnGround() || isInFluid())) {
			repath = REPATH;
			if (!path(goal, at, distance, enough)) { setPhasing(true); return; }
		}
		// the last steps, off the end of the path
		if (getNavigation().isIdle()) getMoveControl().moveTo(goal.getHorizontalCenter().x, goal.minY, goal.getHorizontalCenter().z, 1);
	}

	private void progress() { mark = getPos(); patience = PATIENCE; }

	/** Sets out on foot, if there is a way that goes all the way. */
	private boolean path(Box goal, Set<BlockPos> at, int distance, double enough) {
		Path path = getNavigation().findPathTo(at, distance);
		if (path == null || !path.reachesTarget() || path.getEnd() == null) return false;
		if (gap(boxAt(path.getEnd().getBlockPos()), goal) > enough) return false;
		getNavigation().startMovingAlong(path, 1);
		return true;
	}

	/** Through anything and over anything; while it does, nothing suffocates it, and it can't fall. */
	public void setPhasing(boolean on) {
		phasing = noClip = on;
		exit = null;
		repath = 0;
		fallDistance = 0;
		setVelocity(Vec3d.ZERO);
		getNavigation().stop();
		progress();
	}

	/** Moves straight there, never into a chunk that isn't loaded or out of the bottom of the world. */
	private void drift(Vec3d to) {
		Vec3d way = to.subtract(getPos());
		double far = way.length();
		if (far > Tuning.BEING_PHASE_SPEED) way = way.multiply(Tuning.BEING_PHASE_SPEED / far);
		if (!getWorld().isPosLoaded(BlockPos.ofFloored(getPos().add(way)))) way = Vec3d.ZERO;
		way = new Vec3d(way.x, Math.max(way.y, getWorld().getBottomY() - getY()), way.z);
		setVelocity(way);
		if (way.horizontalLengthSquared() < 1.0E-4) return;
		setYaw((float) (MathHelper.atan2(way.z, way.x) * MathHelper.DEGREES_PER_RADIAN) - 90);
		setBodyYaw(getYaw());
	}

	@Override
	public void travel(Vec3d input) {
		if (phasing) move(net.minecraft.entity.MovementType.SELF, getVelocity()); else super.travel(input);
	}

	private Box boxAt(BlockPos feet) { return getDimensions(getPose()).getBoxAt(Vec3d.ofBottomCenter(feet)); }

	/** Whether nothing is in its way where it is and there is ground under it; if so it counts as standing, as paths start only from there. */
	private boolean canStand() {
		if (!getWorld().isSpaceEmpty(this) || getWorld().isSpaceEmpty(this, getBoundingBox().offset(0, -0.6, 0))) return false;
		setOnGround(true);
		return true;
	}

	/** Whether it could stand there, dry. Loads nothing. */
	public boolean fits(BlockPos feet) {
		World world = getWorld();
		if (feet.getY() <= world.getBottomY() || !world.isPosLoaded(feet)) return false;
		BlockState state = world.getBlockState(feet);
		return state.getFluidState().isEmpty() && state.getCollisionShape(world, feet).isEmpty() && world.isSpaceEmpty(this, boxAt(feet)) && !world.isSpaceEmpty(this, boxAt(feet).offset(0, -0.1, 0));
	}

	/** Phasing with nowhere to go: out of the wall, and onto its feet. */
	private void settle() {
		if (getWorld().isSpaceEmpty(this) && groundBelow()) { setPhasing(false); return; }
		if (exit == null || age % PATIENCE == 0) exit = wayOut();
		if (exit == null) setPhasing(false); else drift(exit);
	}

	private boolean groundBelow() {
		BlockPos.Mutable p = getBlockPos().mutableCopy();
		while (p.getY() >= getWorld().getBottomY()) {
			if (!getWorld().getBlockState(p).getCollisionShape(getWorld(), p).isEmpty()) return true;
			p.move(Direction.DOWN);
		}
		return false;
	}

	@Nullable
	private Vec3d wayOut() {
		for (BlockPos p : BlockPos.iterateOutwards(getBlockPos(), WAY_OUT, WAY_OUT, WAY_OUT)) if (fits(p)) return Vec3d.ofBottomCenter(p);
		BlockPos top = getWorld().getTopPosition(Heightmap.Type.MOTION_BLOCKING, getBlockPos());
		return top.getY() > getWorld().getBottomY() ? Vec3d.ofBottomCenter(top) : null;
	}

	// ---- the rest ------------------------------------------------------------------------------------------------------

	/** As any monster, but not while it has an experiment to see to. */
	@Override public boolean cannotDespawn() { return super.cannotDespawn() || experiment() != null; }
	/** Whether a player can't sleep for it. */
	@Override public boolean isAngryAt(ServerWorld world, PlayerEntity player) { return getTarget() == player; }
	@Override protected boolean canStartRiding(Entity entity) { return false; }
	@Override public boolean canUsePortals(boolean allowVehicles) { return false; }
	/** Lava it passes through on its way does nothing. */
	@Override public boolean isFireImmune() { return phasing || super.isFireImmune(); }

	@Override public int getMinAmbientSoundDelay() { return 60; }
	@Override protected SoundEvent getAmbientSound() { return ModMobs.BEING_AMBIENT; }
	@Override protected SoundEvent getHurtSound(DamageSource source) { return ModMobs.BEING_HURT; }
	@Override protected SoundEvent getDeathSound() { return ModMobs.BEING_DEATH; }
	@Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.BLOCK_AMETHYST_BLOCK_STEP, 0.3f, 0.7f); }

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		if (home != null) nbt.putLong("Home", home.asLong());
		nbt.putInt("Wave", wave);
		nbt.putBoolean("Sent", sent);
		nbt.putBoolean("Phasing", phasing);
		nbt.putInt("Beside", beside);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		home = nbt.contains("Home") ? BlockPos.fromLong(nbt.getLong("Home")) : null;
		wave = nbt.getInt("Wave");
		sent = nbt.getBoolean("Sent");
		phasing = noClip = nbt.getBoolean("Phasing");
		beside = nbt.getInt("Beside");
	}
}
