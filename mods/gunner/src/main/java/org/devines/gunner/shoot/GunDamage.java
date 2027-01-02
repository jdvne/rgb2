package org.devines.gunner.shoot;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.ModData;

/** A bullet's damage: an arrow's, to the game ({@link Bullet}). It knows the gun, which may be the one in the left hand: enchantments (Shattering) are read off it. */
public final class GunDamage extends DamageSource {
	private final ItemStack gun;
	public final boolean headshot;

	GunDamage(ServerWorld world, LivingEntity shooter, Bullet bullet, ItemStack gun, boolean headshot) {
		super(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(ModData.BULLET), bullet, shooter);
		this.gun = gun;
		this.headshot = headshot;
	}

	@Override public ItemStack getWeaponStack() { return gun; }

	/** Shields look at where a blow comes from. */
	@Override public Vec3d getPosition() { return getAttacker().getEyePos(); }

	@Override
	public Text getDeathMessage(LivingEntity killed) {
		return headshot ? Text.translatable("death.attack.gunner.headshot", killed.getDisplayName(), getAttacker().getDisplayName()) : super.getDeathMessage(killed);
	}
}
