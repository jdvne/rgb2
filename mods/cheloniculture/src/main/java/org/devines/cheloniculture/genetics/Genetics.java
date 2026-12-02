package org.devines.cheloniculture.genetics;

import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All the inheritance rules. Pure functions of (parents, random) so they are trivially testable. */
public final class Genetics {
	/** Std-dev of the per-gene noise added to the parents' mean. */
	static final double VALUE_NOISE = 0.6;
	/** Chance per gene of a large mutation, and its std-dev. */
	static final double VALUE_MUTATION_CHANCE = 0.10, VALUE_MUTATION_SIZE = 1.5;
	/** Chance per hatchling to gain a brand new random trait (before the mutation multiplier). */
	static final double TRAIT_GAIN_CHANCE = 0.08;
	static final double TRAIT_INHERIT_CHANCE = 0.5;

	/** A wild/unknown turtle: base type, values scattered around the average so selective breeding has material. */
	public static Genome wild(TurtleType type, Random random) {
		Map<Gene, Float> v = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) v.put(g, (float) (Gene.WILD_AVERAGE + random.nextGaussian() * 1.0));
		return Genome.of(type, List.of(), v, false);
	}

	/**
	 * How genes are passed down (not mutated): how far values scatter around the parents' mean, and how likely each parental
	 * trait is to be passed on. The incubator's Gene Catalyst / Genetic Stabilizer potions pick one of these.
	 * Mutations (new types, new traits, big value jumps) are deliberately independent of this.
	 */
	public record Inheritance(double valueSpread, double traitPassChance) {
		public static final Inheritance NORMAL = new Inheritance(1.0, TRAIT_INHERIT_CHANCE);
		public static final Inheritance CATALYZED = new Inheritance(2.5, TRAIT_INHERIT_CHANCE);
		public static final Inheritance STABILIZED = new Inheritance(0.2, 0.9);
	}

	public static Genome breed(Genome a, Genome b, Random random) { return breed(a, b, random, 1.0, Inheritance.NORMAL); }

	/** Roll one offspring. {@code mutationMultiplier} scales every cross/mutation/trait-gain chance (reserved for future machines). */
	public static Genome breed(Genome a, Genome b, Random random, double mutationMultiplier) {
		return breed(a, b, random, mutationMultiplier, Inheritance.NORMAL);
	}

	public static Genome breed(Genome a, Genome b, Random random, double mutationMultiplier, Inheritance inheritance) {
		TurtleType type = rollType(a.turtleType(), b.turtleType(), random, mutationMultiplier);

		Map<Gene, Float> values = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) {
			double v = (a.base(g) + b.base(g)) / 2.0 + random.nextGaussian() * VALUE_NOISE * inheritance.valueSpread();
			if (random.nextDouble() < VALUE_MUTATION_CHANCE * mutationMultiplier) v += random.nextGaussian() * VALUE_MUTATION_SIZE;
			values.put(g, (float) v);
		}

		Set<Trait> traits = new LinkedHashSet<>();
		for (Genome p : List.of(a, b)) for (Trait t : p.traitList()) if (random.nextDouble() < inheritance.traitPassChance()) traits.add(t);
		if (random.nextDouble() < TRAIT_GAIN_CHANCE * mutationMultiplier) traits.add(Trait.values()[random.nextInt(Trait.values().length)]);
		List<Trait> slots = new ArrayList<>(traits);
		while (slots.size() > Trait.MAX_SLOTS) slots.remove(random.nextInt(slots.size()));

		return Genome.of(type, slots, values, true);
	}

	/** Exact offspring type distribution for a parent pair; mirrors {@link #rollType} (same order of rolls). */
	public static java.util.Map<TurtleType, Double> typeOdds(TurtleType a, TurtleType b, double mult) {
		java.util.Map<TurtleType, Double> out = new java.util.LinkedHashMap<>();
		double scale = crossScale(a, b, mult);
		double left = 1.0;
		for (TurtleTypes.Cross c : TurtleTypes.CROSSES) {
			if (!c.matches(a, b)) continue;
			double p = c.chance() * mult * scale;
			out.merge(c.result(), p, Double::sum);
			left -= p;
		}
		for (TurtleTypes.Mutation m : TurtleTypes.MUTATIONS) {
			if (m.from() != a && m.from() != b) continue;
			double p = left * Math.min(1.0, m.chance() * mult);
			out.merge(m.to(), p, Double::sum);
			left -= p;
		}
		out.merge(a, left / 2, Double::sum);
		out.merge(b, left / 2, Double::sum);
		return out;
	}

	/** 0 if the pair has no cross; below 1 only when a multiplier pushes the pair's crosses past 100% in total. */
	private static double crossScale(TurtleType a, TurtleType b, double mult) {
		double total = 0;
		for (TurtleTypes.Cross c : TurtleTypes.CROSSES) if (c.matches(a, b)) total += c.chance() * mult;
		return total == 0 ? 0 : Math.min(1.0, 1.0 / total);
	}

	static TurtleType rollType(TurtleType a, TurtleType b, Random random, double mult) {
		TurtleType base = random.nextBoolean() ? a : b;
		double scale = crossScale(a, b, mult);
		if (scale > 0) {
			double roll = random.nextDouble();
			for (TurtleTypes.Cross c : TurtleTypes.CROSSES) {
				if (!c.matches(a, b)) continue;
				roll -= c.chance() * mult * scale;
				if (roll < 0) return c.result();
			}
		}
		for (TurtleTypes.Mutation m : TurtleTypes.MUTATIONS) {
			if ((m.from() == a || m.from() == b) && random.nextDouble() < m.chance() * mult) return m.to();
		}
		return base;
	}

	private Genetics() {}
}
