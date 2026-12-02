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
	public static final TurtleType SANDY = reg("sandy", 0xE8CC8C, false, null, Map.of());
	public static final TurtleType MOSSY = reg("mossy", 0x7FA05A, false, null, Map.of());
	public static final TurtleType SICKLY = reg("sickly", 0xC4CC7A, true, null, Map.of(Gene.VITALITY, 3f, Gene.GROWTH, 4f));
	public static final TurtleType COPPER = reg("copper", 0xE6915F, false, Identifier.of("minecraft", "raw_copper"), Map.of());
	public static final TurtleType RUBY = reg("ruby", 0xE8344F, false, Identifier.of("cheloniculture", "raw_ruby"), Map.of());
	public static final TurtleType OBSIDIAN = reg("obsidian", 0x5B4B8C, false, Identifier.of("cheloniculture", "raw_obsidian"), Map.of(Gene.SPEED, 3f));

	/** Unordered parent pair -> child type, with a base chance (before the mutation multiplier). */
	public record Cross(TurtleType a, TurtleType b, TurtleType result, double chance) {
		boolean matches(TurtleType x, TurtleType y) { return (a == x && b == y) || (a == y && b == x); }
	}

	/** A turtle of type {@code from} can spontaneously produce {@code to}. */
	public record Mutation(TurtleType from, TurtleType to, double chance) {}

	public static final List<Cross> CROSSES = List.of(
		new Cross(SANDY, MOSSY, COPPER, 0.25),
		new Cross(RUBY, MOSSY, OBSIDIAN, 0.15)
	);

	public static final List<Mutation> MUTATIONS = List.of(
		new Mutation(GREEN, SANDY, 0.06),
		new Mutation(GREEN, MOSSY, 0.06),
		new Mutation(GREEN, SICKLY, 0.03),
		new Mutation(COPPER, RUBY, 0.04)
	);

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
