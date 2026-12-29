package org.devines.paratech.memetic;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;

import java.util.List;

/** A drink that clears every cognitohazard of its class and the milder ones, for experience levels. Whoever has too few can't drink it. */
public class AmnesticItem extends Item {
	public final char hazardClass;
	public final int levels;

	public AmnesticItem(Settings settings, char hazardClass, int levels) {
		super(settings.maxCount(16).component(DataComponentTypes.CONSUMABLE, ConsumableComponents.DRINK).useRemainder(Items.GLASS_BOTTLE));
		this.hazardClass = hazardClass;
		this.levels = levels;
	}

	private boolean affordable(PlayerEntity player) { return player.getAbilities().creativeMode || player.experienceLevel >= levels; }

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		if (affordable(player)) return super.use(world, player, hand);
		if (!world.isClient) player.sendMessage(Text.translatable("message.paratech.levels", levels).formatted(Formatting.RED), true);
		return ActionResult.FAIL;
	}

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		if (user instanceof PlayerEntity player && !affordable(player)) return stack; // spent them while drinking
		ItemStack left = super.finishUsing(stack, world, user);
		if (world.isClient) return left;
		int cleared = Cognitohazards.clearUpTo(user, hazardClass);
		if (user instanceof PlayerEntity player) {
			if (!player.getAbilities().creativeMode) player.addExperienceLevels(-levels);
			player.sendMessage(Text.translatable(cleared > 0 ? "message.paratech.amnestics" : "message.paratech.amnestics_nothing").formatted(cleared > 0 ? Formatting.GREEN : Formatting.GRAY), true);
		}
		PackCore.signal("paratech:amnestics_" + Character.toLowerCase(hazardClass));
		return left;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.paratech.amnestics_" + Character.toLowerCase(hazardClass)).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.paratech.levels", levels).formatted(Formatting.GRAY));
	}
}
