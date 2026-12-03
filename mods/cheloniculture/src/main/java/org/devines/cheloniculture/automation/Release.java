package org.devines.cheloniculture.automation;

import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleTypes;

/** What letting an adult go is worth. Shared by hand release and the tide gate. */
public record Release(int pearls, int xp) {
	public static final int PEARL_TIER = 2;

	public static Release reward(Genome g) {
		if (!g.bred()) return new Release(0, 0);
		int tier = TurtleTypes.generation(g.turtleType());
		return tier >= PEARL_TIER ? new Release(1, 2 * tier) : new Release(0, 1);
	}
}
