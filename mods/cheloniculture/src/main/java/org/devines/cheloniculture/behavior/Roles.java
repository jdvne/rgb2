package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.Set;

/** Which types do what. Damage is in half hearts, before the damage gene and slot genes. */
public final class Roles {
	/** Attack players on sight. */
	private static final Set<TurtleType> HOSTILE = Set.of(TurtleTypes.HOSTILE, TurtleTypes.MONSTER, TurtleTypes.UNDEAD, TurtleTypes.GUARDIAN,
		TurtleTypes.WITHER, TurtleTypes.BLAZING, TurtleTypes.CRYING, TurtleTypes.CREEPER);
	/** Tamed with kelp and fight for their owner like a dog. */
	private static final Set<TurtleType> COMBAT = Set.of(TurtleTypes.BARBARIAN, TurtleTypes.WARRIOR, TurtleTypes.KNIGHT, TurtleTypes.RANGER,
		TurtleTypes.WINGED_KNIGHT, TurtleTypes.WINGED_RANGER);

	public static TurtleType of(TurtleEntity t) {
		Genome g = TurtleHooks.genomeOf(t);
		return g == null ? TurtleTypes.GREEN : g.turtleType();
	}

	public static boolean hostile(TurtleType type) { return HOSTILE.contains(type); }

	public static boolean combat(TurtleType type) { return COMBAT.contains(type); }

	/** Kelp wins their loyalty: the fighters, and the missile turtle. */
	public static boolean tameable(TurtleType type) { return combat(type) || type == TurtleTypes.MISSILE; }

	public static boolean ranged(TurtleType type) { return type == TurtleTypes.RANGER || type == TurtleTypes.WINGED_RANGER; }

	public static boolean flies(TurtleType type) {
		return type == TurtleTypes.PEGASUS || type == TurtleTypes.WINGED_KNIGHT || type == TurtleTypes.WINGED_RANGER || type == TurtleTypes.MISSILE;
	}

	public static boolean rideable(TurtleType type) { return type == TurtleTypes.MOUNT || type == TurtleTypes.PEGASUS; }

	public static float damage(TurtleType type) {
		if (type == TurtleTypes.BARBARIAN) return 2; // tier 1: one heart
		if (type == TurtleTypes.WARRIOR) return 4;
		if (type == TurtleTypes.KNIGHT || type == TurtleTypes.WINGED_KNIGHT) return 6;
		if (ranged(type)) return 4;
		if (type == TurtleTypes.WITHER || type == TurtleTypes.GUARDIAN) return 5;
		return 2; // basic turtles: one heart
	}

	public static float armor(TurtleType type) {
		if (type == TurtleTypes.KNIGHT || type == TurtleTypes.WINGED_KNIGHT) return 10;
		return type == TurtleTypes.WARRIOR ? 4 : 0;
	}

	private Roles() {}
}
