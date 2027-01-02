package org.devines.paratech.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.block.AbstractBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import org.devines.paratech.heart.IronHearts;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What a running Iron Heart is made of is as hard as bedrock: to picks, pistons, machines and thaumic blasts, which all ask this. */
@Mixin(AbstractBlock.AbstractBlockState.class)
abstract class HeldHardnessMixin {
	@ModifyReturnValue(method = "getHardness", at = @At("RETURN"))
	private float paratech$held(float hardness, BlockView world, BlockPos pos) { return IronHearts.holds(world, pos) ? -1 : hardness; }
}
