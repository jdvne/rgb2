package org.devines.gunner.mixin.client;

import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.devines.gunner.client.GunKey;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/** Lets a {@link GunKey} share its button with a key of vanilla's or another mod's. */
@Mixin(KeyBinding.class)
public abstract class KeyBindingMixin {
	@Shadow @Final private static Map<String, KeyBinding> KEYS_BY_ID;
	@Shadow @Final private static Map<InputUtil.Key, KeyBinding> KEY_TO_BINDINGS;
	@Shadow private InputUtil.Key boundKey;
	@Shadow private int timesPressed;

	@Inject(method = "updateKeysByCode", at = @At("TAIL"))
	private static void gunner$leaveButtons(CallbackInfo ci) {
		KEY_TO_BINDINGS.values().removeIf(k -> k instanceof GunKey);
		for (KeyBinding k : KEYS_BY_ID.values()) if (!(k instanceof GunKey)) KEY_TO_BINDINGS.putIfAbsent(((KeyBindingMixin) (Object) k).boundKey, k);
	}

	@Inject(method = "onKeyPressed", at = @At("HEAD"))
	private static void gunner$press(InputUtil.Key key, CallbackInfo ci) {
		for (GunKey k : GunKey.ALL) if (k.isOn(key)) ((KeyBindingMixin) (Object) k).timesPressed++;
	}

	@Inject(method = "setKeyPressed", at = @At("HEAD"))
	private static void gunner$hold(InputUtil.Key key, boolean pressed, CallbackInfo ci) {
		for (GunKey k : GunKey.ALL) if (k.isOn(key)) k.setPressed(pressed);
	}

	/** The controls screen doesn't call sharing with attack or use a conflict. */
	@Inject(method = "equals(Lnet/minecraft/client/option/KeyBinding;)Z", at = @At("HEAD"), cancellable = true)
	private void gunner$share(KeyBinding other, CallbackInfoReturnable<Boolean> cir) {
		KeyBinding self = (KeyBinding) (Object) this;
		if (self instanceof GunKey != other instanceof GunKey && gunner$mayShare(self instanceof GunKey ? other : self)) cir.setReturnValue(false);
	}

	private static boolean gunner$mayShare(KeyBinding key) { return key.getTranslationKey().equals("key.attack") || key.getTranslationKey().equals("key.use"); }
}
