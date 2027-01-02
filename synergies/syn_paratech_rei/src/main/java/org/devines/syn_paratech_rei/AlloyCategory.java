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
import org.devines.paratech.ModBlocks;
import org.devines.syn_packcore_rei.Flip;

import java.util.ArrayList;
import java.util.List;

/** Up to three things in, in any order, and one alloy out. */
public class AlloyCategory implements DisplayCategory<AlloyDisplay> {
	@Override public CategoryIdentifier<? extends AlloyDisplay> getCategoryIdentifier() { return AlloyDisplay.ID; }
	@Override public Renderer getIcon() { return EntryStacks.of(ModBlocks.ALLOY_FURNACE); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_paratech_rei.category.alloying"); }
	@Override public int getDisplayHeight() { return 44; }

	@Override
	public List<Widget> setupDisplay(AlloyDisplay display, Rectangle bounds) {
		PackCore.signal("paratech:rei_alloying");
		Flip flip = new Flip(display);
		int x = bounds.getCenterX() - 59, y = bounds.getCenterY() - 5;
		List<Widget> out = new ArrayList<>(List.of(
			Widgets.createRecipeBase(bounds),
			flip.clock(),
			Widgets.createLabel(new Point(x + 75, y - 11), Text.translatable("rei.syn_paratech_rei.time", display.ticks / 20)).noShadow().color(0xFF404040, 0xFFBBBBBB),
			Widgets.createArrow(new Point(x + 63, y)).animationDurationTicks(display.ticks),
			Widgets.createResultSlotBackground(new Point(x + 97, y + 1)),
			Widgets.createSlot(new Point(x + 97, y + 1)).entries(display.getOutputEntries().get(0)).disableBackground().markOutput()));
		for (int i = 0; i < 3; i++) {
			Point at = new Point(x + 4 + i * 18, y + 1);
			out.add(i < display.getInputEntries().size() ? flip.slot(at, i) : Widgets.createSlot(at).markInput());
		}
		return out;
	}
}
