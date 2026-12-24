package org.devines.cheloniculture.genetics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Immutable genome stored on a turtle.
 *
 * @param traits the filled gene slots ({@link Trait} ids); empty slots are simply absent
 * @param bred   whether this turtle came out of Cheloniculture's egg pipeline (wild turtles are never despawned)
 */
public record Genome(String type, List<String> traits, Map<String, Float> values, boolean bred) {
	public static final int ADULT_AGE_TICKS = 24_000, BREED_COOLDOWN_TICKS = 6000;
	/** Armor points per level of the armor gene. */
	public static final double ARMOR_PER_LEVEL = 0.4;

	/** Old saves load here: removed types read as green, unknown slot genes are dropped, "vitality" is now health. */
	public Genome {
		if (!TurtleTypes.exists(type)) type = TurtleTypes.GREEN.id();
		traits = traits.stream().filter(s -> Trait.byId(s) != null).distinct().limit(Trait.MAX_SLOTS).toList();
		if (values.containsKey("vitality")) {
			Map<String, Float> v = new LinkedHashMap<>(values);
			v.putIfAbsent(Gene.HEALTH.id(), v.remove("vitality"));
			v.remove("vitality");
			values = Map.copyOf(v);
		}
	}

	/**
	 * Slots are saved as "genes". Saves from before the 18 slot genes have "traits" instead, mapped by {@link #migrate};
	 * the two names matter because the old and new sets both have a "sluggish" that means different things.
	 */
	public static final Codec<Genome> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.fieldOf("type").forGetter(Genome::type),
		Codec.STRING.listOf().optionalFieldOf("genes").forGetter(g -> Optional.of(g.traits())),
		Codec.STRING.listOf().optionalFieldOf("traits").forGetter(g -> Optional.empty()),
		Codec.unboundedMap(Codec.STRING, Codec.FLOAT).fieldOf("values").forGetter(Genome::values),
		Codec.BOOL.optionalFieldOf("bred", false).forGetter(Genome::bred)
	).apply(i, Genome::load));

	private static Genome load(String type, Optional<List<String>> genes, Optional<List<String>> old, Map<String, Float> values, boolean bred) {
		if (genes.isPresent()) return new Genome(type, genes.get(), values, bred);
		return migrate(type, old.orElse(List.of()), values, bred);
	}

	/**
	 * The 8 old traits become their closest slot gene. Barren is the exception: it only lowered fertility, so it stays a
	 * fertility penalty instead of making somebody's turtle infertile.
	 */
	private static Genome migrate(String type, List<String> old, Map<String, Float> values, boolean bred) {
		List<String> slots = new ArrayList<>();
		Map<String, Float> v = new LinkedHashMap<>(values);
		for (String s : old) {
			Trait t = switch (s) {
				case "brisk" -> Trait.FAST;
				case "sturdy" -> Trait.HEALTHY;
				case "prolific" -> Trait.FERTILE;
				case "quick_grower" -> Trait.BOOSTED;
				case "bountiful" -> Trait.PRODUCTIVE;
				case "sluggish" -> Trait.SLOW;
				case "frail" -> Trait.SICKLY;
				default -> null;
			};
			if (t != null) slots.add(t.id());
			else if (s.equals("barren")) v.merge(Gene.FERTILITY.id(), -3f, (a, b) -> Math.max(0, a + b));
		}
		return new Genome(type, slots, Map.copyOf(v), bred);
	}

	public static Genome of(TurtleType type, List<Trait> traits, Map<Gene, Float> values, boolean bred) {
		Map<String, Float> v = new LinkedHashMap<>();
		for (Gene g : Gene.values()) v.put(g.id(), clamp(values.getOrDefault(g, g.wildLevel), type.floor(g), type.cap(g)));
		return new Genome(type.id(), traits.stream().map(Trait::id).toList(), Map.copyOf(v), bred);
	}

	public TurtleType turtleType() { return TurtleTypes.byId(type); }

	public List<Trait> traitList() { return traits.stream().map(Trait::byId).toList(); }

	public boolean has(Trait t) { return traits.contains(t.id()); }

	/** Stored value of a gene. */
	public float base(Gene g) { return values.getOrDefault(g.id(), g.wildLevel); }

	/** The value within the type's limits. This is what drives gameplay. */
	public float level(Gene g) { return clamp(base(g), turtleType().floor(g), turtleType().cap(g)); }

	public Map<Gene, Float> baseValues() {
		Map<Gene, Float> m = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) m.put(g, base(g));
		return m;
	}

	// ---- effects: gene value, then slot genes on top ---------------------------------------------------------------

	private double factor(Trait up, double upBy, Trait down, double downBy) { return (has(up) ? upBy : 1) * (has(down) ? downBy : 1); }

	/** Movement speed as a multiple of a vanilla turtle's. */
	public double speedFactor() { return Gene.multiplier(level(Gene.SPEED)) * factor(Trait.FAST, 2, Trait.SLOW, 0.5); }

	/** Max health as a multiple of a vanilla turtle's. */
	public double healthFactor() { return Gene.multiplier(level(Gene.HEALTH)) * factor(Trait.HEALTHY, 2, Trait.SICKLY, 0.5); }

	/** Armor points, on top of what the type wears. */
	public double armorPoints(double typeArmor) { return typeArmor + ARMOR_PER_LEVEL * level(Gene.ARMOR) + (has(Trait.ARMORED) ? 4 : 0); }

	/** Hit points per attack. Safe wins over everything, Lethal included. */
	public float attackDamage(float typeDamage) {
		if (has(Trait.SAFE)) return 1;
		return (float) (typeDamage * Gene.multiplier(level(Gene.DAMAGE)) * (has(Trait.LETHAL) ? 2 : 1));
	}

	/** Multiplier on hatching and growing time (below 1 is quicker). */
	public double timeFactor() { return factor(Trait.SLUGGISH, 2, Trait.BOOSTED, 0.5) / Gene.multiplier(level(Gene.GROWTH)); }

	/** How long a hatchling of this genome takes to grow up. */
	public int growTicks() { return (int) Math.round(ADULT_AGE_TICKS * timeFactor()); }

	/** Eggs have no genome of their own yet, so they hatch at the parents' average pace. */
	public static double hatchTimeFactor(Genome mother, Genome father) { return (mother.timeFactor() + father.timeFactor()) / 2; }

	public boolean canBreed() { return !has(Trait.INFERTILE); }

	/** How long after mating before this turtle can breed again. */
	public int breedCooldownTicks() {
		return (int) Math.round(BREED_COOLDOWN_TICKS * (has(Trait.FERTILE) ? 0.5 : 1) / Gene.multiplier(level(Gene.FERTILITY)));
	}

	/** Multiplier on everything dropped when growing up; Unproductive wins over Productive. */
	public int dropMultiplier() { return has(Trait.UNPRODUCTIVE) ? 0 : has(Trait.PRODUCTIVE) ? 2 : 1; }

	/** What a slot gene makes of a turtle's temper; TYPE means its type decides. */
	public enum Temper { TYPE, PASSIVE, NEUTRAL, HOSTILE }

	/** Exactly one temper gene overrides the type's temper. With two or three they cancel out, and the type decides again. */
	public Temper temper() {
		boolean passive = has(Trait.PASSIVE), neutral = has(Trait.NEUTRAL), hostile = has(Trait.HOSTILE);
		if (passive && !neutral && !hostile) return Temper.PASSIVE;
		if (neutral && !passive && !hostile) return Temper.NEUTRAL;
		if (hostile && !passive && !neutral) return Temper.HOSTILE;
		return Temper.TYPE;
	}

	public Genome withBred(boolean b) { return new Genome(type, traits, values, b); }

	public Genome withTraits(List<Trait> slots) { return new Genome(type, slots.stream().map(Trait::id).toList(), values, bred); }

	public static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }
}
