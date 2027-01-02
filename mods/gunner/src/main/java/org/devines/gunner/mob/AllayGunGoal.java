package org.devines.gunner.mob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.AllayBrain;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.devines.gunner.Gun;
import org.devines.gunner.Tuning;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/** An allay with a gun defends whoever gave it. Its brain goes on flying it after that player and fetching things; this only aims and fires, and {@link Watch} says at whom. */
final class AllayGunGoal extends GunGoal {
	AllayGunGoal(AllayEntity allay) { super(allay, () -> false, false); }

	@Override
	public void tick() {
		mob.getBrain().forget(MemoryModuleType.LOOK_TARGET); // or it would look at its player while it shoots
		super.tick();
	}

	@Override protected int rest(Gun gun) { return gun.use.rest() * Tuning.ALLAY_REST; }

	/** What its bullets hit at all. Not what they can't hurt: endermen would only be chased off, and the dragon heeds nobody but players. */
	static boolean isFoe(Entity e) { return e instanceof MobEntity && e instanceof Monster && !(e instanceof EndermanEntity) && !(e instanceof EnderDragonEntity); }

	/** The nearest monster that is after the player, or that the player hit within the last five seconds (vanilla forgets it then), and that the allay sees. */
	@Nullable static MobEntity enemy(AllayEntity allay, PlayerEntity player) {
		Gun gun = Gun.of(allay.getMainHandStack());
		if (gun == null) return null;
		double reach = Math.min(Tuning.ALLAY_WATCH, gun.use.reach());
		return allay.getWorld().getEntitiesByClass(MobEntity.class, allay.getBoundingBox().expand(reach),
				m -> isFoe(m) && m.isAlive() && (m.getTarget() == player || m.getAttacker() == player) && !allay.isTeammate(m) && allay.distanceTo(m) <= reach && allay.getVisibilityCache().canSee(m))
			.stream().min(Comparator.comparingDouble(allay::squaredDistanceTo)).orElse(null);
	}

	/** Picks an enemy, and stays with it until one of them is gone. */
	static final class Watch extends Goal {
		private final AllayEntity allay;

		Watch(AllayEntity allay) {
			this.allay = allay;
			setControls(EnumSet.of(Control.TARGET));
		}

		@Override
		public boolean canStart() {
			if (Gun.of(allay.getMainHandStack()) == null) return false;
			LivingEntity enemy = AllayBrain.getLikedPlayer(allay).map(p -> enemy(allay, p)).orElse(null);
			allay.setTarget(enemy);
			return enemy != null;
		}

		@Override
		public boolean shouldContinue() {
			LivingEntity target = allay.getTarget();
			return Gun.of(allay.getMainHandStack()) != null && target != null && target.isAlive() && allay.distanceTo(target) <= Tuning.ALLAY_WATCH * 1.5 && AllayBrain.getLikedPlayer(allay).isPresent();
		}

		@Override public void stop() { allay.setTarget(null); }
	}
}
