package org.devines.gunner.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.option.SimpleOption;
import org.devines.gunner.Gunner;
import org.devines.gunner.client.MoveOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Arrays;

/** Crawl (toggle or hold) and Dash (on or off) in Options, Controls. */
@Mixin(ControlsOptionsScreen.class)
public abstract class MoveOptionsMixin {
	@ModifyReturnValue(method = "getOptions", at = @At("RETURN"))
	private static SimpleOption<?>[] gunner$add(SimpleOption<?>[] options) {
		if (!Gunner.enabled()) return options;
		SimpleOption<?>[] more = Arrays.copyOf(options, options.length + 2);
		more[options.length] = MoveOptions.CRAWL_TOGGLES;
		more[options.length + 1] = MoveOptions.DASHES;
		return more;
	}
}
