package org.devines.gunner.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.devines.gunner.Gunner;
import org.devines.gunner.client.KeyDefaults;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(KeyBinding.class)
public abstract class KeyDefaultsMixin {
	@ModifyArg(method = "<init>(Ljava/lang/String;Lnet/minecraft/client/util/InputUtil$Type;ILjava/lang/String;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/InputUtil$Type;createFromCode(I)Lnet/minecraft/client/util/InputUtil$Key;"))
	private int gunner$startElsewhere(int code, @Local(argsOnly = true, ordinal = 0) String name, @Local(argsOnly = true) InputUtil.Type type) {
		return type == InputUtil.Type.KEYSYM && Gunner.enabled() ? KeyDefaults.of(name, code) : code;
	}
}
