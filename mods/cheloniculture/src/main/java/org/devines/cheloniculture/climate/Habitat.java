package org.devines.cheloniculture.climate;

import org.devines.cheloniculture.genetics.Marker;
import org.devines.cheloniculture.genetics.TurtleType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where each turtle type likes to live: its ideal and disliked climates. Pure rules, no world access: {@link Conditions}
 * gathers the surroundings (the real biome in the wild, the sample in a climate machine) and asks these. Keyed by type id so
 * new types fall back to sensible defaults (sea turtles: ideal beach, dislike snow).
 */
public final class Habitat {
	public record Prefs(Set<ClimateFamily> ideal, Set<ClimateFamily> disliked) {}

	/** Growth/hatch speed and drop multiplier in an ideal / neutral / disliked climate. */
	public static final double IDEAL = 1.5, NEUTRAL = 1.0, DISLIKED = 0.5;

	private static final Map<String, Prefs> CLIMATES = new HashMap<>();

	static {
		ClimateFamily SAND = ClimateFamily.SAND, RED_SAND = ClimateFamily.RED_SAND, GRASS = ClimateFamily.GRASS, PODZOL = ClimateFamily.PODZOL,
			SNOW = ClimateFamily.SNOW, MUD = ClimateFamily.MUD, STONE = ClimateFamily.STONE, MYCELIUM = ClimateFamily.MYCELIUM,
			NETHER = ClimateFamily.NETHER;
		climate("ice", Set.of(SNOW), Set.of(NETHER, RED_SAND));
		climate("water", Set.of(SAND), Set.of(NETHER));
		climate("guardian", Set.of(SAND), Set.of(RED_SAND));
		climate("dirt", Set.of(GRASS), Set.of(SAND));
		climate("moss", Set.of(MUD), Set.of(RED_SAND));
		climate("nature", Set.of(GRASS), Set.of(STONE));
		climate("wooden", Set.of(GRASS, PODZOL), Set.of(SAND, RED_SAND));
		climate("gravel", Set.of(STONE), Set.of(MUD));
		climate("clay", Set.of(MUD), Set.of(RED_SAND));
		climate("slime", Set.of(MUD), Set.of(SNOW));
		for (String id : List.of("stone", "ore", "industrial", "lapis", "redstone", "copper", "coal", "iron", "diamond", "obsidian"))
			climate(id, Set.of(STONE), Set.of(MUD));
		climate("gold", Set.of(RED_SAND), Set.of(SNOW));
		climate("emerald", Set.of(STONE), Set.of(SAND));
		climate("rainbow", Set.of(GRASS), Set.of(STONE));
		climate("magic", Set.of(MYCELIUM), Set.of(STONE));
		climate("fur", Set.of(SNOW), Set.of(RED_SAND));
		climate("meat", Set.of(GRASS), Set.of(SNOW));
		for (String id : List.of("hostile", "mob", "monster", "arthropod", "barbarian", "warrior", "knight", "ranger")) climate(id, Set.of(PODZOL), Set.of(MYCELIUM));
		climate("undead", Set.of(MUD), Set.of(SAND));
		climate("creeper", Set.of(GRASS), Set.of(MYCELIUM));
		for (String id : List.of("pegasus", "winged_knight", "winged_ranger", "missile")) climate(id, Set.of(STONE), Set.of(MUD));
		for (String id : List.of("neutral", "mount", "large", "small", "mining", "employed")) climate(id, Set.of(GRASS), Set.of(RED_SAND));
		climate("farmer", Set.of(GRASS), Set.of(SAND)); // where crops grow; nothing does in a desert
	}

	private static void climate(String id, Set<ClimateFamily> ideal, Set<ClimateFamily> disliked) { CLIMATES.put(id, new Prefs(ideal, disliked)); }

	public static Prefs climate(TurtleType type) {
		Prefs p = CLIMATES.get(type.id());
		if (p != null) return p;
		if (type.has(Marker.NETHER)) return new Prefs(Set.of(ClimateFamily.NETHER), Set.of(ClimateFamily.SNOW));
		if (type.has(Marker.END)) return new Prefs(Set.of(ClimateFamily.END), Set.of(ClimateFamily.NETHER));
		return new Prefs(Set.of(ClimateFamily.SAND), Set.of(ClimateFamily.SNOW));
	}

	public static double climateFactor(TurtleType type, @Nullable ClimateFamily family) {
		if (family == null || family == ClimateFamily.NONE) return NEUTRAL;
		Prefs p = climate(type);
		if (p.ideal().contains(family)) return IDEAL;
		if (p.disliked().contains(family)) return DISLIKED;
		return NEUTRAL;
	}

	/** Growth speed, hatch speed and drop multiplier for this type in this climate. */
	public static double factor(TurtleType type, @Nullable ClimateFamily family) { return climateFactor(type, family); }

	/** {@code count * factor}, the fraction rolled: 3 at 0.5 is 1 or 2 (half the time each). */
	public static int scale(int count, double factor, net.minecraft.util.math.random.Random random) {
		double v = count * factor;
		int whole = (int) Math.floor(v);
		return whole + (random.nextDouble() < v - whole ? 1 : 0);
	}

	private Habitat() {}
}
