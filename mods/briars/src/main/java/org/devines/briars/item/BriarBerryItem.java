package org.devines.briars.item;

import net.minecraft.block.Block;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;
import org.devines.briars.Briar;
import org.devines.briars.Briars;
import org.devines.packcore.PackCore;

/**
 * A briar's berry. It plants its bush (like sweet berries), and eating it gives 0 hunger, pricks you and (for most)
 * brings its curse: Hunger, Poison or Nausea. There is no reason to eat one, which is the point.
 */
public class BriarBerryItem extends BlockItem {
	public final Briar briar;

	public BriarBerryItem(Briar briar, Block bush, Settings settings) {
		super(bush, settings);
		this.briar = briar;
	}

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		ItemStack result = super.finishUsing(stack, world, user);
		if (world instanceof ServerWorld server) {
			user.damage(server, server.getDamageSources().create(Briars.BRIAR_BERRY), briar.eatDamage);
			if (user instanceof PlayerEntity) PackCore.signal("briars:ate_" + briar.berry);
		}
		return result;
	}
}
