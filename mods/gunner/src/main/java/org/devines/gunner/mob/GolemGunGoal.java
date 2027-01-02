package org.devines.gunner.mob;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import org.devines.gunner.Tuning;

/** An Iron Golem shoots from a distance and keeps its punch for whoever comes close: then this stops, and vanilla's own goal takes over. */
final class GolemGunGoal extends GunGoal {
	GolemGunGoal(IronGolemEntity golem) { super(golem, () -> true, true); }

	@Override public boolean canStart() { return super.canStart() && beyond(Tuning.GOLEM_SHOOT); }
	@Override public boolean shouldContinue() { return super.canStart() && beyond(Tuning.GOLEM_PUNCH); }

	private boolean beyond(double distance) {
		LivingEntity target = mob.getTarget();
		return target != null && mob.squaredDistanceTo(target) > distance * distance;
	}
}
