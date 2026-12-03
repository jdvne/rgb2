package org.devines.cheloniculture.mixin;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TurtleEntity.class)
public interface TurtleEntityAccessor {
	@Invoker("getHomePos")
	BlockPos chelo$homePos();

	/** For the selftest: put an egg in a turtle without mating it. */
	@Invoker("setHasEgg")
	void chelo$setHasEgg(boolean hasEgg);
}
