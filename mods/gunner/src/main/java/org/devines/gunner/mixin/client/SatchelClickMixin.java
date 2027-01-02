package org.devines.gunner.mixin.client;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.devines.gunner.item.SatchelItem;
import org.devines.gunner.net.Net;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A right click on a satchel in your inventory, or on the one you wear, opens it. The creative inventory keeps its clicks to itself, so the server is asked by a packet of ours. */
@Mixin(HandledScreen.class)
public abstract class SatchelClickMixin {
	@Shadow @Final protected ScreenHandler handler;
	@Shadow @Nullable private Slot getSlotAt(double x, double y) { throw new AssertionError(); }

	@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
	private void gunner$open(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
		if (button != 1 || !handler.getCursorStack().isEmpty()) return;
		Slot slot = getSlotAt(x, y);
		if (slot == null || !SatchelItem.is(slot.getStack()) || !slot.canTakeItems(MinecraftClient.getInstance().player)) return;
		PlayerInventory mine = MinecraftClient.getInstance().player.getInventory();
		for (int i = 0; i < mine.size(); i++) if (mine.getStack(i) == slot.getStack()) {
			if (ClientPlayNetworking.canSend(Net.OpenSatchel.ID)) ClientPlayNetworking.send(new Net.OpenSatchel(i));
			cir.setReturnValue(true);
			return;
		}
	}
}
