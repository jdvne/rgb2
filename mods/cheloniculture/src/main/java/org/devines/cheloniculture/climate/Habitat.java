package org.devines.cheloniculture.climate;

import org.devines.cheloniculture.genetics.Marker;
import org.devines.cheloniculture.genetics.TurtleType;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Where each turtle type likes to live: its fluid (water, lava or none) and whether it only needs or just prefers it, and its
 * ideal and disliked climates. Pure rules, no world access: {@link Conditions} gathers the surroundings and asks these.
 * Keyed by type id so new types fall back to sensible defaults (sea turtles: prefer water, ideal beach, dislike snow).
 */
public final class Habitat {
	/** What a turtle lives in. {@link #DRY}: no fluid at all (End and flying turtles). */
	public enum Medium { WATER, LAVA, DRY;
		public String langKey() { return "habitat.cheloniculture.medium." + name().toLowerCase(java.util.Locale.ROOT); }
	}

	/** How strongly: a turtle that NEEDS its fluid only breeds, lays, hatches and grows with it; PREFERS just grows and yields better. */
	public enum Need { NEEDS, PREFERS }

	public record Fluid(Medium medium, Need need) {
		public boolean needs() { return need == Need.NEEDS; }
	}

	public record Prefs(Set<ClimateFamily> ideal, Set<ClimateFamily> disliked) {}

	/** Growth speed and drop multiplier in an ideal / neutral / disliked climate. */
	public static final double IDEAL = 1.5, NEUTRAL = 1.0, DISLIKED = 0.5;
	/** Extra multiplier while its preferred fluid is around. */
	public static final double IN_FLUID = 1.25;

	private static final Fluid WATER_PREF = new Fluid(Medium.WATER, Need.PREFERS);
	private static final Map<String, Fluid> FLUIDS = new HashMap<>();
	private static final Map<String, Prefs> CLIMATES = new HashMap<>();

	static {
		for (String id : List.of("lava", "fire", "blazing")) FLUIDS.put(id, new Fluid(Medium.LAVA, Need.NEEDS));
		for (String id : List.of("water", "ice", "guardian")) FLUIDS.put(id, new Fluid(Medium.WATER, Need.NEEDS));
		for (String id : List.of("pegasus", "winged_knight", "winged_ranger", "missile", "mining", "employed")) FLUIDS.put(id, new Fluid(Medium.DRY, Need.PREFERS));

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
		for (String id : List.of("stone", "ore", "industrial", "lapis", "redstone", "copper", "coal", "iron", "diamond", "obsidian"))
			climate(id, Set.of(STONE), Set.of(MUD));
		climate("gold", Set.of(RED_SAND), Set.of(SNOW));
		climate("emerald", Set.of(STONE), Set.of(SAND));
		climate("rainbow", Set.of(GRASS), Set.of(STONE));
		climate("magic", Set.of(MYCELIUM), Set.of(STONE));
		climate("fur", Set.of(SNOW), Set.of(RED_SAND));
		climate("meat", Set.of(GRASS), Set.of(SNOW));
		for (String id : List.of("hostile", "mob", "monster", "barbarian", "warrior", "knight", "ranger")) climate(id, Set.of(PODZOL), Set.of(MYCELIUM));
		climate("undead", Set.of(MUD), Set.of(SAND));
		climate("creeper", Set.of(GRASS), Set.of(MYCELIUM));
		for (String id : List.of("pegasus", "winged_knight", "winged_ranger", "missile")) climate(id, Set.of(STONE), Set.of(MUD));
		for (String id : List.of("neutral", "mount", "large", "small", "mining", "employed")) climate(id, Set.of(GRASS), Set.of(RED_SAND));
	}

	private static void climate(String id, Set<ClimateFamily> ideal, Set<ClimateFamily> disliked) { CLIMATES.put(id, new Prefs(ideal, disliked)); }

	public static Fluid fluid(TurtleType type) {
		Fluid f = FLUIDS.get(type.id());
		if (f != null) return f;
		if (type.has(Marker.NETHER)) return new Fluid(Medium.LAVA, Need.PREFERS);
		if (type.has(Marker.END)) return new Fluid(Medium.DRY, Need.PREFERS);
		return WATER_PREF;
	}

	public static Prefs climate(TurtleType type) {
		Prefs p = CLIMATES.get(type.id());
		if (p != null) return p;
		if (type.has(Marker.NETHER)) return new Prefs(Set.of(ClimateFamily.NETHER), Set.of(ClimateFamily.SNOW));
		if (type.has(Marker.END)) return new Prefs(Set.of(ClimateFamily.END), Set.of(ClimateFamily.NETHER));
		return new Prefs(Set.of(ClimateFamily.SAND), Set.of(ClimateFamily.SNOW));
	}

	/** Lives in lava: fire can't hurt it. */
	public static boolean lavaborne(TurtleType type) { return fluid(type).medium() == Medium.LAVA; }

	/** Needs lava: water and rain hurt it, like a blaze. */
	public static boolean hurtByWater(TurtleType type) { Fluid f = fluid(type); return f.medium() == Medium.LAVA && f.needs(); }

	/**
	 * Can a turtle of this type grow up (nursery) or breed (in the wild) with these fluids around? A turtle that needs a fluid
	 * needs it; only lava dwellers can sit in a lava-filled machine.
	 */
	public static boolean canLiveWith(TurtleType type, Set<Medium> present) {
		Fluid f = fluid(type);
		if (f.needs() && f.medium() != Medium.DRY && !present.contains(f.medium())) return false;
		return !(present.contains(Medium.LAVA) && present.size() == 1 && f.medium() != Medium.LAVA);
	}

	/** Can a parent of this type's eggs hatch here? Eggs aren't bothered by a fluid, only a parent's need for one. */
	public static boolean canHatchWith(TurtleType parent, Set<Medium> present) {
		Fluid f = fluid(parent);
		return !f.needs() || f.medium() == Medium.DRY || present.contains(f.medium());
	}

	public static double climateFactor(TurtleType type, @Nullable ClimateFamily family) {
		if (family == null || family == ClimateFamily.NONE) return NEUTRAL;
		Prefs p = climate(type);
		if (p.ideal().contains(family)) return IDEAL;
		if (p.disliked().contains(family)) return DISLIKED;
		return NEUTRAL;
	}

	/** Growth speed and drop multiplier: climate, times {@link #IN_FLUID} when its preferred fluid is there. */
	public static double factor(TurtleType type, @Nullable ClimateFamily family, Set<Medium> present) {
		Medium m = fluid(type).medium();
		return climateFactor(type, family) * (m != Medium.DRY && present.contains(m) ? IN_FLUID : 1.0);
	}

	/** {@code count * factor}, the fraction rolled: 3 at 0.5 is 1 or 2 (half the time each). */
	public static int scale(int count, double factor, net.minecraft.util.math.random.Random random) {
		double v = count * factor;
		int whole = (int) Math.floor(v);
		return whole + (random.nextDouble() < v - whole ? 1 : 0);
	}

	public static EnumSet<Medium> only(Medium m) { return EnumSet.of(m); }

	private Habitat() {}
}
