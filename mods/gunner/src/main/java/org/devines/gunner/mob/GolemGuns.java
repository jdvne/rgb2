package org.devines.gunner.mob;

import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.SnowGolemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModSounds;
import org.jetbrains.annotations.Nullable;

/** Guns that players give to golems: an Iron Golem takes shotguns, a Snow Golem submachine guns. (1.21.4 has no Copper Golem.) */
public final class GolemGuns {
	private static boolean suits(MobEntity golem, @Nullable Gun gun) {
		if (gun == null) return false;
		return golem instanceof IronGolemEntity ? gun == Gun.SHOTGUN || gun == Gun.CLIP_SHOTGUN || gun == Gun.JUDGE_SHOTGUN : golem instanceof SnowGolemEntity && gun == Gun.SMG;
	}

	/** Whether a right click with this hands it over, to a golem or an allay (any gun, by vanilla's own rule). Clients ask too. */
	public static boolean takes(MobEntity mob, ItemStack stack) {
		return mob.isAlive() && mob.getMainHandStack().isEmpty() && (mob instanceof AllayEntity ? Gun.of(stack) != null : suits(mob, Gun.of(stack)));
	}

	/** A right click on a golem, on either side. Null if it is none of ours. */
	@Nullable public static ActionResult use(MobEntity golem, PlayerEntity player, Hand hand) {
		if (!Gunner.enabled()) return null;
		ItemStack stack = player.getStackInHand(hand), held = golem.getMainHandStack();
		if (takes(golem, stack)) {
			if (golem.getWorld().isClient) return ActionResult.SUCCESS;
			golem.equipStack(EquipmentSlot.MAINHAND, stack.splitUnlessCreative(1, player));
			golem.setEquipmentDropChance(EquipmentSlot.MAINHAND, 2); // over 1: always, and as it is
			golem.getWorld().playSoundFromEntity(null, golem, ModSounds.LOADED.value(), SoundCategory.NEUTRAL, 1, 0.8f);
			return ActionResult.SUCCESS;
		}
		if (hand != Hand.MAIN_HAND || !stack.isEmpty() || !player.isSneaking() || Gun.of(held) == null) return null;
		if (golem.getWorld().isClient) return ActionResult.SUCCESS;
		golem.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		player.setStackInHand(hand, held);
		golem.getWorld().playSoundFromEntity(null, golem, SoundEvents.ENTITY_ITEM_FRAME_REMOVE_ITEM, SoundCategory.NEUTRAL, 1, 1);
		return ActionResult.SUCCESS;
	}

	private GolemGuns() {}
}
