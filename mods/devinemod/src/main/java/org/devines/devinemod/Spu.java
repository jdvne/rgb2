package org.devines.devinemod;

/**
 * Every number of the SPU (Standard Power Unit) economy in one place, so balance can be tuned without hunting.
 * Rates are per second: machines move power once a second (a {@link #PULSE}), so what you read here is what you see.
 */
public final class Spu {
	/** Ticks between power moves (wire pushes, battery charging and draining): one second. */
	public static final int PULSE = 20;

	// ---- simple generator ----------------------------------------------------------------------------------------
	/** Storage of a simple generator. */
	public static final int GENERATOR_MAX = 100;
	/** SPU made per second of burning: coal (80 s of burn) makes 80 SPU, a lava bucket 1000 (capped by storage). */
	public static final int GENERATOR_PER_SECOND = 1;
	/** Burn ticks per SPU made (derived). A full generator pauses its burn instead of wasting it. */
	public static final int GENERATOR_TICKS_PER_SPU = PULSE / GENERATOR_PER_SECOND;

	// ---- copper dust network -------------------------------------------------------------------------------------
	/** SPU per second a source gives each machine it reaches, nearest first, while it has power. */
	public static final int WIRE_PER_SECOND = 2;
	/** Wire blocks a push (and the glow) can travel: the dust next to a source glows 15 and each block dims it by 1. */
	public static final int WIRE_RANGE = 15;

	// ---- machines ------------------------------------------------------------------------------------------------
	public static final int TABLE_MAX = 100;
	public static final int TABLE_PER_CRAFT = 2;
	public static final int MILL_MAX = 100;
	/** SPU per grind (one ingot, 5 seconds): a mill uses 0.6 SPU/s while it runs. */
	public static final int MILL_PER_GRIND = 3;
	/** Grind time when a grinding recipe doesn't say. */
	public static final int MILL_DEFAULT_TICKS = 100;

	// ---- batteries -----------------------------------------------------------------------------------------------
	public static final int BATTERY_MAX = 50;
	/** SPU per second a generator charges a battery, and a buffer drains one. */
	public static final int BATTERY_PER_SECOND = 5;
	public static final int BUFFER_MAX = 500;

	private Spu() {}
}
