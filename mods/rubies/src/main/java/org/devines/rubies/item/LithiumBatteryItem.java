package org.devines.rubies.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.packcore.Power;
import org.devines.rubies.ModComponents;
import org.devines.rubies.Spu;

import java.util.List;

/** Portable power, in RF: charged in a simple generator's battery slot, emptied into a battery buffer. */
public class LithiumBatteryItem extends Item {
	public LithiumBatteryItem(Settings settings) {
		super(settings.maxCount(1));
	}

	public static int getEnergy(ItemStack stack) {
		return Math.clamp(stack.getOrDefault(ModComponents.ENERGY, 0), 0, Spu.BATTERY_MAX);
	}

	public static void setEnergy(ItemStack stack, int energy) {
		stack.set(ModComponents.ENERGY, Math.clamp(energy, 0, Spu.BATTERY_MAX));
	}

	public static ItemStack charged(Item battery, int energy) {
		ItemStack stack = new ItemStack(battery);
		setEnergy(stack, energy);
		return stack;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.rubies.spu", Power.asNumber(getEnergy(stack)), Power.asText(Spu.BATTERY_MAX)).formatted(Formatting.AQUA));
	}

	@Override public boolean isItemBarVisible(ItemStack stack) { return true; }
	@Override public int getItemBarStep(ItemStack stack) { return Math.round(getEnergy(stack) * 13f / Spu.BATTERY_MAX); }
	@Override public int getItemBarColor(ItemStack stack) { return 0x7FE3FF; }
}
