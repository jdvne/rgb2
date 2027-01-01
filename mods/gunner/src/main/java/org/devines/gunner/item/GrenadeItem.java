package org.devines.gunner.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ProjectileItem;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.stat.Stats;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Position;
import net.minecraft.world.World;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;

/** Thrown like a snowball; which kind it is, {@link GrenadeEntity} reads off the stack. */
public class GrenadeItem extends Item implements ProjectileItem {
	public GrenadeItem(Item.Settings settings) { super(settings.maxCount(16)); }

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		world.playSound(null, user.getX(), user.getY(), user.getZ(), ModSounds.THROW, SoundCategory.PLAYERS, 0.7f, 0.9f + world.getRandom().nextFloat() * 0.2f);
		if (world instanceof ServerWorld server) ProjectileEntity.spawnWithVelocity(GrenadeEntity::new, server, stack, user, 0, Tuning.THROW, 1);
		user.getItemCooldownManager().set(stack, Tuning.THROW_COOLDOWN);
		user.incrementStat(Stats.USED.getOrCreateStat(this));
		stack.decrementUnlessCreative(1, user);
		return ActionResult.SUCCESS;
	}

	@Override
	public ProjectileEntity createEntity(World world, Position pos, ItemStack stack, Direction direction) { return new GrenadeEntity(world, pos.getX(), pos.getY(), pos.getZ(), stack); }
}
