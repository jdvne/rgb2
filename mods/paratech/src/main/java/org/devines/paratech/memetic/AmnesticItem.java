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
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;

import java.util.List;

/** A drink that clears every cognitohazard of its class and the milder ones, for experience levels, or what levels there are. */
public class AmnesticItem extends Item {
	public final char hazardClass;
	public final int levels;

	public AmnesticItem(Settings settings, char hazardClass, int levels) {
		super(settings.maxCount(16).component(DataComponentTypes.CONSUMABLE, ConsumableComponents.DRINK).useRemainder(Items.GLASS_BOTTLE));
		this.hazardClass = hazardClass;
		this.levels = levels;
	}

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		ItemStack left = super.finishUsing(stack, world, user);
		if (world.isClient) return left;
		int cleared = Cognitohazards.clearUpTo(user, hazardClass);
		if (user instanceof PlayerEntity player) {
			if (!player.getAbilities().creativeMode) player.addExperienceLevels(-Math.min(levels, player.experienceLevel)); // never below 0: that would take the progress to the next level too
			player.sendMessage(Text.translatable(cleared > 0 ? "message.paratech.amnestics" : "message.paratech.amnestics_nothing").formatted(cleared > 0 ? Formatting.GREEN : Formatting.GRAY), true);
		}
		PackCore.signal("paratech:amnestics_" + Character.toLowerCase(hazardClass));
		return left;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.paratech.amnestics_" + Character.toLowerCase(hazardClass)).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.paratech.amnestics_levels", levels).formatted(Formatting.GRAY));
	}
}
