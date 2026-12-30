package org.devines.cheloniculture.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.devines.cheloniculture.block.StillBrushableBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** What is brushed out of suspicious crushed end stone hangs where it came out, instead of dropping into the void under the island. */
@Mixin(BrushableBlockEntity.class)
public abstract class BrushableBlockEntityMixin {
	@WrapOperation(method = "spawnItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/world/ServerWorld;spawnEntity(Lnet/minecraft/entity/Entity;)Z"))
	private boolean chelo$float(ServerWorld world, Entity item, Operation<Boolean> spawn) {
		if (((BlockEntity) (Object) this).getCachedState().getBlock() instanceof StillBrushableBlock b && b.findsFloat) item.setNoGravity(true);
		return spawn.call(world, item);
	}
}
