package org.devines.rubies;

import org.devines.packcore.Power;

/**
 * Every number of Rubies' power in one place, so balance can be tuned without hunting. Written in SPU, held in RF like all
 * power in the pack ({@link Power}: 1 SPU = 10 RF), so {@code Power.spu(4)} reads "4 SPU" and is 40.
 * Rates are per second: machines move power once a second (a {@link #PULSE}), so what you read here is what you see.
 *
 * <p>A machine's store must stay under 32,768 RF: screens get their numbers as 16 bits (the self-test checks).
 */
public final class Spu {
	/** Ticks between power moves (wire pushes, battery charging and draining): one second. */
	public static final int PULSE = 20;

	// ---- simple generator ----------------------------------------------------------------------------------------
	/** Storage of a simple generator: 100 seconds of burning. */
	public static final int GENERATOR_MAX = Power.spu(400);
	/** Made per second of burning: coal (80 s of burn) makes 320 SPU, a lava bucket 4,000. A fifth of Paratech's first Perpetual Motion Generator. */
	public static final int GENERATOR_PER_SECOND = Power.spu(4);
	/** RF made per burn tick (derived; the rate must divide evenly). A generator without room for it pauses its burn instead of wasting it. */
	public static final int GENERATOR_PER_TICK = GENERATOR_PER_SECOND / PULSE;
	/** Burn ticks per whole SPU made (derived), which is what the screen's arrow shows. */
	public static final int GENERATOR_TICKS_PER_SPU = Power.RF_PER_SPU / GENERATOR_PER_TICK;

	// ---- copper dust network -------------------------------------------------------------------------------------
	/** The most a source gives each machine it reaches in a second, nearest first, while it has power: all of a Perpetual Motion Generator 1, and no more. */
	public static final int WIRE_PER_SECOND = Power.spu(20);
	/** Wire blocks a push (and the glow) can travel: the dust next to a source glows 15 and each block dims it by 1. */
	public static final int WIRE_RANGE = 15;

	// ---- machines ------------------------------------------------------------------------------------------------
	public static final int TABLE_MAX = Power.spu(100);
	public static final int TABLE_PER_CRAFT = Power.spu(10);
	/** The auto machining table: twice the hand table's price, for not having to be there. */
	public static final int AUTO_TABLE_MAX = Power.spu(200);
	public static final int AUTO_TABLE_PER_CRAFT = Power.spu(20);
	/** Ticks a craft takes: 5 seconds, so 4 SPU a second while it runs, all that one generator makes. */
	public static final int AUTO_TABLE_TICKS = 100;
	public static final int MILL_MAX = Power.spu(100);
	/** Per grind (one ingot, 5 seconds): a mill uses 2 SPU a second while it runs, so a generator keeps two going. */
	public static final int MILL_PER_GRIND = Power.spu(10);
	/** Grind time when a grinding recipe doesn't say. */
	public static final int MILL_DEFAULT_TICKS = 100;

	// ---- batteries -----------------------------------------------------------------------------------------------
	public static final int BATTERY_MAX = Power.spu(200);
	/** What a generator charges a battery with in a second, and a buffer drains from one: ten seconds for a whole battery. */
	public static final int BATTERY_PER_SECOND = Power.spu(20);
	public static final int BUFFER_MAX = Power.spu(2_000);

	private Spu() {}
}
