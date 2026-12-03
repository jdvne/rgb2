package org.devines.cheloniculture.mixin;

import net.minecraft.entity.ai.goal.GoalSelector;
import net.minecraft.entity.mob.MobEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** For the selftest: run a mob's goals without waiting for world ticks. */
@Mixin(MobEntity.class)
public interface MobEntityAccessor {
	@Accessor("goalSelector")
	GoalSelector chelo$goalSelector();
}
