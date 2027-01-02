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
import org.devines.rubies.recipe.MachiningInput;
import org.devines.syn_packcore_rei.Flip;

import java.util.ArrayList;
import java.util.List;

/** The 4x2 grid, an arrow with the cost of a craft under it, and the result. */
public class MachiningCategory implements DisplayCategory<MachiningDisplay> {
	@Override public CategoryIdentifier<? extends MachiningDisplay> getCategoryIdentifier() { return MachiningDisplay.ID; }
	@Override public Renderer getIcon() { return EntryStacks.of(ModBlocks.MACHINING_TABLE); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_rei_rubies.category.machining"); }
	@Override public int getDisplayHeight() { return 62; }

	@Override
	public List<Widget> setupDisplay(MachiningDisplay display, Rectangle bounds) {
		PackCore.signal("rubies:rei_machining");
		Flip flip = new Flip(display);
		int x = bounds.getCenterX() - 71, y = bounds.y + 13;
		List<Widget> out = new ArrayList<>(List.of(
			Widgets.createRecipeBase(bounds),
			flip.clock(),
			Widgets.createArrow(new Point(x + 82, y + 9)),
			Widgets.createLabel(new Point(x + 94, y + 29), Text.literal(Power.text(Spu.TABLE_PER_CRAFT))).noShadow().color(0xFF404040, 0xFFBBBBBB),
			Widgets.createResultSlotBackground(new Point(x + 121, y + 10)),
			Widgets.createSlot(new Point(x + 121, y + 10)).entries(display.getOutputEntries().getFirst()).disableBackground().markOutput()));
		for (int i = 0; i < display.getInputEntries().size(); i++)
			out.add(flip.slot(new Point(x + 1 + i % MachiningInput.WIDTH * 18, y + 1 + i / MachiningInput.WIDTH * 18), i));
		return out;
	}
}
