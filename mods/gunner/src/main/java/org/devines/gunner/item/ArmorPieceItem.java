package org.devines.gunner.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.gunner.Armor;

import java.util.List;

/** A piece of {@link Armor}. Its tooltip says what it keeps off, as vanilla's does of armor points. */
public class ArmorPieceItem extends Item {
	public final Armor armor;

	public ArmorPieceItem(Armor armor, Settings settings) {
		super(armor.settings(settings));
		this.armor = armor;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		if (armor.piece.bullets() > 0) tooltip.add(Text.translatable("tooltip.gunner.bullets", 4 * armor.piece.bullets()).formatted(Formatting.BLUE));
		if (armor.piece.blasts() > 0) tooltip.add(Text.translatable("tooltip.gunner.blasts", 4 * armor.piece.blasts()).formatted(Formatting.BLUE));
	}
}
