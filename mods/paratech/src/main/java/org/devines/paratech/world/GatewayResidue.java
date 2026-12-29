package org.devines.paratech.world;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.devines.paratech.Rf;

/**
 * What a gateway leaves where it puts someone: unseen, gone after {@link Rf#RESIDUE_TICKS}. Nothing can
 * touch it ({@link #canHit} stays false) but the data tool, which does its own aiming and gets T2 Spatial data from it.
 */
public class GatewayResidue extends Entity {
	private int left = Rf.RESIDUE_TICKS;

	public GatewayResidue(EntityType<? extends GatewayResidue> type, World world) {
		super(type, world);
		noClip = true;
		setNoGravity(true);
	}

	@Override
	public void tick() {
		super.tick();
		if (!getWorld().isClient && --left <= 0) discard();
	}

	@Override protected void initDataTracker(DataTracker.Builder builder) {}
	@Override public boolean isAttackable() { return false; }
	@Override public boolean damage(ServerWorld world, DamageSource source, float amount) { return false; }
	@Override protected void readCustomDataFromNbt(NbtCompound nbt) { if (nbt.contains("Left")) left = nbt.getInt("Left"); }
	@Override protected void writeCustomDataToNbt(NbtCompound nbt) { nbt.putInt("Left", left); }
}
