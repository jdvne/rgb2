package org.devines.packcore;

import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * The pack's one kind of power, measured in two units: SPU (Standard Power Unit) and RF, like meters and centimeters.
 * Code stores, moves and compares power in RF, the smaller one, always; a unit only matters where a number is shown.
 */
public final class Power {
	/** The conversion rate: 1 SPU = 10 RF. */
	public static final int RF_PER_SPU = 10;

	public enum Unit { SPU, RF }

	/** What this player reads power in: loaded and changed in {@code client/PowerSwitch}. A dedicated server always has SPU. */
	private static volatile Unit shown = Unit.SPU;

	public static Unit shown() { return shown; }
	public static void show(Unit unit) { shown = unit; }

	/** That many SPU in RF. */
	public static int spu(int spu) { return Math.multiplyExact(spu, RF_PER_SPU); }

	/** An amount without its unit, in the unit shown: 1,234 RF is "1,234" or "123.4". Never rounded. */
	public static String number(long rf) { return number(rf, shown); }

	public static String number(long rf, Unit unit) {
		if (unit == Unit.RF) return String.format(Locale.ROOT, "%,d", rf);
		String sign = rf < 0 ? "-" : "";
		long whole = Math.abs(rf / RF_PER_SPU), part = Math.abs(rf % RF_PER_SPU);
		return sign + String.format(Locale.ROOT, "%,d", whole) + (part == 0 ? "" : "." + part);
	}

	/** An amount with its unit: "123.4 SPU". */
	public static String text(long rf) { return text(rf, shown); }

	public static String text(long rf, Unit unit) { return number(rf, unit) + " " + unit; }

	// ---- amounts in a Text -----------------------------------------------------------------------------------------
	private static final String TEXT_KEY = "packcore.power", NUMBER_KEY = "packcore.power.number";

	/**
	 * {@link #text} for a server to send, or for a text that is kept: it carries the RF, and whoever reads it sees their own
	 * unit ({@code mixin/TranslatableTextContentMixin}). Use it as an argument of a translated text.
	 */
	public static MutableText asText(long rf) { return Text.translatable(TEXT_KEY, rf); }

	/** The same for {@link #number}, as in "20 / 50 SPU". */
	public static MutableText asNumber(long rf) { return Text.translatable(NUMBER_KEY, rf); }

	/** What a translated text with this key and these arguments says if it is one of those two; otherwise null. */
	@Nullable
	public static String read(String key, Object[] args) {
		if (args.length != 1 || !(args[0] instanceof Number rf)) return null;
		return key.equals(TEXT_KEY) ? text(rf.longValue()) : key.equals(NUMBER_KEY) ? number(rf.longValue()) : null;
	}

	private Power() {}
}
