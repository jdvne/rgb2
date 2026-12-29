package org.devines.syn_paratech_rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModItems;
import org.devines.paratech.data.DataSources;

import java.util.ArrayList;
import java.util.List;

/** The information pages of the anomalous data tool: the data's name, what holds it, and how to get it, in words. */
public class DataCategory implements DisplayCategory<DataDisplay> {
	private static final int SLOTS = 9;

	@Override public CategoryIdentifier<? extends DataDisplay> getCategoryIdentifier() { return DataDisplay.ID; }
	@Override public Renderer getIcon() { return EntryStacks.of(ModItems.ANOMALOUS_DATA_TOOL); }
	@Override public Text getTitle() { return Text.translatable("rei.syn_paratech_rei.category.data"); }
	@Override public int getDisplayHeight() { return 92; }
	@Override public int getDisplayWidth(DataDisplay display) { return 184; }

	@Override
	public List<Widget> setupDisplay(DataDisplay display, Rectangle bounds) {
		PackCore.signal("paratech:rei_data");
		List<Widget> out = new ArrayList<>(List.of(
			Widgets.createRecipeBase(bounds),
			Widgets.createLabel(new Point(bounds.getCenterX(), bounds.y + 7), display.data.text()).noShadow().color(0xFF404040, 0xFFBBBBBB)));
		List<EntryIngredient> sources = display.dealt(SLOTS);
		int x = bounds.getCenterX() - sources.size() * 9 + 1, y = bounds.y + 20;
		if (sources.isEmpty()) out.add(Widgets.createSlot(new Point(bounds.getCenterX() - 8, y)).entries(display.getOutputEntries().getFirst()).markOutput());
		for (int i = 0; i < sources.size(); i++) out.add(Widgets.createSlot(new Point(x + i * 18, y)).entries(sources.get(i)).markInput());
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		List<OrderedText> lines = font.wrapLines(DataSources.how(display.data), bounds.width - 12);
		out.add(Widgets.createDrawableWidget((context, mouseX, mouseY, delta) -> {
			int color = REIRuntime.getInstance().isDarkThemeEnabled() ? 0xFFBBBBBB : 0xFF404040;
			for (int i = 0; i < lines.size(); i++) context.drawText(font, lines.get(i), bounds.x + 6, bounds.y + 42 + i * font.fontHeight, color, false);
		}));
		return out;
	}
}
