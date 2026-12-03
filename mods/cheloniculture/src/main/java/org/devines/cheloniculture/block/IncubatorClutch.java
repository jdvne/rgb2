package org.devines.cheloniculture.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.devines.cheloniculture.genetics.Genome;

/** A batch of eggs sitting in an incubator: the parents (for rolling hatchling genomes), how many eggs, and hatch progress. */
public record IncubatorClutch(Genome mother, Genome father, int eggs, int progress, boolean plain) {
	public static final Codec<IncubatorClutch> CODEC = RecordCodecBuilder.create(i -> i.group(
		Genome.CODEC.fieldOf("mother").forGetter(IncubatorClutch::mother),
		Genome.CODEC.fieldOf("father").forGetter(IncubatorClutch::father),
		Codec.INT.fieldOf("eggs").forGetter(IncubatorClutch::eggs),
		Codec.INT.fieldOf("progress").forGetter(IncubatorClutch::progress),
		Codec.BOOL.optionalFieldOf("plain", false).forGetter(IncubatorClutch::plain)
	).apply(i, IncubatorClutch::new));

	/** A clutch laid by turtles. {@code plain} ones are loose egg items put in by hand: they hatch as wild turtles. */
	public IncubatorClutch(Genome mother, Genome father, int eggs, int progress) { this(mother, father, eggs, progress, false); }

	public IncubatorClutch withProgress(int p) { return new IncubatorClutch(mother, father, eggs, p, plain); }
}
