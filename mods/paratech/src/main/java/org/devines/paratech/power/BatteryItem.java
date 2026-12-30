package org.devines.paratech.power;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.paratech.ModComponents;
import org.devines.paratech.Rf;

import java.util.List;

/** Portable RF, charged and drained in a battery bank. */
public class BatteryItem extends Item {
	public BatteryItem(Settings settings) { super(settings.maxCount(1)); }

	public static int getEnergy(ItemStack stack) { return Math.clamp(stack.getOrDefault(ModComponents.ENERGY, 0), 0, Rf.BATTERY_MAX); }

	public static ItemStack setEnergy(ItemStack stack, int energy) {
		stack.set(ModComponents.ENERGY, Math.clamp(energy, 0, Rf.BATTERY_MAX));
		return stack;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.paratech.rf", org.devines.packcore.Power.asNumber(getEnergy(stack)), org.devines.packcore.Power.asText(Rf.BATTERY_MAX)).formatted(Formatting.AQUA));
	}

	@Override public boolean isItemBarVisible(ItemStack stack) { return true; }
	@Override public int getItemBarStep(ItemStack stack) { return Math.round(getEnergy(stack) * 13f / Rf.BATTERY_MAX); }
	@Override public int getItemBarColor(ItemStack stack) { return 0xFFEE4A; }
}
