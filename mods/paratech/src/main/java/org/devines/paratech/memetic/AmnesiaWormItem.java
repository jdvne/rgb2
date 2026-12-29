package org.devines.paratech.memetic;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.StackReference;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.ClickType;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.devines.paratech.ModComponents;

import java.util.List;

/** Shows how much longer it stays, in a bar. {@link AmnesiaWorms} runs the clock. */
public class AmnesiaWormItem extends Item {
	public AmnesiaWormItem(Settings settings) { super(settings); }

	private static float left(ItemStack stack) { return MathHelper.clamp(1 - AmnesiaWorms.age(stack) / (float) AmnesiaWorms.LIFE, 0, 1); }

	@Override public boolean isItemBarVisible(ItemStack stack) { return stack.contains(ModComponents.WORM_AGE); }
	@Override public int getItemBarStep(ItemStack stack) { return Math.round(13 * left(stack)); }
	@Override public int getItemBarColor(ItemStack stack) { return MathHelper.hsvToRgb(left(stack) / 3, 1, 1); }

	/** Stacks of different ages don't stack by themselves; a click puts them together. */
	@Override
	public boolean onClicked(ItemStack stack, ItemStack other, Slot slot, ClickType click, PlayerEntity player, StackReference cursor) {
		if (click != ClickType.LEFT || !slot.canInsert(other) || ItemStack.areItemsAndComponentsEqual(stack, other) || !AmnesiaWorms.merge(stack, other, slot.getMaxItemCount(stack))) return false;
		slot.markDirty();
		return true;
	}

	// the clock ticking is no reason for the hand to bob, or to stop digging
	@Override public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack was, ItemStack now) { return false; }
	@Override public boolean allowContinuingBlockBreaking(PlayerEntity player, ItemStack was, ItemStack now) { return true; }

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) { tooltip.add(Text.translatable("tooltip.paratech.worm").formatted(Formatting.GRAY)); }
}
