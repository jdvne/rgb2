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
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.recipe.DrugRecipe;

import java.util.ArrayList;
import java.util.List;

/** Left to right: the fluid over the bottle, the three inputs, the data tool under the arrow, and the drug. */
public class DrugCategory implements DisplayCategory<DrugDisplay> {
	@Override public CategoryIdentifier<? extends DrugDisplay> getCategoryIdentifier() { return DrugDisplay.ID; }
	@Override public Renderer getIcon() { return EntryStacks.of(ModBlocks.DRUG_MACHINE); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_paratech_rei.category.drug"); }
	@Override public int getDisplayHeight() { return 92; }

	@Override
	public List<Widget> setupDisplay(DrugDisplay display, Rectangle bounds) {
		PackCore.signal("paratech:rei_drug");
		int x = bounds.getCenterX() - 58, y = bounds.y + 32;
		List<Widget> out = new ArrayList<>(List.of(
			Widgets.createRecipeBase(bounds),
			label(bounds, 6, Text.translatable("rei.syn_paratech_rei.time_power", display.ticks / 20, Power.asText((long) display.ticks * Rf.DRUG_PER_TICK))),
			label(bounds, 18, display.data < 0 ? Text.translatable("rei.syn_paratech_rei.needs_none") : Text.translatable("rei.syn_paratech_rei.needs", AnomalyData.values()[display.data].text())),
			Widgets.createSlot(new Point(x, y)).entries(display.getInputEntries().get(DrugDisplay.FLUID)).markInput(),
			Widgets.createSlot(new Point(x, y + 36)).entries(display.getInputEntries().get(DrugDisplay.BOTTLE)).markInput(),
			Widgets.createSlot(new Point(x + 56, y + 36)).entries(display.getInputEntries().get(DrugDisplay.DATA)).markInput(),
			Widgets.createArrow(new Point(x + 53, y + 17)).animationDurationTicks(display.ticks),
			Widgets.createResultSlotBackground(new Point(x + 92, y + 18)),
			Widgets.createSlot(new Point(x + 92, y + 18)).entries(display.getOutputEntries().get(0)).disableBackground().markOutput()));
		for (int i = 0; i < DrugRecipe.PARTS; i++) out.add(Widgets.createSlot(new Point(x + 26, y + 18 * i)).entries(display.getInputEntries().get(i)).markInput());
		return out;
	}

	private static Widget label(Rectangle bounds, int down, Text text) { return Widgets.createLabel(new Point(bounds.getCenterX(), bounds.y + down), text).noShadow().color(0xFF404040, 0xFFBBBBBB); }
}
