package org.devines.syn_rei_rubies;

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
import org.devines.rubies.ModBlocks;
import org.devines.rubies.Spu;

import java.util.List;

/** One item in, an arrow with the time and power a grind takes over it, and what comes out. */
public class GrindingCategory implements DisplayCategory<GrindingDisplay> {
	@Override public CategoryIdentifier<? extends GrindingDisplay> getCategoryIdentifier() { return GrindingDisplay.ID; }
	@Override public Renderer getIcon() { return EntryStacks.of(ModBlocks.BURR_MILL); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_rei_rubies.category.grinding"); }
	@Override public int getDisplayHeight() { return 48; }

	@Override
	public List<Widget> setupDisplay(GrindingDisplay display, Rectangle bounds) {
		PackCore.signal("rubies:rei_grinding");
		int x = bounds.getCenterX() - 41, y = bounds.getCenterY() - 4;
		String seconds = display.ticks % 20 == 0 ? String.valueOf(display.ticks / 20) : String.valueOf(display.ticks / 20f);
		return List.of(
			Widgets.createRecipeBase(bounds),
			Widgets.createLabel(new Point(x + 39, y - 14), Text.translatable("rei.syn_rei_rubies.cost", seconds, Power.text(Spu.MILL_PER_GRIND))).noShadow().color(0xFF404040, 0xFFBBBBBB),
			Widgets.createArrow(new Point(x + 27, y)).animationDurationTicks(display.ticks),
			Widgets.createSlot(new Point(x + 4, y + 1)).entries(display.getInputEntries().get(0)).markInput(),
			Widgets.createResultSlotBackground(new Point(x + 61, y + 1)),
			Widgets.createSlot(new Point(x + 61, y + 1)).entries(display.getOutputEntries().get(0)).disableBackground().markOutput());
	}
}
