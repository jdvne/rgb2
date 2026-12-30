package org.devines.paratech.mob;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.Tuning;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The one in the blurry photographs. It strolls about until a player sees it or comes near; from then on it does nothing but run,
 * as fast through water as on land, until it is far enough away to be gone. It is never saved with its chunk.
 *
 * <p>It runs by setting its own velocity, with no pathfinding: every few ticks it looks a few blocks along some headings, and takes the
 * clearest one that leads away. Over its depth it lies flat and swims, with a lower box ({@link EntityPose#SWIMMING}); where it can stand it wades.
 */
public class Fastfoot extends PathAwareEntity {
	/** Turns from straight away it considers, in degrees, the smallest first. */
	private static final int[] TURNS = {0, 20, -20, 40, -40, 60, -60, 85, -85, 120, -120};
	/** Blocks it looks ahead, and how far down it is happy to jump. */
	private static final int LOOK = 8, DROP = 8;
	/** Its box as it swims, and how deep its underside then is: the back awash, the eyes out. */
	private static final EntityDimensions SWIMMING = EntityDimensions.changing(1, 1).withEyeHeight(0.85f);
	public static final double DRAFT = 0.75;
	/** How far it has lain down to swim, 0 to 1: for the client's model. */
	private float lean, lastLean;
	private boolean fleeing;
	/** Radians: 0 runs toward +x. */
	private double heading;

	public Fastfoot(EntityType<? extends Fastfoot> type, World world) { super(type, world); }

	static DefaultAttributeContainer.Builder attributes() {
		return MobEntity.createMobAttributes().add(EntityAttributes.MAX_HEALTH, Tuning.FASTFOOT_HEALTH).add(EntityAttributes.MOVEMENT_SPEED, 0.25)
			.add(EntityAttributes.STEP_HEIGHT, 1.1).add(EntityAttributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	protected void initGoals() {
		goalSelector.add(0, new SwimGoal(this));
		goalSelector.add(1, new WanderAroundFarGoal(this, 0.8));
		goalSelector.add(2, new LookAroundGoal(this));
	}

	public boolean isFleeing() { return fleeing; }

	/** Who can scare it. */
	protected List<? extends PlayerEntity> players() { return getWorld().getPlayers(); }

	/** Whether the world goes on there: past the chunks where things move it would hang frozen in view, or load more. */
	protected boolean goesOn(BlockPos pos) { return getWorld() instanceof ServerWorld w && w.shouldTickEntity(pos); }

	@Nullable
	private PlayerEntity nearest() {
		PlayerEntity best = null;
		for (PlayerEntity p : players()) if (!p.isSpectator() && (best == null || squaredDistanceTo(p) < squaredDistanceTo(best))) best = p;
		return best;
	}

	/** On the player's screen, near enough, with nothing in between. The ray comes last: it is the only costly part. */
	private boolean seenBy(PlayerEntity player) {
		if (player.isSpectator()) return false;
		Vec3d to = getEyePos().subtract(player.getEyePos());
		return to.lengthSquared() < Tuning.FASTFOOT_SIGHT * Tuning.FASTFOOT_SIGHT && to.normalize().dotProduct(player.getRotationVec(1)) > Tuning.FASTFOOT_VIEW && player.canSee(this);
	}

	public boolean isSeen() { return players().stream().anyMatch(this::seenBy); }

	/** In water too deep to stand in: two blocks or more. */
	private boolean outOfDepth() {
		BlockPos feet = getBlockPos();
		return isTouchingWater() && water(feet) && (water(feet.down()) || water(feet.up()));
	}

	private boolean water(BlockPos pos) { return getWorld().getFluidState(pos).isIn(FluidTags.WATER); }

	public boolean swims() { return getPose() == EntityPose.SWIMMING; }

	public float lean(float tickDelta) { return MathHelper.lerp(tickDelta, lastLean, lean); }

	@Override
	protected EntityDimensions getBaseDimensions(EntityPose pose) { return pose == EntityPose.SWIMMING ? SWIMMING : super.getBaseDimensions(pose); }

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) {
			lastLean = lean;
			lean = MathHelper.clamp(lean + (swims() ? 0.25f : -0.25f), 0, 1);
			if (swims() && getX() != prevX) for (int i = 0; i < 4; i++) getWorld().addParticle(ParticleTypes.SPLASH, getParticleX(1), getY() + DRAFT + 0.1, getParticleZ(1), 0, 0, 0);
		} else if (outOfDepth()) setPose(EntityPose.SWIMMING);
		else if (swims() && getWorld().isSpaceEmpty(this, super.getBaseDimensions(EntityPose.STANDING).getBoxAt(getPos()).contract(1e-6))) setPose(EntityPose.STANDING);
	}

	/** Upward speed in water: over an edge, toward the surface or down from on top of it, or to the bottom where it is shallow. */
	private double buoyancy() {
		return horizontalCollision ? 0.5 : outOfDepth() ? MathHelper.clamp((getFluidHeight(FluidTags.WATER) - DRAFT) * 0.5, -0.4, 0.3) : -0.2;
	}

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		if (!fleeing && outOfDepth()) setVelocity(getVelocity().x, buoyancy(), getVelocity().z);
		PlayerEntity near = nearest();
		if (near == null) return;
		if (!fleeing && (squaredDistanceTo(near) <= Tuning.FASTFOOT_NEAR * Tuning.FASTFOOT_NEAR || (age + getId()) % Tuning.FASTFOOT_LOOK_INTERVAL == 0 && isSeen())) startle(near);
		if (fleeing) run(near);
	}

	private void startle(Entity from) {
		fleeing = true;
		goalSelector.clear(g -> true);
		getNavigation().stop();
		setSprinting(true);
		heading = away(from);
		if (from instanceof PlayerEntity) PackCore.signal("paratech:fastfoot_fled");
	}

	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		boolean hurt = super.damage(world, source, amount);
		if (hurt && !fleeing && isAlive() && source.getAttacker() != null) startle(source.getAttacker());
		return hurt;
	}

	private double away(Entity from) { return Math.atan2(getZ() - from.getZ(), getX() - from.getX()); }

	private void run(PlayerEntity from) {
		if (horizontalCollision || age % 4 == 0) steer(away(from));
		double x = Math.cos(heading) * Tuning.FASTFOOT_SPEED, z = Math.sin(heading) * Tuning.FASTFOOT_SPEED, y = getVelocity().y;
		if (!goesOn(BlockPos.ofFloored(getX() + 2 * x, getY(), getZ() + 2 * z))) { discard(); return; }
		if (isTouchingWater()) y = buoyancy();
		else if (isOnGround() && horizontalCollision) y = 0.6;
		sidewaysSpeed = forwardSpeed = 0;
		setVelocity(x, y, z);
		float yaw = (float) (MathHelper.atan2(z, x) * MathHelper.DEGREES_PER_RADIAN) - 90;
		setYaw(yaw);
		setBodyYaw(yaw);
		setHeadYaw(yaw);
	}

	private void steer(double away) {
		double best = Double.NEGATIVE_INFINITY;
		for (int turn : TURNS) {
			double angle = away + Math.toRadians(turn);
			// a clear block ahead is worth a turn of 25 degrees; keeping on as it was breaks ties
			double score = clear(angle) - Math.abs(turn) / 25.0 + Math.cos(angle - heading) * 0.5;
			if (score > best) { best = score; heading = angle; }
			if (turn == 0 && clear(angle) == LOOK) return;
		}
	}

	/** Blocks it could run that way, up single steps and down small drops; as far as it looks where nothing is loaded. */
	private int clear(double angle) {
		BlockPos.Mutable p = new BlockPos.Mutable();
		int y = getBlockY();
		for (int i = 1; i <= LOOK; i++) {
			p.set(getX() + Math.cos(angle) * i, y, getZ() + Math.sin(angle) * i);
			if (!getWorld().isPosLoaded(p)) return LOOK;
			if (!fits(p)) {
				p.setY(++y);
				if (!fits(p)) return i - 1;
			}
			int fall = 0;
			while (open(p.setY(y - 1)) && getWorld().getFluidState(p).isEmpty()) {
				y--;
				if (++fall > DROP) return i - 1;
			}
		}
		return LOOK;
	}

	private boolean fits(BlockPos feet) { return open(feet) && open(feet.up()) && open(feet.up(2)); }

	private boolean open(BlockPos pos) {
		BlockState state = getWorld().getBlockState(pos);
		return state.getCollisionShape(getWorld(), pos).isEmpty() && !state.getFluidState().isIn(FluidTags.LAVA);
	}

	/** Gone once every player is far away, seen or not. */
	@Override
	public void checkDespawn() {
		PlayerEntity near = nearest();
		if (near != null && squaredDistanceTo(near) > Tuning.FASTFOOT_GONE * Tuning.FASTFOOT_GONE) discard();
	}

	@Override protected int computeFallDamage(float distance, float multiplier) { return 0; }
	@Override protected boolean canStartRiding(Entity entity) { return false; }
	@Override public boolean canBeLeashed() { return false; }
}
