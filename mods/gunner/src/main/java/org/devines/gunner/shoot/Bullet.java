package org.devines.gunner.shoot;

import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ProjectileDeflection;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.boss.dragon.phase.AbstractSittingPhase;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.projectile.PersistentProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;
import org.devines.gunner.Enchants;
import org.devines.gunner.ModItems;
import org.devines.gunner.mixin.ShulkerClosedInvoker;
import org.jetbrains.annotations.Nullable;

/**
 * What hits, as far as the game asks. Nothing ever flies: bullets land at once ({@link Shooting}). But vanilla tells arrows from blows by the entity that hit (a wither
 * below half health, a perched dragon, a closed shulker), so a shot has one of these, which is never spawned, to answer as an arrow would.
 */
public final class Bullet extends PersistentProjectileEntity {
	@Nullable private final ItemStack gun;
	private final int piercing;

	/** For the registry. */
	public Bullet(EntityType<? extends Bullet> type, World world) {
		super(type, world);
		gun = null;
		piercing = 0;
	}

	Bullet(ServerWorld world, LivingEntity shooter, ItemStack gun) {
		super(ModItems.BULLET, world);
		this.gun = gun;
		piercing = Enchants.level(gun, Enchantments.PIERCING);
		setOwner(shooter);
		setPosition(shooter.getEyePos());
	}

	@Override protected ItemStack getDefaultItemStack() { return new ItemStack(ModItems.LEAD_BULLETS); }
	@Override public ItemStack getWeaponStack() { return gun; }
	/** As an arrow's, it goes through shields. */
	@Override public byte getPierceLevel() { return (byte) piercing; }
	/** No pot or chorus flower: bullets break nothing. */
	@Override public boolean canBreakBlocks(ServerWorld world) { return false; }

	/** It is elsewhere before a bullet lands, which flies on. */
	static boolean dodges(Entity e) { return e instanceof EndermanEntity; }

	/** Arrows drop off it as it is now, and so do bullets, which end there. */
	boolean bouncesOff(Entity e) {
		return e.getProjectileDeflection(this) != ProjectileDeflection.NONE || switch (e) {
			case WitherEntity w -> w.shouldRenderOverlay() || w.getInvulnerableTimer() > 0;
			case ShulkerEntity s -> ((ShulkerClosedInvoker) s).gunner$isClosed();
			case EnderDragonPart p -> p.owner.getPhaseManager().getCurrent() instanceof AbstractSittingPhase;
			default -> false;
		};
	}

	/** What is heard of that: a breeze's own sound, or a clink. */
	void bounce(ServerWorld world, Entity off) {
		ProjectileDeflection d = off.getProjectileDeflection(this);
		if (d != ProjectileDeflection.NONE) d.deflect(this, off, world.getRandom());
		else world.playSound(null, off.getX(), off.getBodyY(0.5), off.getZ(), SoundEvents.ITEM_SHIELD_BLOCK, off.getSoundCategory(), 0.6f, 1.6f);
	}
}
