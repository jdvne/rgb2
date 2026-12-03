package org.devines.cheloniculture.genetics;

import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A kind of turtle.
 *
 * @param tint     accent color used in the UI (the turtle itself uses textures/entity/turtle/<id>.png)
 * @param harmful  shown as a "bad" type in the scanner
 * @param drops    extra items a turtle of this type can drop when it grows up (alongside the vanilla scute); each grow-up
 *                 picks one. Empty for non-productive types.
 * @param maxCaps  per-gene upper bound on stored values (default {@link Gene#MAX_LEVEL})
 * @param markers  the diagram's key letters
 * @param size     body scale; 1 unless the type has {@link Marker#SIZE}
 */
public record TurtleType(String id, int tint, boolean harmful, List<Identifier> drops, Map<Gene, Float> maxCaps,
						 Set<Marker> markers, float size) {
	public float cap(Gene gene) { return maxCaps.getOrDefault(gene, Gene.MAX_LEVEL); }

	public boolean productive() { return !drops.isEmpty(); }

	public boolean has(Marker marker) { return markers.contains(marker); }

	public String langKey() { return "turtle_type.cheloniculture." + id; }
}
