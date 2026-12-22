package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Genome;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A fight to the death between two turtles, only ever started by a player with the goading rod. The state is not saved:
 * reloading the world, tagging either turtle, separating them or waiting it out ends the fight.
 */
public final class Duel {
	/** How close the two must be to start (side to side, in blocks), and how long a fight may last (longer for the very healthy). */
	public static final int RANGE = 12, TIMEOUT = 20 * 90;
	private static final int BREAK_RANGE = 24;

	public record State(UUID opponent, long until) {}

	/** Why these two, each fine to goad, make no fight (a message key suffix), or null. Two Passive turtles would just sit there. */
	@Nullable
	public static String mismatch(TurtleEntity a, TurtleEntity b) { return passive(a) && passive(b) ? "passive" : null; }

	private static boolean passive(TurtleEntity t) {
		Genome g = TurtleHooks.genomeOf(t);
		return g != null && g.temper() == Genome.Temper.PASSIVE;
	}

	/** Every type may be goaded. A Passive one can be the target but never hits back. Why this turtle may not be made to fight (a message key suffix), or null if it may. */
	@Nullable
	public static String refusal(TurtleEntity t, PlayerEntity player) {
		if (t.isBaby()) return "baby";
		if (TurtleHooks.isTagged(t)) return "tagged";
		UUID owner = Loyalty.owner(t);
		if (owner != null && !owner.equals(player.getUuid())) return "not_yours";
		if (Saddles.isSaddled(t) || Pack.has(t) || Miner.equipped(t) || t.isLeashed() || t.hasPassengers()) return "kept";
		if (Loyalty.sitting(t)) return "sitting";
		return null;
	}

	/** Callers check {@link #refusal} for both and {@link #mismatch} first. */
	public static void start(TurtleEntity a, TurtleEntity b) {
		stop(a);
		stop(b);
		long until = a.getWorld().getTime() + Math.max(TIMEOUT, (long) (20 * Math.max(a.getMaxHealth(), b.getMaxHealth())));
		a.setAttached(ModAttachments.DUEL, new State(b.getUuid(), until));
		b.setAttached(ModAttachments.DUEL, new State(a.getUuid(), until));
	}

	/** End this turtle's fight, and its opponent's side of it. */
	public static void stop(TurtleEntity t) {
		State s = t.removeAttached(ModAttachments.DUEL);
		if (s == null || !(t.getWorld() instanceof ServerWorld world)) return;
		if (world.getEntity(s.opponent()) instanceof TurtleEntity other) {
			State back = other.getAttached(ModAttachments.DUEL);
			if (back != null && back.opponent().equals(t.getUuid())) other.removeAttached(ModAttachments.DUEL);
		}
	}

	public static boolean dueling(TurtleEntity t) { return t.hasAttached(ModAttachments.DUEL); }

	/** Whom this turtle is fighting, ending the fight if it is no longer a wanted one. */
	@Nullable
	public static TurtleEntity opponent(TurtleEntity t) {
		State s = t.getAttached(ModAttachments.DUEL);
		if (s == null || !(t.getWorld() instanceof ServerWorld world)) return null;
		if (world.getEntity(s.opponent()) instanceof TurtleEntity other && other.isAlive() && t.isAlive() && world.getTime() < s.until()
				&& !TurtleHooks.isTagged(t) && !TurtleHooks.isTagged(other) && Combat.gap(t, other) < BREAK_RANGE) {
			State back = other.getAttached(ModAttachments.DUEL);
			if (back != null && back.opponent().equals(t.getUuid())) return other;
		}
		stop(t);
		return null;
	}

	/** The turtle blowing up right now, and its duel rival (null outside a duel). It is already gone, so its state no longer says. */
	@Nullable private static TurtleEntity bomber, bombed;

	/** Run an exploding turtle's blast: in a duel it hurts no turtle but the rival. */
	public static void blast(TurtleEntity t, @Nullable TurtleEntity rival, Runnable explosion) {
		bomber = t;
		bombed = rival;
		try { explosion.run(); } finally { bomber = bombed = null; }
	}

	/** A dueling turtle hurts no turtle but its rival (stray arrows, blasts). */
	public static boolean spares(TurtleEntity attacker, TurtleEntity victim) {
		if (attacker == bomber) return bombed != null && bombed != victim;
		return dueling(attacker) && opponent(attacker) != victim;
	}

	private Duel() {}
}
