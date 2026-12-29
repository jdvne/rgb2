package org.devines.paratech;

/** Every tunable number of Paratech in one place. RF and SPU are the same unit; power moves once a second ({@link #PULSE}). */
public final class Rf {
	/** Ticks between power moves. */
	public static final int PULSE = 20;

	// ---- storage ---------------------------------------------------------------------------------------------------
	public static final int BATTERY_MAX = 5_000;
	public static final int BANK_MAX = 100_000;
	/** RF per second a bank moves into or out of each battery in its slots. */
	public static final int BATTERY_PER_SECOND = 1_000;

	// ---- electronum wire -----------------------------------------------------------------------------------------
	/** Most RF one run of wire moves in a tick. */
	public static final int WIRE_PER_TICK = 500_000;
	/** Longest run a source looks through. */
	public static final int WIRE_MAX = 4_096;

	// ---- generators ------------------------------------------------------------------------------------------------
	public static final int MOTION_PER_TICK = 10;
	public static final int MOTION_MAX = 2_000;
	/** Per block of a spawner generator, while it stands in a spawner's spawning space. */
	public static final int SPAWNER_PER_TICK = 100;
	public static final int SPAWNER_MAX = 10_000;
	/** A monster spawner's spawning space: this far sideways, and one block up and down (vanilla's spawn range). */
	public static final int SPAWNER_RANGE = 4;

	// ---- machines --------------------------------------------------------------------------------------------------
	public static final int CRAFTER_PER_TICK = 100;
	public static final int CRAFTER_MAX = 20_000;
	/** Ticks per craft, for both the crafting and the reconstitution machine. */
	public static final int CRAFT_TICKS = 20;
	/** Ticks of alloying a lava bucket gives (16 alloys of 200 ticks). */
	public static final int LAVA_TICKS = 3_200;

	// ---- the anomalous data tool -----------------------------------------------------------------------------------
	/** Blocks from the player's eyes at which a creature can still be recorded. Short, so ghasts and wardens are hard. */
	public static final double CAPTURE_RANGE = 5;

	// ---- the gateway experiment ------------------------------------------------------------------------------------
	/** RF for one teleport, which is also all it holds. */
	public static final int GATEWAY_COST = 50_000;
	/** Ten minutes. */
	public static final int RESIDUE_TICKS = 12_000;

	// ---- item tubes ------------------------------------------------------------------------------------------------
	/** Each extracting end moves up to this many items every {@link #TUBE_INTERVAL} ticks. */
	public static final int TUBE_ITEMS = 8;
	public static final int TUBE_INTERVAL = 10;
	/** Longest network one extraction looks through. */
	public static final int TUBE_MAX = 1_024;

	private Rf() {}
}
