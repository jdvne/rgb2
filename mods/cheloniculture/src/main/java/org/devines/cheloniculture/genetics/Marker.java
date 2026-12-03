package org.devines.cheloniculture.genetics;

/**
 * The letters of the breeding tree's key. Production and size are implemented; behavior, nether and end are only
 * recorded (and shown in the recipe browser) until the group says what they should do.
 */
public enum Marker {
	PRODUCTION('P', 0xFF9A1FD0),
	SIZE('S', 0xFFB88A00),
	BEHAVIOR('B', 0xFF2450D0),
	NETHER('N', 0xFFD0201C),
	END('E', 0xFF8A8A00);

	public final char letter;
	/** ARGB, close to the diagram's key. */
	public final int color;

	Marker(char letter, int color) {
		this.letter = letter;
		this.color = color;
	}

	public String id() { return name().toLowerCase(); }

	public String langKey() { return "marker.cheloniculture." + id(); }
}
