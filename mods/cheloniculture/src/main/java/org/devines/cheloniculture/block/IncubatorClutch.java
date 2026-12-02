package org.devines.cheloniculture.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.devines.cheloniculture.genetics.Genome;

/** A batch of eggs sitting in an incubator: the parents (for rolling hatchling genomes), how many eggs, and hatch progress. */
public record IncubatorClutch(Genome mother, Genome father, int eggs, int progress) {
	public static final Codec<IncubatorClutch> CODEC = RecordCodecBuilder.create(i -> i.group(
		Genome.CODEC.fieldOf("mother").forGetter(IncubatorClutch::mother),
		Genome.CODEC.fieldOf("father").forGetter(IncubatorClutch::father),
		Codec.INT.fieldOf("eggs").forGetter(IncubatorClutch::eggs),
		Codec.INT.fieldOf("progress").forGetter(IncubatorClutch::progress)
	).apply(i, IncubatorClutch::new));

	public IncubatorClutch withProgress(int p) { return new IncubatorClutch(mother, father, eggs, p); }
}
