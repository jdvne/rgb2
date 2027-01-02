package org.devines.paratech.heart;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.paratech.machine.DamageMachineBlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What one hits when one hits a running Iron Heart. A mob so that whatever hurts mobs hurts it, the Damage Machine included; but it has no mind, never moves, and passes every blow on
 * to its {@link IronHeartCoreBlockEntity core}. It is never saved: the core makes one when it has none, and one that no core knows is gone in a tick.
 */
public class TheHeart extends MobEntity {
	/** Blocks each way: the structure, and a sixteenth on every side. */
	public static final float SIZE = 5.125f;

	public TheHeart(EntityType<? extends TheHeart> type, World world) {
		super(type, world);
		intersectionChecked = false; // blocks can be placed right beside it
		noClip = true;
		setNoGravity(true);
		setSilent(true);
		setPersistent();
	}

	/** Where it belongs, round this core. */
	static Vec3d home(BlockPos core) { return new Vec3d(core.getX() + 0.5, core.getY() + 0.5 - SIZE / 2, core.getZ() + 0.5); }

	@Nullable
	private IronHeartCoreBlockEntity core() { return getWorld().getBlockEntity(BlockPos.ofFloored(getX(), getY() + SIZE / 2, getZ())) instanceof IronHeartCoreBlockEntity core && core.active() && core.heart() == this ? core : null; }

	/** None of what a creature does: no falling, burning, drowning, portals or thinking. */
	@Override
	public void tick() {
		if (hurtTime > 0) hurtTime--;
		if (timeUntilRegen > 0) timeUntilRegen--;
		if (!getWorld().isClient && core() == null) discard();
	}

	// ---- being hurt -----------------------------------------------------------------------------------------------------

	/** Blows count: from someone or something, an explosion, a Damage Machine. Fire, cactus, drowning and the like don't, or it would give iron for nothing. */
	public static boolean counts(DamageSource source) { return source.getAttacker() != null || source.getSource() != null || source.isIn(DamageTypeTags.IS_EXPLOSION) || source.isOf(DamageMachineBlockEntity.DAMAGE); }

	@Override public boolean isInvulnerableTo(ServerWorld world, DamageSource source) { return isRemoved() || !counts(source); }

	/** After vanilla's wait between blows. Its health stays full. */
	@Override
	protected void applyDamage(ServerWorld world, DamageSource source, float amount) {
		IronHeartCoreBlockEntity core = core();
		if (core != null && amount > 0) core.hurt(world, source, amount);
	}

	/** {@code /kill} too. */
	@Override public void kill(ServerWorld world) {}
	/** What mobs ask before they make someone their target, withers and wardens included: they would be at it forever. Hurting it doesn't ask. */
	@Override public boolean isInvulnerable() { return true; }
	@Override public boolean canHaveStatusEffect(StatusEffectInstance effect) { return false; }
	@Override public boolean isAffectedBySplashPotions() { return false; }
	@Override protected SoundEvent getHurtSound(DamageSource source) { return null; }
	@Override protected SoundEvent getDeathSound() { return null; }

	// ---- staying put -----------------------------------------------------------------------------------------------------

	@Override public void move(MovementType type, Vec3d movement) {}
	@Override public void takeKnockback(double strength, double x, double z) {}
	@Override public void addVelocity(double x, double y, double z) {}
	@Override public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int steps) { setPosition(x, y, z); }
	@Override public boolean isPushable() { return false; }
	@Override public void pushAwayFrom(Entity entity) {}
	@Override protected void pushAway(Entity entity) {}
	@Override public boolean startRiding(Entity entity, boolean force) { return false; }
	@Override protected boolean canAddPassenger(Entity passenger) { return false; }
	@Override public boolean canBeLeashed() { return false; }
	@Override public boolean canUsePortals(boolean allowVehicles) { return false; }
	@Override public boolean isInsideWall() { return false; }
	@Override public boolean canPickUpLoot() { return false; }
	@Override public void checkDespawn() {}
	@Override public boolean cannotDespawn() { return true; }
	@Override public boolean canTarget(LivingEntity target) { return false; }
}
