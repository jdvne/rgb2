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
		TurtleTypes.WITHER, TurtleTypes.BLAZING, TurtleTypes.CRYING, TurtleTypes.CREEPER, TurtleTypes.ARTHROPOD);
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

	/** Of the hostile types, the ones that are neutral in light, like a spider. */
	public static boolean calmInLight(TurtleType type) { return type == TurtleTypes.ARTHROPOD; }

	/** Goes up walls like a spider. */
	public static boolean climbs(TurtleType type) { return type == TurtleTypes.ARTHROPOD; }

	public static boolean rideable(TurtleType type) { return type == TurtleTypes.MOUNT || type == TurtleTypes.PEGASUS; }

	public static float damage(TurtleType type) {
		if (type == TurtleTypes.BARBARIAN) return 2; // tier 1: one heart
		if (type == TurtleTypes.WARRIOR) return 4;
		if (type == TurtleTypes.KNIGHT || type == TurtleTypes.WINGED_KNIGHT) return 6;
		if (ranged(type)) return 4;
		if (type == TurtleTypes.GUARDIAN) return 5; // a slow beam, so it hits hard
		if (type == TurtleTypes.WITHER) return 3; // plus the wither effect
		return 2; // basic turtles: one heart
	}

	/** The most a wither turtle's bite can do, whatever its damage genes say (the wither effect comes on top). */
	public static final float WITHER_MAX_HIT = 4;
	/** How long its bite withers you (ticks): Wither I, about one heart. */
	public static final int WITHER_TICKS = 50;

	/** One hit, after the damage gene and slot genes. */
	public static float hit(TurtleType type, Genome genome) {
		float damage = genome.attackDamage(damage(type));
		return type == TurtleTypes.WITHER ? Math.min(damage, WITHER_MAX_HIT) : damage;
	}

	/** Guardian turtles fire a charged beam instead of biting. */
	public static boolean beam(TurtleType type) { return type == TurtleTypes.GUARDIAN; }

	/** Armor points: the fighters wear it; the mineral turtles have shells as hard as what they are made of (a small buff). */
	public static float armor(TurtleType type) {
		if (type == TurtleTypes.KNIGHT || type == TurtleTypes.WINGED_KNIGHT) return 10;
		if (type == TurtleTypes.WARRIOR) return 4;
		if (type == TurtleTypes.OBSIDIAN || type == TurtleTypes.ANCIENT_DEBRIS) return 7;
		if (type == TurtleTypes.DIAMOND) return 6;
		if (type == TurtleTypes.IRON || type == TurtleTypes.EMERALD) return 4;
		if (type == TurtleTypes.HARD || type == TurtleTypes.ORE || type == TurtleTypes.COPPER || type == TurtleTypes.GOLD
			|| type == TurtleTypes.QUARTZ || type == TurtleTypes.END_STONE) return 3;
		if (type == TurtleTypes.STONE || type == TurtleTypes.INDUSTRIAL || type == TurtleTypes.LAPIS || type == TurtleTypes.REDSTONE
			|| type == TurtleTypes.NETHERRACK || type == TurtleTypes.ICE) return 2;
		if (type == TurtleTypes.WOODEN || type == TurtleTypes.NETHER_WOOD || type == TurtleTypes.GRAVEL || type == TurtleTypes.COAL) return 1;
		return 0;
	}

	/** Max health is multiplied by this, on top of the health gene: the World turtle is a mountain. */
	public static float health(TurtleType type) { return type == TurtleTypes.WORLD ? 10 : 1; }

	/** Damage taken is multiplied by this: knights shrug off a fifth of every hit, like Resistance I, on top of their armor. */
	public static float damageTaken(TurtleType type) { return type == TurtleTypes.KNIGHT || type == TurtleTypes.WINGED_KNIGHT ? 0.8f : 1f; }

	private Roles() {}
}
