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

/** Tagged turtles stay; untagged bred adults swim off to sea. */
public class TurtleTagItem extends Item {
	public TurtleTagItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity turtle)) return ActionResult.PASS;
		if (user.getWorld().isClient) return ActionResult.SUCCESS;
		if (TurtleHooks.isTagged(turtle)) {
			user.sendMessage(Text.translatable("message.cheloniculture.already_tagged"), true);
			return ActionResult.SUCCESS;
		}
		TurtleHooks.ensureGenome(turtle);
		turtle.setAttached(ModAttachments.TAGGED, true);
		turtle.playSound(SoundEvents.ENTITY_LEASH_KNOT_PLACE, 1f, 1.2f);
		user.sendMessage(Text.translatable("message.cheloniculture.tagged"), true);
		stack.decrementUnlessCreative(1, user);
		return ActionResult.SUCCESS;
	}
}
