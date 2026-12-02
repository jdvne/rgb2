package org.devines.cheloniculture.genetics;

import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry of turtle types plus the breeding tree (cross recipes and mutations). Tune the tree here. */
public final class TurtleTypes {
	private static final Map<String, TurtleType> ALL = new LinkedHashMap<>();

	public static final TurtleType GREEN = reg("green", 0xFFFFFF, false, null, Map.of());
	public static final TurtleType RED = reg("red", 0xE23B3B, false, null, Map.of());
	public static final TurtleType YELLOW = reg("yellow", 0xF5C92E, false, null, Map.of());
	public static final TurtleType BLUE = reg("blue", 0x3559D8, false, null, Map.of());
	public static final TurtleType SOFT = reg("soft", 0xF2A07A, false, null, Map.of());
	public static final TurtleType BRITTLE = reg("brittle", 0x9DC9A0, false, null, Map.of());
	public static final TurtleType HARD = reg("hard", 0x8A55B5, false, null, Map.of());
	public static final TurtleType NATURE = reg("nature", 0x2FAE4E, false, null, Map.of());
	public static final TurtleType MAGIC = reg("magic", 0xC04FD0, false, null, Map.of());
	public static final TurtleType INDUSTRIAL = reg("industrial", 0x6B6F78, false, null, Map.of());
	public static final TurtleType DIRT = reg("dirt", 0x8A5F3C, false, Identifier.of("minecraft", "dirt"), Map.of());
	public static final TurtleType MOSS = reg("moss", 0x59702D, false, Identifier.of("minecraft", "moss_block"), Map.of());
	public static final TurtleType GRAVEL = reg("gravel", 0x8C8681, false, Identifier.of("minecraft", "gravel"), Map.of());
	public static final TurtleType SAND = reg("sand", 0xDDCF9F, false, Identifier.of("minecraft", "sand"), Map.of());
	public static final TurtleType STONE = reg("stone", 0x7F7F7F, false, Identifier.of("minecraft", "cobblestone"), Map.of());

	/** Unordered parent pair -> child type, with a base chance (before the mutation multiplier). */
	public record Cross(TurtleType a, TurtleType b, TurtleType result, double chance) {
		boolean matches(TurtleType x, TurtleType y) { return (a == x && b == y) || (a == y && b == x); }
	}

	/** A turtle of type {@code from} can spontaneously produce {@code to}. */
	public record Mutation(TurtleType from, TurtleType to, double chance) {}

	/** The friend group's breeding tree (v1). Crosses sharing a parent pair are exclusive slices of one roll. */
	public static final List<Cross> CROSSES = List.of(
		new Cross(GREEN, GREEN, RED, 0.083),
		new Cross(GREEN, GREEN, YELLOW, 0.083),
		new Cross(GREEN, GREEN, BLUE, 0.083),
		new Cross(RED, YELLOW, SOFT, 0.5),
		new Cross(BLUE, YELLOW, BRITTLE, 0.5),
		new Cross(BLUE, RED, HARD, 0.3),
		new Cross(SOFT, BLUE, NATURE, 0.4),
		new Cross(BRITTLE, YELLOW, MAGIC, 0.4),
		new Cross(HARD, RED, INDUSTRIAL, 0.4),
		new Cross(NATURE, SOFT, DIRT, 0.25),
		new Cross(NATURE, DIRT, MOSS, 0.25),
		new Cross(HARD, DIRT, GRAVEL, 0.25),
		new Cross(GRAVEL, INDUSTRIAL, SAND, 0.25),
		new Cross(GRAVEL, HARD, STONE, 0.25)
	);

	/** None in the current tree. */
	public static final List<Mutation> MUTATIONS = List.of();

	/** One edge of the breeding tree. {@code b} is null for a mutation (the other parent can be anything). */
	public record Route(TurtleType a, @Nullable TurtleType b, TurtleType result, double chance) {
		public boolean mutation() { return b == null; }
		public boolean uses(TurtleType t) { return a == t || b == t; }
	}

	/** Every way to get a new type: crosses first, then mutations. */
	public static List<Route> routes() {
		List<Route> out = new ArrayList<>();
		for (Cross c : CROSSES) out.add(new Route(c.a(), c.b(), c.result(), c.chance()));
		for (Mutation m : MUTATIONS) out.add(new Route(m.from(), null, m.to(), m.chance()));
		return out;
	}

	/** Breeding steps from a green turtle: 0 for green, otherwise one more than the deepest parent of its shortest route. */
	public static int generation(TurtleType type) {
		Map<TurtleType, Integer> gen = new LinkedHashMap<>();
		gen.put(GREEN, 0);
		for (boolean changed = true; changed; ) {
			changed = false;
			for (Route r : routes()) {
				if (!gen.containsKey(r.a()) || (r.b() != null && !gen.containsKey(r.b()))) continue;
				int g = 1 + Math.max(gen.get(r.a()), r.b() == null ? 0 : gen.get(r.b()));
				if (g < gen.getOrDefault(r.result(), Integer.MAX_VALUE)) { gen.put(r.result(), g); changed = true; }
			}
		}
		return gen.getOrDefault(type, 0);
	}

	private static TurtleType reg(String id, int tint, boolean harmful, @Nullable Identifier drop, Map<Gene, Float> caps) {
		TurtleType t = new TurtleType(id, tint, harmful, drop, caps);
		ALL.put(id, t);
		return t;
	}

	public static TurtleType byId(String id) { return ALL.getOrDefault(id, GREEN); }

	public static boolean exists(String id) { return ALL.containsKey(id); }

	public static List<String> ids() { return new ArrayList<>(ALL.keySet()); }

	public static List<TurtleType> all() { return new ArrayList<>(ALL.values()); }

	private TurtleTypes() {}
}
