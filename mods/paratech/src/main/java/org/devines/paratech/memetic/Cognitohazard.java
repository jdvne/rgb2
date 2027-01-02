package org.devines.paratech.memetic;

import com.mojang.serialization.Codec;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import org.devines.paratech.Paratech;

import java.util.Locale;

/** An attribute of a player (or a mob, if it says so) that only death or a cure removes; see {@link Cognitohazards}. */
public enum Cognitohazard implements StringIdentifiable {
	SPEED_REDUCTION('F', false), HUNGER('F', false), BLINDNESS('F', false), NO_BACKWARDS('F', false),
	OVERHEATING('E', true), GROUNDED('E', false), SPEED_INCREASE('E', true), TUNNELED('E', false),
	/** From the orange mote of a thaumic blast; there is no glyph of it. */
	BLIND_SPOT('E', false, false),
	/** What it does to the view is {@link SplitVision}. */
	SPLIT_VISION('E', false);

	public static final Codec<Cognitohazard> CODEC = StringIdentifiable.createCodec(Cognitohazard::values);
	/** F is the mildest, then E. New ones go at the end: their order is what clients are told. */
	public final char hazardClass;
	/** Whether mobs can have it too. */
	public final boolean mobs;
	/** Whether there is a glyph that gives it. */
	public final boolean glyph;

	Cognitohazard(char hazardClass, boolean mobs) { this(hazardClass, mobs, true); }

	Cognitohazard(char hazardClass, boolean mobs, boolean glyph) {
		this.hazardClass = hazardClass;
		this.mobs = mobs;
		this.glyph = glyph;
	}

	public boolean affects(LivingEntity entity) { return entity instanceof PlayerEntity || mobs && entity instanceof MobEntity; }

	/** Mild enough for a lie down to clear. */
	public boolean low() { return hazardClass == 'F'; }

	@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	public MutableText text() { return Text.translatable("cognitohazard.paratech." + asString()); }
	public String glyphName() { return asString() + "_glyph"; }
	/** Its glyph, which also stands for it on screen; or a picture of its own. */
	public Identifier icon() { return Paratech.id(glyph ? "textures/block/" + glyphName() + ".png" : "textures/gui/" + asString() + ".png"); }
}
