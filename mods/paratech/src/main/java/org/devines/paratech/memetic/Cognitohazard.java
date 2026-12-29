package org.devines.paratech.memetic;

import com.mojang.serialization.Codec;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import org.devines.paratech.Paratech;

import java.util.Locale;

/** An attribute of a player or mob that only death or a cure removes; see {@link Cognitohazards}. */
public enum Cognitohazard implements StringIdentifiable {
	SPEED_REDUCTION('F'), HUNGER('F'), BLINDNESS('F'), NO_BACKWARDS('F');

	public static final Codec<Cognitohazard> CODEC = StringIdentifiable.createCodec(Cognitohazard::values);
	/** F is the mildest. */
	public final char hazardClass;

	Cognitohazard(char hazardClass) { this.hazardClass = hazardClass; }

	/** Mild enough for amnesia worm essence and sleep to clear. */
	public boolean low() { return hazardClass == 'F'; }

	@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	public MutableText text() { return Text.translatable("cognitohazard.paratech." + asString()); }
	public String glyphName() { return asString() + "_glyph"; }
	/** Its glyph, which also stands for it on screen. */
	public Identifier icon() { return Paratech.id("textures/block/" + glyphName() + ".png"); }
}
