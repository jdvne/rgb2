package org.devines.syn_rei_rubies;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Label;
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
import org.devines.rubies.recipe.MachiningInput;

import java.util.ArrayList;
import java.util.List;

/** The 4x2 grid, an arrow and the result, with the cost of a craft above and where else the pattern works below. */
public class MachiningCategory implements DisplayCategory<MachiningDisplay> {
	@Override public CategoryIdentifier<? extends MachiningDisplay> getCategoryIdentifier() { return MachiningDisplay.ID; }
	@Override public Renderer getIcon() { return EntryStacks.of(ModBlocks.MACHINING_TABLE); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_rei_rubies.category.machining"); }
	@Override public int getDisplayHeight() { return 73; }

	@Override
	public List<Widget> setupDisplay(MachiningDisplay display, Rectangle bounds) {
		PackCore.signal("rubies:rei_machining");
		int x = bounds.getCenterX() - 65, y = bounds.y + 19;
		List<Widget> out = new ArrayList<>(List.of(
			Widgets.createRecipeBase(bounds),
			label(bounds, 6, Text.translatable("rei.syn_rei_rubies.cost.instant", Power.text(Spu.TABLE_PER_CRAFT))),
			Widgets.createArrow(new Point(x + 76, y + 9)),
			Widgets.createResultSlotBackground(new Point(x + 109, y + 10)),
			Widgets.createSlot(new Point(x + 109, y + 10)).entries(display.getOutputEntries().getFirst()).disableBackground().markOutput()));
		for (int i = 0; i < display.getInputEntries().size(); i++)
			out.add(Widgets.createSlot(new Point(x + 1 + i % MachiningInput.WIDTH * 18, y + 1 + i / MachiningInput.WIDTH * 18)).entries(display.getInputEntries().get(i)).markInput());
		String where = display.anywhere && display.mirrored ? "anywhere_mirrored" : display.anywhere ? "anywhere" : display.mirrored ? "mirrored" : null;
		if (where != null) out.add(label(bounds, 59, Text.translatable("rei.syn_rei_rubies." + where)));
		return out;
	}

	private static Label label(Rectangle bounds, int y, Text text) {
		return Widgets.createLabel(new Point(bounds.getCenterX(), bounds.y + y), text).noShadow().color(0xFF404040, 0xFFBBBBBB);
	}
}
