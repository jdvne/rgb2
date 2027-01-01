package org.devines.paratech.thaumaturgy;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;

/**
 * What is left in the middle of a thaumic blast, for an hour of game time to the tick, whether or not anyone keeps its chunk loaded. Nothing can touch it but the data tool
 * (T3 Thaumaturgy). Whoever looks at it gets the Blind Spot cognitohazard, by the rules for glyphs: {@link org.devines.paratech.memetic.GlyphBlock#seenBy}.
 */
public class OrangeMote extends Entity {
	/** The world's time when it goes. */
	private long until;

	public OrangeMote(EntityType<? extends OrangeMote> type, World world) {
		super(type, world);
		noClip = true;
		setNoGravity(true);
		until = world.getTime() + Tuning.MOTE_TICKS;
	}

	public static OrangeMote spawn(ServerWorld world, BlockPos at) {
		OrangeMote mote = new OrangeMote(ModBlocks.ORANGE_MOTE, world);
		mote.setPosition(at.getX() + 0.5, at.getY() + 0.5 - mote.getHeight() / 2, at.getZ() + 0.5);
		world.spawnEntity(mote);
		Motes.add(world, mote.getUuid(), at, mote.until);
		return mote;
	}

	/** Ticks it has left. Only the server knows. */
	public long left() { return until - getWorld().getTime(); }

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) {
			if (random.nextInt(3) == 0) getWorld().addParticle(ParticleTypes.SMALL_FLAME, getParticleX(1), getRandomBodyY(), getParticleZ(1), 0, 0.01, 0);
		} else if (left() <= 0) discard();
		else Motes.add((ServerWorld) getWorld(), getUuid(), getBlockPos(), until);
	}

	/** Its clouds begin to fade, whatever ended it. */
	@Override
	public void remove(RemovalReason reason) {
		if (reason.shouldDestroy() && getWorld() instanceof ServerWorld world) Motes.remove(world, getUuid());
		super.remove(reason);
	}

	/** From anywhere in the crater. */
	@Override public boolean shouldRender(double distance) { return distance < 128 * 128; }
	@Override protected void initDataTracker(DataTracker.Builder builder) {}
	@Override public boolean isAttackable() { return false; }
	@Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
	@Override protected void readCustomDataFromNbt(NbtCompound nbt) { if (nbt.contains("Until")) until = nbt.getLong("Until"); }
	@Override protected void writeCustomDataToNbt(NbtCompound nbt) { nbt.putLong("Until", until); }
}
