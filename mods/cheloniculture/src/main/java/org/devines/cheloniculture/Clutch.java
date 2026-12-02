package org.devines.cheloniculture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.devines.cheloniculture.genetics.Genome;

/** Parents of the eggs laid at {@code pos}; every hatchling rolls its own genome from them. */
public record Clutch(long pos, Genome mother, Genome father, long time) {
	public static final Codec<Clutch> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.LONG.fieldOf("pos").forGetter(Clutch::pos),
		Genome.CODEC.fieldOf("mother").forGetter(Clutch::mother),
		Genome.CODEC.fieldOf("father").forGetter(Clutch::father),
		Codec.LONG.fieldOf("time").forGetter(Clutch::time)
	).apply(i, Clutch::new));

	/** Mother + the genome of whoever she mated with, stashed on her until she lays. */
	public record Parents(Genome mother, Genome father) {
		public static final Codec<Parents> CODEC = RecordCodecBuilder.create(i -> i.group(
			Genome.CODEC.fieldOf("mother").forGetter(Parents::mother),
			Genome.CODEC.fieldOf("father").forGetter(Parents::father)
		).apply(i, Parents::new));
	}
}
