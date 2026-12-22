package org.devines.cheloniculture.genetics;

import net.minecraft.util.Identifier;

import java.util.List;
import java.util.Set;

/**
 * A kind of turtle.
 *
 * @param tint     accent color used in the UI (the turtle itself uses textures/entity/turtle/<id>.png)
 * @param harmful  shown as a "bad" type in the scanner
 * @param drops    extra items a turtle of this type can drop when it grows up (alongside the vanilla scute); each grow-up
 *                 picks one. Empty for non-productive types.
 * @param markers  the diagram's key letters
 * @param size     body scale; 1 unless the type has {@link Marker#SIZE}
 */
public record TurtleType(String id, int tint, boolean harmful, List<Identifier> drops,
						 Set<Marker> markers, float size) {
	/** Highest level this type can have in a gene. */
	public float cap(Gene gene) { return Limits.of(id, gene).max(); }

	/** Lowest level this type can have in a gene. */
	public float floor(Gene gene) { return Limits.of(id, gene).min(); }

	/** The type's own drops plus any a synergy added ({@link TurtleTypes#addDrops}). */
	@Override public List<Identifier> drops() { return TurtleTypes.withExtras(id, drops); }

	public boolean productive() { return !drops().isEmpty(); }

	public boolean has(Marker marker) { return markers.contains(marker); }

	public String langKey() { return "turtle_type.cheloniculture." + id; }
}
