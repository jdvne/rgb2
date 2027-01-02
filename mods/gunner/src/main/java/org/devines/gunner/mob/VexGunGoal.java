package org.devines.gunner.mob;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import org.devines.gunner.Gun;
import org.devines.gunner.Tuning;

/** A vex flies about its target, through walls as ever, but only to where it stands free and sees it. From inside a wall it sees nobody, so it doesn't shoot. */
final class VexGunGoal extends GunGoal {
	VexGunGoal(VexEntity vex) { super(vex, () -> true, true); }

	@Override
	public void start() {
		super.start();
		turnIn = 0;
	}

	@Override
	protected void move(LivingEntity target, Gun gun, boolean sees, double far) {
		mob.lookAtEntity(target, 30, 30);
		if (--turnIn > 0) return;
		turnIn = 20 + mob.getRandom().nextInt(20);
		Vec3d spot = spot(target, gun.use.keep());
		if (spot != null) mob.getMoveControl().moveTo(spot.x, spot.y, spot.z, Tuning.VEX_SPEED);
	}

	/** To one side of where it is now, as seen from its target. */
	private Vec3d spot(LivingEntity target, double keep) {
		ServerWorld world = (ServerWorld) mob.getWorld();
		Random random = mob.getRandom();
		Vec3d eye = target.getEyePos();
		double now = Math.atan2(mob.getZ() - target.getZ(), mob.getX() - target.getX());
		for (int i = 0; i < 12; i++) {
			double angle = now + (random.nextDouble() - 0.5) * (1 + i * 0.5), away = keep * (0.6 + 0.4 * random.nextDouble());
			Vec3d p = eye.add(Math.cos(angle) * away, random.nextDouble() * Tuning.VEX_HEIGHT, Math.sin(angle) * away);
			if (!world.isPosLoaded(BlockPos.ofFloored(p)) || !world.isBlockSpaceEmpty(mob, mob.getDimensions(mob.getPose()).getBoxAt(p))) continue;
			if (world.raycast(new RaycastContext(p.add(0, mob.getStandingEyeHeight(), 0), eye, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mob)).getType() == HitResult.Type.MISS) return p;
		}
		return null;
	}
}
