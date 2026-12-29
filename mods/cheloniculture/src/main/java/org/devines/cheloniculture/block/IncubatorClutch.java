package org.devines.cheloniculture.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;

/**
 * A batch of eggs in a tank, tube or incubator: the parents (for rolling hatchling genomes), how many eggs, hatch progress,
 * and how the genes will pass down ({@code inheritance}: the tank's modifier potion, chosen when the pair bred).
 */
public record IncubatorClutch(Genome mother, Genome father, int eggs, int progress, boolean plain, boolean mystery, Genetics.Inheritance inheritance) {
	public static final Codec<IncubatorClutch> CODEC = RecordCodecBuilder.create(i -> i.group(
		Genome.CODEC.fieldOf("mother").forGetter(IncubatorClutch::mother),
		Genome.CODEC.fieldOf("father").forGetter(IncubatorClutch::father),
		Codec.INT.fieldOf("eggs").forGetter(IncubatorClutch::eggs),
		Codec.INT.fieldOf("progress").forGetter(IncubatorClutch::progress),
		Codec.BOOL.optionalFieldOf("plain", false).forGetter(IncubatorClutch::plain),
		Codec.BOOL.optionalFieldOf("mystery", false).forGetter(IncubatorClutch::mystery),
		Genetics.Inheritance.CODEC.optionalFieldOf("inheritance", Genetics.Inheritance.NORMAL).forGetter(IncubatorClutch::inheritance)
	).apply(i, IncubatorClutch::new));

	/** A clutch laid by turtles. {@code plain} ones are loose egg items put in by hand: they hatch as wild turtles. */
	public IncubatorClutch(Genome mother, Genome father, int eggs, int progress) { this(mother, father, eggs, progress, false); }

	public IncubatorClutch(Genome mother, Genome father, int eggs, int progress, boolean plain) { this(mother, father, eggs, progress, plain, false, Genetics.Inheritance.NORMAL); }

	public IncubatorClutch withInheritance(Genetics.Inheritance i) { return new IncubatorClutch(mother, father, eggs, progress, plain, mystery, i); }

	/** Nest and ruin eggs ({@code mystery}): the GUI shows their parents as "???". */
	public static IncubatorClutch mystery(Genome mother, Genome father, int eggs) { return new IncubatorClutch(mother, father, eggs, 0, false, true, Genetics.Inheritance.NORMAL); }

	/** Progress needed to hatch: the parents' growth genes stretch or shrink the base time. */
	public int hatchTicks() {
		return plain ? IncubatorBlockEntity.BASE_HATCH_TICKS
			: (int) Math.round(IncubatorBlockEntity.BASE_HATCH_TICKS * Genome.hatchTimeFactor(mother, father));
	}

	public IncubatorClutch withProgress(int p) { return new IncubatorClutch(mother, father, eggs, p, plain, mystery, inheritance); }
}
