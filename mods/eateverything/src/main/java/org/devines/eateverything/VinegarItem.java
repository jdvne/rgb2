package org.devines.eateverything;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

/** A bottle of vinegar: drinking it stings, like one tick of Thorns. */
public class VinegarItem extends Item {
	public static final float STING = 1f;

	public VinegarItem(Settings settings) { super(settings); }

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		ItemStack result = super.finishUsing(stack, world, user);
		if (world instanceof ServerWorld server) user.damage(server, world.getDamageSources().thorns(user), STING);
		return result;
	}
}
