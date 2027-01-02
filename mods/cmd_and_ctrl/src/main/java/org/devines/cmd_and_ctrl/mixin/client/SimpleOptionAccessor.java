package org.devines.cmd_and_ctrl.mixin.client;

import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SimpleOption.class)
public interface SimpleOptionAccessor {
	/** Sets the value past its validation: the GUI scale's cuts a value down to what fits the window of the moment. */
	@Accessor("value")
	void cmdctrl$setValue(Object value);
}
