package org.devines.cheloniculture.genetics;

import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** All the inheritance rules. Pure functions of (parents, random) so they are trivially testable. */
public final class Genetics {
	/** Std-dev of the per-gene noise added to the parents' mean. */
	static final double VALUE_NOISE = 0.6;
	/** Chance per gene of a large mutation, and its std-dev. */
	static final double VALUE_MUTATION_CHANCE = 0.10, VALUE_MUTATION_SIZE = 1.5;
	/** Chance per hatchling that one slot mutates (before the mutation multiplier). */
	public static final double SLOT_MUTATION_CHANCE = 0.05;

	/** A wild/unknown turtle: base type, values scattered around the average so selective breeding has material. */
	public static Genome wild(TurtleType type, Random random) {
		Map<Gene, Float> v = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) v.put(g, (float) (g.wildLevel + random.nextGaussian() * g.wildSpread));
		return Genome.of(type, List.of(), v, false);
	}

	/** How far a nest parent's values scatter around the wild average (every gene, damage and armor included). */
	public static final double NEST_VALUE_SPREAD = 2.0;
	/** Chance a nest parent has 0, 1, 2, 3 filled slots. */
	public static final double[] NEST_SLOT_ODDS = {0.15, 0.40, 0.30, 0.15};

	/**
	 * A parent of a clutch found in the wild (nest and ruin eggs): like {@link #wild}, but its values scatter much more and
	 * it carries a few random slot genes, so what hatches is worth scanning.
	 */
	public static Genome wildNest(TurtleType type, Random random) {
		Map<Gene, Float> v = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) v.put(g, (float) (g.wildLevel + random.nextGaussian() * NEST_VALUE_SPREAD));
		int count = 0;
		for (double roll = random.nextDouble(); count < NEST_SLOT_ODDS.length - 1 && (roll -= NEST_SLOT_ODDS[count]) >= 0; ) count++;
		List<Trait> options = new ArrayList<>(List.of(Trait.values()));
		List<Trait> slots = new ArrayList<>();
		for (int i = 0; i < count; i++) slots.add(options.remove(random.nextInt(options.size())));
		return Genome.of(type, slots, v, false);
	}

	/**
	 * How genes are passed down (not mutated): how far values scatter around the parents' mean, and how much likelier a
	 * parent's filled slot is to be drawn than an empty one. The Turtle Tank's Gene Catalyst / Genetic Stabilizer potions
	 * pick one of these when a pair breeds, and the clutch carries it to where its eggs hatch, which is when genes are
	 * rolled. Mutations (new types, slot mutations, big value jumps) are deliberately independent of this.
	 */
	public enum Inheritance implements net.minecraft.util.StringIdentifiable {
		NORMAL(1.0, 1), CATALYZED(2.5, 1), STABILIZED(0.2, 4);

		public static final com.mojang.serialization.Codec<Inheritance> CODEC = net.minecraft.util.StringIdentifiable.createCodec(Inheritance::values);
		private final double valueSpread, geneWeight;

		Inheritance(double valueSpread, double geneWeight) {
			this.valueSpread = valueSpread;
			this.geneWeight = geneWeight;
		}

		public double valueSpread() { return valueSpread; }
		public double geneWeight() { return geneWeight; }

		/** What the potion does, for tooltips and status lines. */
		public String langKey() { return "inheritance.cheloniculture." + asString(); }

		@Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
	}

	public static Genome breed(Genome a, Genome b, Random random) { return breed(a, b, random, 1.0, Inheritance.NORMAL); }

	/** Roll one offspring. {@code mutationMultiplier} scales every cross/mutation chance (reserved for future machines). */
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

		return Genome.of(type, inheritSlots(a, b, random, mutationMultiplier, inheritance), values, true);
	}

	/**
	 * The child's slots are a random draw from the pool of both parents' slots, five each, empty ones included. A gene the
	 * child already holds is skipped, so there are no duplicates. Then, rarely, one slot mutates into any gene the child
	 * lacks, or into an empty slot.
	 */
	static List<Trait> inheritSlots(Genome a, Genome b, Random random, double mutationMultiplier, Inheritance inheritance) {
		List<Trait> pool = new ArrayList<>(); // null = an empty slot
		for (Genome p : List.of(a, b)) {
			List<Trait> own = p.traitList();
			for (int i = 0; i < Trait.MAX_SLOTS; i++) pool.add(i < own.size() ? own.get(i) : null);
		}
		List<Trait> slots = new ArrayList<>();
		while (slots.size() < Trait.MAX_SLOTS && !pool.isEmpty()) {
			double total = 0;
			for (Trait t : pool) total += t == null ? 1 : inheritance.geneWeight();
			double roll = random.nextDouble() * total;
			int i = 0;
			while (i < pool.size() - 1 && (roll -= pool.get(i) == null ? 1 : inheritance.geneWeight()) >= 0) i++;
			Trait drawn = pool.remove(i);
			if (drawn == null || !slots.contains(drawn)) slots.add(drawn);
		}
		while (slots.size() < Trait.MAX_SLOTS) slots.add(null);

		if (random.nextDouble() < SLOT_MUTATION_CHANCE * mutationMultiplier) {
			int slot = random.nextInt(Trait.MAX_SLOTS);
			List<Trait> options = new ArrayList<>();
			if (slots.get(slot) != null) options.add(null);
			for (Trait t : Trait.values()) if (!slots.contains(t)) options.add(t);
			slots.set(slot, options.get(random.nextInt(options.size())));
		}
		slots.removeIf(java.util.Objects::isNull);
		return slots;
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
