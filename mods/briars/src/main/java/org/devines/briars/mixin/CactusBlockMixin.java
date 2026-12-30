package org.devines.briars.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CactusBlock;
import org.devines.briars.block.DethornedCactusBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Where a cactus looks for cactus below it, to stand on or to see how tall it is, a {@link DethornedCactusBlock} is one too. */
@Mixin(CactusBlock.class)
public abstract class CactusBlockMixin {
	@WrapOperation(method = {"canPlaceAt", "randomTick"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/block/BlockState;isOf(Lnet/minecraft/block/Block;)Z"))
	private boolean briars$dethornedToo(BlockState below, Block cactus, Operation<Boolean> original) {
		return original.call(below, cactus) || below.getBlock() instanceof DethornedCactusBlock;
	}
}
