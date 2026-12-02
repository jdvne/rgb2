package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.gui.widgets.Label;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.common.entry.EntryStack;
import net.minecraft.text.Text;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.genetics.TurtleType;

import java.util.List;
import java.util.Locale;

/** Small widget helpers shared by the categories. */
final class Draw {
	static Text tr(String key, Object... args) { return Text.translatable("rei.syn_cheloniculture_rei." + key, args); }

	static String percent(double p) {
		double v = Math.min(1.0, p) * 100;
		return (Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : String.format(Locale.ROOT, "%.1f", v)) + "%";
	}

	/** Chance with each incubator modifier, from the machine's own multipliers. */
	static Text modified(double chance) {
		return tr("modified", percent(chance * IncubatorBlockEntity.CATALYST_MULTIPLIER), percent(chance * IncubatorBlockEntity.STABILIZER_MULTIPLIER));
	}

	static Label left(int x, int y, Text text) {
		return Widgets.createLabel(new Point(x, y), text).leftAligned().noShadow().color(0xFF404040, 0xFFBBBBBB);
	}

	static Label centered(int x, int y, Text text) {
		return Widgets.createLabel(new Point(x, y), text).centered().noShadow().color(0xFF404040, 0xFFBBBBBB);
	}

	static Slot slot(int x, int y, EntryStack<?> stack) { return Widgets.createSlot(new Point(x, y)).entry(stack); }

	static Slot turtle(int x, int y, TurtleType type) { return slot(x, y, TurtleEntries.of(type)); }

	/** "[a] + [b] -> [result]  25%" as one 18px row (76px of slots); a mutation shows "any" for the second parent. */
	static void route(List<Widget> out, int x, int y, org.devines.cheloniculture.genetics.TurtleTypes.Route r) {
		out.add(turtle(x + 1, y + 1, r.a()).markInput());
		out.add(centered(x + 24, y + 5, Text.literal("+")));
		if (r.b() != null) out.add(turtle(x + 31, y + 1, r.b()).markInput());
		else out.add(centered(x + 39, y + 5, tr("any")));
		out.add(Widgets.createArrow(new Point(x + 52, y)).disableAnimation());
		out.add(turtle(x + 81, y + 1, r.result()).markOutput());
		out.add(left(x + 103, y + 5, Text.literal(percent(r.chance()))));
	}

	private Draw() {}
}
