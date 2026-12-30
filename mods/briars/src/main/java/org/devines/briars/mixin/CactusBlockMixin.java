package org.devines.briars.mixin;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CactusBlock;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.briars.CactusThorns;
import org.devines.packcore.PackCore;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A cactus can lose its thorns: see {@link CactusThorns}. The property and the regrowing stay on when the mod is soft-disabled. */
@Mixin(CactusBlock.class)
public abstract class CactusBlockMixin extends Block {
	private CactusBlockMixin(AbstractBlock.Settings settings) { super(settings); }

	@Inject(method = "appendProperties", at = @At("TAIL"))
	private void briars$thorns(StateManager.Builder<Block, BlockState> builder, CallbackInfo ci) { builder.add(CactusThorns.THORNS); }

	@Inject(method = "<init>", at = @At("TAIL"))
	private void briars$thornsByDefault(AbstractBlock.Settings settings, CallbackInfo ci) { setDefaultState(getDefaultState().with(CactusThorns.THORNS, true)); }

	/** At every return: vanilla leaves early for a cactus that has something over it or is full grown. */
	@Inject(method = "randomTick", at = @At("RETURN"))
	private void briars$regrow(BlockState state, ServerWorld world, BlockPos pos, Random random, CallbackInfo ci) { CactusThorns.regrow(world, pos, state); }

	@Inject(method = "onEntityCollision", at = @At("HEAD"), cancellable = true)
	private void briars$harmless(BlockState state, World world, BlockPos pos, Entity entity, CallbackInfo ci) {
		if (!state.get(CactusThorns.THORNS) && PackCore.isEnabled("briars")) ci.cancel();
	}
}
