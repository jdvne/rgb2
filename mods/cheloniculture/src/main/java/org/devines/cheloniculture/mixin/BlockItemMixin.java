package org.devines.cheloniculture.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.cheloniculture.TurtleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A nest egg placed on sand records its parents as the egg block's clutch, so it hatches like a laid one. */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
	@Inject(method = "postPlacement", at = @At("HEAD"))
	private void chelo$nestEgg(BlockPos pos, World world, PlayerEntity player, ItemStack stack, BlockState state, CallbackInfoReturnable<Boolean> cir) {
		if (world instanceof ServerWorld sw && state.isOf(Blocks.TURTLE_EGG)) TurtleHooks.onEggPlaced(sw, pos, stack);
	}
}
