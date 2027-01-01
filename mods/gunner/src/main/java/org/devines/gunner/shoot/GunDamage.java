package org.devines.gunner.shoot;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import org.devines.gunner.ModData;

/** A bullet's damage. It knows the gun, which may be the one in the left hand: enchantments (Shattering) are read off it. */
public final class GunDamage extends DamageSource {
	private final ItemStack gun;
	public final boolean headshot;

	GunDamage(ServerWorld world, LivingEntity shooter, ItemStack gun, boolean headshot) {
		super(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(ModData.BULLET), shooter);
		this.gun = gun;
		this.headshot = headshot;
	}

	@Override public ItemStack getWeaponStack() { return gun; }

	@Override
	public Text getDeathMessage(LivingEntity killed) {
		return headshot ? Text.translatable("death.attack.gunner.headshot", killed.getDisplayName(), getAttacker().getDisplayName()) : super.getDeathMessage(killed);
	}
}
