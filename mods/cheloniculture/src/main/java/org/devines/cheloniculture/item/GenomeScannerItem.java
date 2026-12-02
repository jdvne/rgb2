package org.devines.cheloniculture.item;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.devines.cheloniculture.Bridge;
import org.devines.cheloniculture.TurtleHooks;

/** Right-click a turtle to open the genetics screen (opened client-side from the synced genome). */
public class GenomeScannerItem extends Item {
	public GenomeScannerItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnBlock(net.minecraft.item.ItemUsageContext context) {
		if (context.getWorld().getBlockEntity(context.getBlockPos()) instanceof org.devines.cheloniculture.block.IncubatorBlockEntity be) {
			if (!context.getWorld().isClient && context.getPlayer() != null) context.getPlayer().sendMessage(be.statusText(), true);
			return ActionResult.SUCCESS;
		}
		return ActionResult.PASS;
	}

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity turtle)) return ActionResult.PASS;
		if (user.getWorld().isClient) {
			if (Bridge.openScanner != null) Bridge.openScanner.accept(turtle);
		} else {
			TurtleHooks.ensureGenome(turtle); // wild turtles that predate the mod still get a genome
		}
		return ActionResult.SUCCESS;
	}
}
