package org.devines.gunner.item;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.explosion.Explosion;
import net.minecraft.world.explosion.ExplosionBehavior;
import org.devines.gunner.ModData;
import org.devines.gunner.ModItems;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;

/**
 * A thrown grenade. An impact grenade goes off at whatever it hits; a frag bounces and rolls until its fuse is out. The blast hurts only what is alive:
 * no block, painting, item frame, armor stand or item on the ground is harmed.
 */
public class GrenadeEntity extends ThrownItemEntity {
	private int fuse = Tuning.FRAG_FUSE;

	public GrenadeEntity(EntityType<? extends GrenadeEntity> type, World world) { super(type, world); }

	public GrenadeEntity(World world, LivingEntity owner, ItemStack stack) { super(ModItems.GRENADE, owner, world, stack); }

	public GrenadeEntity(World world, double x, double y, double z, ItemStack stack) { super(ModItems.GRENADE, x, y, z, world, stack); }

	@Override protected Item getDefaultItem() { return ModItems.FRAG_GRENADE; }

	public boolean isImpact() { return getStack().isOf(ModItems.IMPACT_GRENADE); }

	@Override
	public void tick() {
		if (isImpact()) { super.tick(); return; }
		baseTick();
		Vec3d before = getVelocity().multiply(isTouchingWater() ? 0.8 : 0.99).subtract(0, getFinalGravity(), 0);
		setVelocity(before);
		move(MovementType.SELF, before);
		boolean x = Math.abs(getVelocity().x - before.x) > 1e-6, y = verticalCollision, z = Math.abs(getVelocity().z - before.z) > 1e-6;
		if (x || y || z) {
			double rub = y ? 0.7 : 1, up = Math.abs(before.y) > 0.12 ? -before.y * Tuning.BOUNCE : 0;
			setVelocity(x ? -before.x * Tuning.BOUNCE : before.x * rub, y ? up : before.y, z ? -before.z * Tuning.BOUNCE : before.z * rub);
			if (!getWorld().isClient && before.length() > 0.25) playSound(ModSounds.BOUNCE.value(), 0.6f, 0.9f + random.nextFloat() * 0.3f);
		}
		if (getWorld() instanceof ServerWorld world) {
			velocityDirty = true;
			if (--fuse <= 0) explode(world);
		} else if (age % 3 == 0) getWorld().addParticle(ParticleTypes.SMOKE, getX(), getY() + 0.25, getZ(), 0, 0.02, 0);
	}

	@Override
	protected void onCollision(HitResult hit) {
		super.onCollision(hit);
		if (getWorld() instanceof ServerWorld world && isImpact()) explode(world);
	}

	private void explode(ServerWorld world) {
		boolean impact = isImpact();
		float radius = impact ? Tuning.IMPACT_RADIUS : Tuning.FRAG_RADIUS;
		var type = world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(ModData.GRENADE);
		discard();
		world.createExplosion(this, new DamageSource(type, this, getOwner()), new Blast(radius, impact ? Tuning.IMPACT_DAMAGE : Tuning.FRAG_DAMAGE), getX(), getBodyY(0.5), getZ(),
			radius / 2, false, World.ExplosionSourceType.NONE, ParticleTypes.EXPLOSION, impact ? ParticleTypes.EXPLOSION : ParticleTypes.EXPLOSION_EMITTER, SoundEvents.ENTITY_GENERIC_EXPLODE);
		world.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), impact ? 2 : 6, radius / 5, radius / 8, radius / 5, 0);
		world.spawnParticles(ParticleTypes.LARGE_SMOKE, getX(), getY(), getZ(), impact ? 10 : 25, radius / 5, radius / 8, radius / 5, 0.03);
		if (!impact) world.playSound(null, getX(), getY(), getZ(), ModSounds.DISTANT_HEAVY, SoundCategory.PLAYERS, 4, 0.8f);
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putInt("fuse", fuse);
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		if (nbt.contains("fuse")) fuse = nbt.getInt("fuse");
	}

	/** Damage falls evenly from the middle to the edge, less whatever stands between. */
	private static final class Blast extends ExplosionBehavior {
		private final float radius, damage;

		Blast(float radius, float damage) {
			this.radius = radius;
			this.damage = damage;
		}

		@Override public boolean canDestroyBlock(Explosion explosion, BlockView world, BlockPos pos, BlockState state, float power) { return false; }

		@Override public boolean shouldDamage(Explosion explosion, Entity entity) { return entity instanceof LivingEntity && !(entity instanceof ArmorStandEntity); }

		@Override public float getKnockbackModifier(Entity entity) { return entity instanceof LivingEntity ? Tuning.GRENADE_KNOCKBACK : 0; }

		@Override
		public float calculateDamage(Explosion explosion, Entity entity, float exposure) {
			return (float) (damage * exposure * Math.max(0, 1 - Math.sqrt(entity.getBoundingBox().squaredMagnitude(explosion.getPosition())) / radius));
		}
	}
}
