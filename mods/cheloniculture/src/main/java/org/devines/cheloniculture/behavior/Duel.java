package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * A fight to the death between two turtles, only ever started by a player with the goading rod. The state is not saved:
 * reloading the world, tagging either turtle, separating them or waiting it out ends the fight.
 */
public final class Duel {
	/** How close the two must be to start, in blocks, and how long a fight may last. */
	public static final int RANGE = 12, TIMEOUT = 20 * 90;
	private static final int BREAK_RANGE = 24;

	public record State(UUID opponent, long until) {}

	/** Why this turtle may not be made to fight (a message key suffix), or null if it may. */
	@Nullable
	public static String refusal(TurtleEntity t, PlayerEntity player) {
		TurtleType type = Roles.of(t);
		if (t.isBaby()) return "baby";
		Genome g = TurtleHooks.genomeOf(t);
		if (g != null && g.temper() == Genome.Temper.PASSIVE) return "passive";
		if (TurtleHooks.isTagged(t)) return "tagged";
		UUID owner = Loyalty.owner(t);
		if (owner != null && !owner.equals(player.getUuid())) return "not_yours";
		if (Saddles.isSaddled(t) || Pack.has(t) || Miner.equipped(t) || t.isLeashed() || t.hasPassengers()) return "kept";
		if (Loyalty.sitting(t)) return "sitting";
		// these die blowing up, taking the ground and any bystanders with them
		if (type == TurtleTypes.CREEPER || type == TurtleTypes.MISSILE) return "explosive";
		// a mining turtle never moves
		if (type == TurtleTypes.MINING) return "miner";
		if (type == TurtleTypes.FARMER) return "farmer";
		return null;
	}

	/** Callers check {@link #refusal} for both first. */
	public static void start(TurtleEntity a, TurtleEntity b) {
		stop(a);
		stop(b);
		long until = a.getWorld().getTime() + TIMEOUT;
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
				&& !TurtleHooks.isTagged(t) && !TurtleHooks.isTagged(other) && t.squaredDistanceTo(other) < BREAK_RANGE * BREAK_RANGE) {
			State back = other.getAttached(ModAttachments.DUEL);
			if (back != null && back.opponent().equals(t.getUuid())) return other;
		}
		stop(t);
		return null;
	}

	private Duel() {}
}
