package org.devines.briars.mixin;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import org.devines.briars.CrownOfThorns;
import org.devines.packcore.PackCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/** Where vanilla lets a victim's Thorns strike back, the crown of thorns does too. */
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
	@Inject(method = "onTargetDamaged(Lnet/minecraft/server/world/ServerWorld;Lnet/minecraft/entity/Entity;Lnet/minecraft/entity/damage/DamageSource;Lnet/minecraft/item/ItemStack;Ljava/util/function/Consumer;)V",
		at = @At("TAIL"))
	private static void briars$crown(ServerWorld world, Entity target, DamageSource source, ItemStack weapon, Consumer<Item> breakCallback, CallbackInfo ci) {
		if (PackCore.isEnabled("briars")) CrownOfThorns.strikeBack(world, target, source);
	}
}
