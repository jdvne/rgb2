package org.devines.gunner.mob;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gun;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.shoot.Shooting;

import java.util.EnumSet;
import java.util.function.BooleanSupplier;

/**
 * Any mob with a gun in its main hand and a target: it keeps its distance and a clear line, takes aim (a click; a sniper's red beam), fires a burst and waits. Out of
 * sight, it has to take aim again. Its aim lags behind a target that moves across it. The numbers are {@link Tuning.Use}.
 */
public class GunGoal extends Goal {
	/** Out of sight for so short a time doesn't spoil its aim. */
	private static final int PATIENCE = 4;
	private static final DustParticleEffect BEAM = new DustParticleEffect(0xFF2020, 0.45f);

	protected final MobEntity mob;
	private final BooleanSupplier walks;
	private Vec3d aim;
	private int hidden, aimed, left, rest, path;
	protected int turnIn;
	private double next;
	private boolean toLeft;

	/** @param walks whether it may move: not a piglin, whose brain does that, nor a lookout at its post */
	public GunGoal(MobEntity mob, BooleanSupplier walks, boolean moves) {
		this.mob = mob;
		this.walks = walks;
		setControls(moves ? EnumSet.of(Control.MOVE, Control.LOOK) : EnumSet.of(Control.LOOK));
	}

	@Override public boolean canStart() { return Gun.of(mob.getMainHandStack()) != null && mob.getTarget() != null && mob.getTarget().isAlive(); }
	@Override public boolean shouldRunEveryTick() { return true; }

	@Override
	public void start() {
		mob.setAttacking(true);
		aim = null;
		hidden = aimed = left = path = 0;
		rest = mob.getRandom().nextInt(10); // so that several don't fire as one
	}

	@Override
	public void stop() {
		mob.setAttacking(false);
		if (walks.getAsBoolean()) mob.getNavigation().stop();
	}

	@Override
	public void tick() {
		LivingEntity target = mob.getTarget();
		Gun gun = Gun.of(mob.getMainHandStack());
		if (target == null || gun == null) return;
		boolean sees = mob.getVisibilityCache().canSee(target);
		double far = mob.distanceTo(target);
		mob.getLookControl().lookAt(target, 30, 30);
		move(target, gun, sees, far);
		if (!sees || far > gun.use.reach()) {
			if (++hidden > PATIENCE) { aimed = left = 0; aim = null; }
			return;
		}
		hidden = 0;
		Vec3d middle = target.getBoundingBox().getCenter();
		aim = aim == null ? middle : aim.lerp(middle, Tuning.MOB_TRACKING);
		if (rest > 0) { rest--; return; }
		if (left == 0) {
			if (aimed++ == 0) warn(gun);
			if (gun.scoped() && aimed % 2 == 0) beam();
			if (aimed < Tuning.mobAim(gun, mob.getWorld().getDifficulty())) return;
			left = gun.use.burst();
			next = 0;
		}
		if (--next > 0) return;
		next += gun.stats.interval();
		Shooting.fire(mob, mob.getMainHandStack(), Hand.MAIN_HAND, aim.subtract(mob.getEyePos()), Tuning.mobSpread(gun, mob.getWorld().getDifficulty(), target instanceof PlayerEntity), gun.scoped() ? 1 : Shooting.UNSCOPED);
		if (--left == 0) {
			aimed = 0;
			rest = rest(gun) + mob.getRandom().nextInt(10);
		}
	}

	/** How long it waits after a burst. */
	protected int rest(Gun gun) { return gun.use.rest(); }

	/** To where it likes to fight from, every tick. */
	protected void move(LivingEntity target, Gun gun, boolean sees, double far) {
		if (!walks.getAsBoolean()) return;
		int keep = gun.use.keep();
		if (!sees || far > keep * 1.25) {
			if (--path > 0) return;
			path = 10;
			mob.getNavigation().startMovingTo(target, 1);
			return;
		}
		path = 0;
		mob.getNavigation().stop();
		if (--turnIn <= 0) {
			turnIn = 20 + mob.getRandom().nextInt(30);
			toLeft = !toLeft;
		}
		mob.lookAtEntity(target, 30, 30);
		// a rifleman stands still while he aims
		float side = gun.use.burst() == 1 && aimed > 0 ? 0 : toLeft ? 0.5f : -0.5f, ahead = far < keep * 0.5 ? -0.5f : 0;
		if (side != 0 || ahead != 0) mob.getMoveControl().strafeTo(ahead, side);
	}

	private void warn(Gun gun) {
		var sound = gun.scoped() ? ModSounds.CHARGED : ModSounds.LOADED;
		mob.getWorld().playSound(null, mob.getX(), mob.getEyeY(), mob.getZ(), sound, SoundCategory.HOSTILE, gun.use.reach() / 16f, gun.scoped() ? 0.7f : 1);
	}

	/** Along its aim, up to just before whoever it is meant for. */
	private void beam() {
		Vec3d from = mob.getEyePos().add(0, -0.2, 0), way = aim.subtract(from);
		double length = way.length() - 1;
		way = way.normalize();
		for (double d = 1; d < length; d += 0.9) {
			Vec3d p = from.add(way.multiply(d));
			((ServerWorld) mob.getWorld()).spawnParticles(BEAM, p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}
}
