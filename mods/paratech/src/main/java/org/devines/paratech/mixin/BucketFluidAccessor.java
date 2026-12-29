package org.devines.paratech.mixin;

import net.minecraft.fluid.Fluid;
import net.minecraft.item.BucketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What a bucket holds, which the Placing Machine asks before it pours. */
@Mixin(BucketItem.class)
public interface BucketFluidAccessor {
	@Accessor("fluid") Fluid paratech$fluid();
}
