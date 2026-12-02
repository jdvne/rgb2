package org.devines.cheloniculture.genetics;

import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * A kind of turtle.
 *
 * @param tint     accent colour used in the UI (the turtle itself uses textures/entity/turtle/<id>.png)
 * @param harmful  shown as a "bad" type in the scanner
 * @param drop     extra item dropped when a turtle of this type grows up (alongside the vanilla scute)
 * @param maxCaps  per-gene upper bound on stored values (default {@link Gene#MAX_LEVEL})
 */
public record TurtleType(String id, int tint, boolean harmful, @Nullable Identifier drop, Map<Gene, Float> maxCaps) {
	public float cap(Gene gene) { return maxCaps.getOrDefault(gene, Gene.MAX_LEVEL); }

	public boolean productive() { return drop != null; }

	public String langKey() { return "turtle_type.cheloniculture." + id; }
}
