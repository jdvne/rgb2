package org.devines.paratech.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Which player hurt a creature last, and for how many more ticks its death counts as theirs. */
@Mixin(LivingEntity.class)
public interface KillerAccessor {
	@Accessor("attackingPlayer") PlayerEntity paratech$attackingPlayer();
	@Accessor("attackingPlayer") void paratech$attackingPlayer(PlayerEntity player);
	@Accessor("playerHitTimer") int paratech$playerHitTimer();
	@Accessor("playerHitTimer") void paratech$playerHitTimer(int ticks);
}
