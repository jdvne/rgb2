package org.devines.syn_paratech_rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.text.Text;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.recipe.ConversionRecipe;

import java.util.ArrayList;
import java.util.List;

/** One material in, one item out: a page each for hyper-compression, which also needs water, and material encoding. */
public class ConversionCategory implements DisplayCategory<ConversionDisplay> {
	private final boolean compression;

	ConversionCategory(boolean compression) { this.compression = compression; }

	@Override public CategoryIdentifier<? extends ConversionDisplay> getCategoryIdentifier() { return compression ? ConversionDisplay.COMPRESSION : ConversionDisplay.ENCODING; }
	@Override public Renderer getIcon() { return EntryStacks.of(compression ? ModBlocks.HYPER_COMPRESSION_MACHINE : ModBlocks.MATERIAL_ENCODING_MACHINE); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_paratech_rei.category." + (compression ? "compression" : "encoding")); }
	@Override public int getDisplayHeight() { return compression ? 56 : 44; }

	@Override
	public List<Widget> setupDisplay(ConversionDisplay display, Rectangle bounds) {
		PackCore.signal("paratech:rei_" + (compression ? "compression" : "encoding"));
		int x = bounds.getCenterX() - 41, y = bounds.y + 17;
		List<Widget> out = new ArrayList<>(List.of(
			Widgets.createRecipeBase(bounds),
			Widgets.createLabel(new Point(bounds.getCenterX(), y - 11), Text.translatable("rei.syn_paratech_rei.time_power", display.ticks / 20, Power.asText((long) display.ticks * (compression ? ConversionRecipe.Kind.COMPRESSION : ConversionRecipe.Kind.ENCODING).perTick))).noShadow().color(0xFF404040, 0xFFBBBBBB),
			Widgets.createSlot(new Point(x + 4, y + 1)).entries(display.getInputEntries().get(0)).markInput(),
			Widgets.createArrow(new Point(x + 27, y)).animationDurationTicks(display.ticks),
			Widgets.createResultSlotBackground(new Point(x + 61, y + 1)),
			Widgets.createSlot(new Point(x + 61, y + 1)).entries(display.getOutputEntries().get(0)).disableBackground().markOutput()));
		if (compression) out.add(Widgets.createLabel(new Point(bounds.getCenterX(), y + 25), Text.translatable("rei.syn_paratech_rei.water")).noShadow().color(0xFF404040, 0xFFBBBBBB));
		return out;
	}
}
