package org.devines.cheloniculture.item;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.TurtleHooks;

/**
 * Reusable ear-tag gun. Use on a turtle to tag it; sneak + use to remove the tag.
 * (A vanilla name tag also counts as tagging; see {@link TurtleHooks#isTagged}.)
 */
public class TagGunItem extends Item {
	public TagGunItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity turtle)) return ActionResult.PASS;
		if (user.getWorld().isClient) return ActionResult.SUCCESS;

		boolean tagged = Boolean.TRUE.equals(turtle.getAttached(ModAttachments.TAGGED));
		if (user.isSneaking()) {
			if (tagged) {
				turtle.removeAttached(ModAttachments.TAGGED);
				user.sendMessage(Text.translatable("message.cheloniculture.untagged"), true);
			} else if (turtle.hasCustomName()) {
				user.sendMessage(Text.translatable("message.cheloniculture.named"), true);
			} else {
				user.sendMessage(Text.translatable("message.cheloniculture.not_tagged"), true);
			}
		} else if (TurtleHooks.isTagged(turtle)) {
			user.sendMessage(Text.translatable("message.cheloniculture.already_tagged"), true);
		} else {
			TurtleHooks.ensureGenome(turtle);
			turtle.setAttached(ModAttachments.TAGGED, true);
			user.sendMessage(Text.translatable("message.cheloniculture.tagged"), true);
		}
		turtle.playSound(SoundEvents.ITEM_CROSSBOW_SHOOT, 0.8f, 1.7f);
		user.getItemCooldownManager().set(stack, 10);
		return ActionResult.SUCCESS;
	}
}
