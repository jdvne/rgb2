package org.devines.cheloniculture.automation;

import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.TurtleHooks;

import java.util.EnumSet;

/**
 * Releasable turtles that notice an open tide gate head for it and go through. Close in, they stop pathfinding and swim
 * or walk straight at it; touching (or standing right under) an opening block lets them go. Turtles step up a whole block
 * (vanilla gives them a step height of 1), so they climb onto a gate's bottom row, which stands on the ground.
 */
public final class SeekTidePortalGoal extends Goal {
	private static final int GIVE_UP = 1200;
	private final TurtleEntity t;
	private BlockPos target;
	private int ticks;

	public SeekTidePortalGoal(TurtleEntity t) {
		this.t = t;
		setControls(EnumSet.of(Control.MOVE, Control.LOOK));
	}

	private boolean wants() { return !t.isInLove() && TurtleHooks.isReleasable(t); }

	@Override
	public boolean canStart() {
		if (!(t.getWorld() instanceof ServerWorld world) || (t.age + t.getId()) % 20 != 0 || !wants()) return false;
		target = TidePortal.nearest(world, t.getBlockPos());
		return target != null;
	}

	@Override
	public boolean shouldContinue() {
		return target != null && ticks < GIVE_UP && wants() && t.getWorld().getBlockState(target).isOf(ModAutomation.TIDE_PORTAL);
	}

	@Override public boolean shouldRunEveryTick() { return true; }

	@Override
	public void start() {
		ticks = 0;
		moveTo(2.0);
	}

	@Override
	public void stop() {
		target = null;
		t.getNavigation().stop();
	}

	/**
	 * Path to the bottom row of the opening. Vanilla's turtle move control only moves while the navigation has a path, so
	 * this never stops the navigation to steer by hand (that is what left turtles parked a few blocks short).
	 */
	private void moveTo(double speed) {
		Vec3d c = Vec3d.ofBottomCenter(aim());
		t.getNavigation().startMovingTo(c.x, c.y, c.z, speed);
	}

	/** The bottom row of the opening under the target. */
	private BlockPos aim() {
		BlockPos aim = target;
		while (t.getWorld().getBlockState(aim.down()).isOf(ModAutomation.TIDE_PORTAL)) aim = aim.down();
		return aim;
	}

	@Override
	public void tick() {
		ticks++;
		Vec3d c = Vec3d.ofCenter(target);
		t.getLookControl().lookAt(c.x, c.y, c.z);
		if (t.getWorld() instanceof ServerWorld world) {
			Box reach = t.getBoundingBox().expand(0.45, 0.9, 0.45);
			for (BlockPos p : BlockPos.iterate(BlockPos.ofFloored(reach.minX, reach.minY, reach.minZ), BlockPos.ofFloored(reach.maxX, reach.maxY, reach.maxZ))) {
				if (world.getBlockState(p).isOf(ModAutomation.TIDE_PORTAL) && TidePortal.enter(world, t, p.toImmutable())) return;
			}
		}
		if (ticks % 20 == 0 || t.getNavigation().isIdle()) moveTo(2.0);
		// the last steps: paths tend to end on the node in front of the gate, so steer straight in by hand
		Vec3d in = Vec3d.ofBottomCenter(aim()).subtract(t.getPos()).multiply(1, 0, 1);
		if (in.lengthSquared() < 2.5 * 2.5 && in.lengthSquared() > 1e-4) {
			Vec3d push = in.normalize().multiply(0.06);
			t.addVelocity(push.x, 0, push.z);
			t.setYaw((float) (Math.toDegrees(Math.atan2(in.z, in.x)) - 90));
		}
	}
}
