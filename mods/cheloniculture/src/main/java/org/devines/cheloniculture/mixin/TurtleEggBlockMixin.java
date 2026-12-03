package org.devines.cheloniculture.mixin;

import net.minecraft.block.BlockState;
import net.minecraft.block.TurtleEggBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.cheloniculture.TurtleHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Egg blocks hatch faster or slower with their parents' growth genes, like clutches in an incubator. */
@Mixin(TurtleEggBlock.class)
public abstract class TurtleEggBlockMixin {
	@Shadow private boolean shouldHatchProgress(World world) { throw new AssertionError(); }

	@Redirect(method = "randomTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/block/TurtleEggBlock;shouldHatchProgress(Lnet/minecraft/world/World;)Z"))
	private boolean chelo$pace(TurtleEggBlock block, World world, BlockState state, ServerWorld serverWorld, BlockPos pos, Random random) {
		double factor = TurtleHooks.eggTimeFactor(serverWorld, pos);
		boolean progress = shouldHatchProgress(world);
		// quicker eggs get extra chances, slower ones lose some of theirs
		for (double extra = 1 / factor - 1; extra > 0 && !progress; extra--) {
			if (random.nextDouble() < extra) progress = shouldHatchProgress(world);
		}
		return progress && (factor <= 1 || random.nextDouble() < 1 / factor);
	}
}
