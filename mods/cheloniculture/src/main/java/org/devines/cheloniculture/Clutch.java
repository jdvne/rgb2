package org.devines.cheloniculture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;

/**
 * Parents of the eggs laid at {@code pos}; every hatchling rolls its own genome from them. {@code mystery} clutches came
 * from a nest or ruin: nobody knows the parents, so they are shown as "???". {@code inheritance}: the tank potion the clutch
 * was bred with, if any.
 */
public record Clutch(long pos, Genome mother, Genome father, long time, boolean mystery, Genetics.Inheritance inheritance) {
	public static final Codec<Clutch> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.LONG.fieldOf("pos").forGetter(Clutch::pos),
		Genome.CODEC.fieldOf("mother").forGetter(Clutch::mother),
		Genome.CODEC.fieldOf("father").forGetter(Clutch::father),
		Codec.LONG.fieldOf("time").forGetter(Clutch::time),
		Codec.BOOL.optionalFieldOf("mystery", false).forGetter(Clutch::mystery),
		Genetics.Inheritance.CODEC.optionalFieldOf("inheritance", Genetics.Inheritance.NORMAL).forGetter(Clutch::inheritance)
	).apply(i, Clutch::new));

	/** What egg items picked up from here carry. */
	public Parents parents() { return new Parents(mother, father, inheritance); }

	/** Mother + the genome of whoever she mated with, stashed on her until she lays; also what an egg item knows of its clutch. */
	public record Parents(Genome mother, Genome father, Genetics.Inheritance inheritance) {
		public static final Codec<Parents> CODEC = RecordCodecBuilder.create(i -> i.group(
			Genome.CODEC.fieldOf("mother").forGetter(Parents::mother),
			Genome.CODEC.fieldOf("father").forGetter(Parents::father),
			Genetics.Inheritance.CODEC.optionalFieldOf("inheritance", Genetics.Inheritance.NORMAL).forGetter(Parents::inheritance)
		).apply(i, Parents::new));

		public Parents(Genome mother, Genome father) { this(mother, father, Genetics.Inheritance.NORMAL); }
	}
}
