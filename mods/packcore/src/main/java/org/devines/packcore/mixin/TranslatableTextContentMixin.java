package org.devines.packcore.mixin;

import net.minecraft.text.StringVisitable;
import net.minecraft.text.TranslatableTextContent;
import org.devines.packcore.Power;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** An amount of power in a text ({@link Power#asText}) reads in the unit shown here and now, so it isn't cached. */
@Mixin(TranslatableTextContent.class)
abstract class TranslatableTextContentMixin {
	@Shadow @Final private String key;
	@Shadow @Final private Object[] args;
	@Shadow private List<StringVisitable> translations;

	@Inject(method = "updateTranslations", at = @At("HEAD"), cancellable = true)
	private void packcore$power(CallbackInfo ci) {
		String amount = Power.read(key, args);
		if (amount == null) return;
		translations = List.of(StringVisitable.plain(amount));
		ci.cancel();
	}
}
