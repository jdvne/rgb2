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
import org.devines.paratech.data.AnomalyData;

import java.util.ArrayList;
import java.util.List;

/** Laid out like the table: the data tool, the grid with its four corners, and the result. */
public class ReconstitutionCategory implements DisplayCategory<ReconstitutionDisplay> {
	@Override public CategoryIdentifier<? extends ReconstitutionDisplay> getCategoryIdentifier() { return ReconstitutionDisplay.ID; }
	@Override public Renderer getIcon() { return EntryStacks.of(ModBlocks.RECONSTITUTION_TABLE); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_paratech_rei.category.reconstitution"); }
	@Override public int getDisplayHeight() { return 116; }
	@Override public int getDisplayWidth(ReconstitutionDisplay display) { return 184; }

	@Override
	public List<Widget> setupDisplay(ReconstitutionDisplay display, Rectangle bounds) {
		PackCore.signal("paratech:rei_reconstitution");
		int x = bounds.getCenterX() - 82, y = bounds.y + 19, mid = y + 36;
		List<Widget> out = new ArrayList<>(List.of(
			Widgets.createRecipeBase(bounds),
			Widgets.createLabel(new Point(bounds.getCenterX(), bounds.y + 6), display.data < 0 ? Text.translatable("rei.syn_paratech_rei.needs_none") : Text.translatable("rei.syn_paratech_rei.needs", AnomalyData.values()[display.data].text())).noShadow().color(0xFF404040, 0xFFBBBBBB),
			Widgets.createSlot(new Point(x, mid)).entries(display.getInputEntries().get(13)).markInput(),
			Widgets.createArrow(new Point(x + 117, mid - 1)),
			Widgets.createResultSlotBackground(new Point(x + 148, mid)),
			Widgets.createSlot(new Point(x + 148, mid)).entries(display.getOutputEntries().get(0)).disableBackground().markOutput()));
		for (int i = 0; i < 13; i++) {
			int col = i < 9 ? i % 3 + 1 : (i - 9) % 2 * 4, row = i < 9 ? i / 3 + 1 : (i - 9) / 2 * 4;
			out.add(Widgets.createSlot(new Point(x + 24 + col * 18, y + row * 18)).entries(display.getInputEntries().get(i)).markInput());
		}
		return out;
	}
}
