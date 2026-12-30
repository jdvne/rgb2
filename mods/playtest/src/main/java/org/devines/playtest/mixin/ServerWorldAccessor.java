package org.devines.playtest.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerEntityManager;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** For {@link org.devines.playtest.steady.Steady}: which chunks take entities yet. */
@Mixin(ServerWorld.class)
public interface ServerWorldAccessor {
	@Accessor("entityManager") ServerEntityManager<Entity> playtest$entityManager();
}
