package org.devines.cheloniculture.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.TurtleHooks;

/**
 * Reusable pliers that clip an ear tag onto a turtle's flipper (the one on the side you are standing).
 * Each tag uses up one vanilla name tag from your inventory; if the name tag was renamed in an anvil, the turtle takes
 * that name too. Sneak + use cuts the tag off again (and clears the turtle's name).
 */
public class TaggingPliersItem extends Item {
	public TaggingPliersItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity turtle)) return ActionResult.PASS;
		if (user.getWorld().isClient) return ActionResult.SUCCESS;

		if (user.isSneaking()) {
			if (TurtleHooks.isTagged(turtle)) {
				turtle.removeAttached(ModAttachments.TAG_SIDE);
				turtle.setCustomName(null);
				user.sendMessage(Text.translatable("message.cheloniculture.untagged"), true);
			} else {
				user.sendMessage(Text.translatable("message.cheloniculture.not_tagged"), true);
			}
		} else if (TurtleHooks.isTagged(turtle)) {
			user.sendMessage(Text.translatable("message.cheloniculture.already_tagged"), true);
		} else {
			ItemStack nameTag = findNameTag(user.getInventory());
			if (nameTag == null) {
				user.sendMessage(Text.translatable("message.cheloniculture.need_name_tag"), true);
				return ActionResult.FAIL;
			}
			TurtleHooks.ensureGenome(turtle);
			String side = TurtleHooks.sideFor(turtle.getYaw(), user.getX() - turtle.getX(), user.getZ() - turtle.getZ());
			turtle.setAttached(ModAttachments.TAG_SIDE, side);
			Text name = nameTag.get(DataComponentTypes.CUSTOM_NAME);
			if (name != null) turtle.setCustomName(name); // a renamed name tag also names the turtle
			turtle.setPersistent();
			nameTag.decrementUnlessCreative(1, user);
			user.sendMessage(Text.translatable("message.cheloniculture.tagged." + side), true);
		}
		turtle.playSound(SoundEvents.ITEM_CROSSBOW_SHOOT, 0.8f, 1.7f);
		user.getItemCooldownManager().set(stack, 10);
		return ActionResult.SUCCESS;
	}

	private static ItemStack findNameTag(PlayerInventory inv) {
		for (int i = 0; i < inv.size(); i++) {
			ItemStack s = inv.getStack(i);
			if (s.isOf(Items.NAME_TAG)) return s;
		}
		return null;
	}
}
