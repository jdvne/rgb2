package org.devines.cheloniculture.genetics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable genome stored on a turtle.
 *
 * @param bred whether this turtle came out of Cheloniculture's egg pipeline (wild turtles are never despawned)
 */
public record Genome(String type, List<String> traits, Map<String, Float> values, boolean bred) {
	/** Types removed from the tree (old saves) read as green. */
	public Genome {
		if (!TurtleTypes.exists(type)) type = TurtleTypes.GREEN.id();
	}

	public static final Codec<Genome> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.fieldOf("type").forGetter(Genome::type),
		Codec.STRING.listOf().fieldOf("traits").forGetter(Genome::traits),
		Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("values").forGetter(Genome::values),
		Codec.BOOL.optionalFieldOf("bred", false).forGetter(Genome::bred)
	).apply(i, Genome::new));

	public static Genome of(TurtleType type, List<Trait> traits, Map<Gene, Float> values, boolean bred) {
		Map<String, Float> v = new java.util.LinkedHashMap<>();
		for (Gene g : Gene.values()) v.put(g.id(), clamp(values.getOrDefault(g, Gene.WILD_AVERAGE), 0, type.cap(g)));
		return new Genome(type.id(), traits.stream().map(Trait::id).toList(), Map.copyOf(v), bred);
	}

	public TurtleType turtleType() { return TurtleTypes.byId(type); }

	public List<Trait> traitList() {
		List<Trait> out = new ArrayList<>();
		for (String s : traits) { Trait t = Trait.byId(s); if (t != null) out.add(t); }
		return out;
	}

	/** Stored (base) level of a gene. */
	public float base(Gene g) { return values.getOrDefault(g.id(), Gene.WILD_AVERAGE); }

	/** Level after trait bonuses, clamped to [0, type cap]. This is what actually drives gameplay. */
	public float level(Gene g) {
		float v = base(g);
		for (Trait t : traitList()) if (t.gene == g) v += t.bonus;
		return clamp(v, 0, turtleType().cap(g));
	}

	public Map<Gene, Float> baseValues() {
		Map<Gene, Float> m = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) m.put(g, base(g));
		return m;
	}

	public Genome withBred(boolean b) { return new Genome(type, traits, values, b); }

	public static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
}
