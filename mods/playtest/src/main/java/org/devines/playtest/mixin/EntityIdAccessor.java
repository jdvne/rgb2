package org.devines.playtest.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.atomic.AtomicInteger;

/** The counter entities get their ids from. */
@Mixin(Entity.class)
public interface EntityIdAccessor {
	@Accessor("CURRENT_ID")
	static AtomicInteger playtest$ids() { throw new AssertionError(); }
}
