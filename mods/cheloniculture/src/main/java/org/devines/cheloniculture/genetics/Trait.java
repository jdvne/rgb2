package org.devines.cheloniculture.genetics;

import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/** The slot genes. A turtle holds at most {@link #MAX_SLOTS}, never the same one twice; wild turtles hold none. */
public enum Trait {
	FAST(false), SLOW(true),
	HEALTHY(false), SICKLY(true),
	ARMORED(false), REGENERATIVE(false),
	PRODUCTIVE(false), UNPRODUCTIVE(true),
	FERTILE(false), INFERTILE(true),
	BOOSTED(false), SLUGGISH(true),
	HOSTILE(true), NEUTRAL(false), PASSIVE(false),
	LETHAL(false), SAFE(false),
	THORNY(false);

	public static final int MAX_SLOTS = 5;

	public final boolean harmful;

	Trait(boolean harmful) { this.harmful = harmful; }

	public String id() { return name().toLowerCase(); }

	public String langKey() { return "trait.cheloniculture." + id(); }

	public String descKey() { return langKey() + ".desc"; }

	/** This gene's symbol as text: one character of the {@code cheloniculture:genes} font (tools/gen_gene_icons.py). */
	public MutableText symbol() {
		return Text.literal(String.valueOf((char) (0xE000 + ordinal())))
			.setStyle(Style.EMPTY.withFont(Identifier.of("cheloniculture", "genes")).withColor(0xFFFFFF));
	}

	@Nullable
	public static Trait byId(String id) {
		for (Trait t : values()) if (t.id().equals(id)) return t;
		return null;
	}
}
