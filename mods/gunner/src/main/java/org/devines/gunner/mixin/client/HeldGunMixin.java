package org.devines.gunner.mixin.client;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.devines.gunner.Gun;
import org.devines.gunner.client.GunHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public abstract class HeldGunMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
	private void gunner$move(AbstractClientPlayerEntity player, float delta, float pitch, Hand hand, float swing, ItemStack item, float equip, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
		matrices.push();
		if (Gun.of(item) != null) GunHand.move(matrices, Gun.of(item), hand, delta);
	}

	@Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
	private void gunner$moveBack(AbstractClientPlayerEntity player, float delta, float pitch, Hand hand, float swing, ItemStack item, float equip, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
		matrices.pop();
	}
}
