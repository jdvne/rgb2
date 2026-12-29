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
	/** Perpetual Motion Generators 1 to 4. */
	public static final int MOTION_PER_TICK = 10, MOTION_2_PER_TICK = 25, MOTION_3_PER_TICK = 50, MOTION_4_PER_TICK = 100;
	/** Each of them stores this many ticks of what it makes. */
	public static final int MOTION_STORED_TICKS = 200;
	/** What a creative generator offers every tick: more than six runs of wire and six machines can take, and far from overflowing. */
	public static final int CREATIVE_PER_TICK = 1_000_000_000;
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
	/** The alloy machine takes as long as the furnace, so one alloy of 200 ticks costs 50,000 RF, which is also what it holds. */
	public static final int ALLOY_PER_TICK = 250;
	public static final int ALLOY_MAX = 50_000;
	public static final int BREAK_COST = 500;
	public static final int BREAKER_MAX = 10_000;
	/** A breaking machine takes as long as a netherite tool would, but at least this many ticks. */
	public static final int BREAK_MIN_TICKS = 20;
	/** Ticks before a breaking machine with no room for a drop tries again. */
	public static final int BREAK_RETRY_TICKS = 20;

	public static final int PLACE_COST = 500;
	public static final int PLACER_MAX = 10_000;
	/** Ticks a block, the breaking machine's fastest; and before one that couldn't place anything tries again. */
	public static final int PLACE_TICKS = 20, PLACE_RETRY_TICKS = 20;
	/** At furnace speed, so 5,000 RF for an item of 200 ticks. It holds two of those. */
	public static final int FURNACE_PER_TICK = 25;
	public static final int FURNACE_MAX = 10_000;
	/** So 15,000 RF a nugget, which is also what it holds. */
	public static final int HANDIWORK_PER_TICK = 25;
	public static final int HANDIWORK_MAX = 15_000;

	// ---- Guide to Hide Tanning Vol. 3 ------------------------------------------------------------------------------
	/** Thirty seconds of reading a nugget, by hand or by machine; and how often a page turns. */
	public static final int GUIDE_TICKS = 600, GUIDE_PAGE_TICKS = 60;
	/** The one read after {@code /paratech read}. */
	public static final int GUIDE_HURRIED_TICKS = 20;

	// ---- the quiet library (how far apart they are is data: worldgen/structure_set/quiet_libraries.json) -----------
	public static final float LIBRARY_TABLE_CHANCE = 0.25f;
	/** Chiseled bookshelves among its 63 shelves, and enchanted books in them. */
	public static final int LIBRARY_CHISELED_MIN = 10, LIBRARY_CHISELED_MAX = 16, LIBRARY_ENCHANTED_MIN = 4, LIBRARY_ENCHANTED_MAX = 8;
	/** Enchanting levels the books are worth. */
	public static final int LIBRARY_ENCHANT_MIN = 10, LIBRARY_ENCHANT_MAX = 30;
	/** Of a plain book in each slot left over. */
	public static final float LIBRARY_BOOK_CHANCE = 0.5f;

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
