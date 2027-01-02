package org.devines.paratech;

/** Every tunable number of Paratech in one place. RF is the small unit of the pack's one kind of power: 1 SPU = 10 RF ({@link org.devines.packcore.Power}), shown in the unit each player chose. Power moves once a second ({@link #PULSE}). */
public final class Rf {
	/** Ticks between power moves. */
	public static final int PULSE = 20;

	// ---- storage ---------------------------------------------------------------------------------------------------
	public static final int BATTERY_MAX = 5_000;
	public static final int BANK_MAX = 100_000;
	/** Electronum Battery Bank 2: five of the first. */
	public static final int BANK_2_MAX = 5 * BANK_MAX;
	/** RF per second a bank moves into or out of each battery in its slots. */
	public static final int BATTERY_PER_SECOND = 1_000;

	// ---- electronum wire -----------------------------------------------------------------------------------------
	/** Most RF one run of wire moves in a tick. */
	public static final int WIRE_PER_TICK = 500_000;
	/** Longest run a source looks through. */
	public static final int WIRE_MAX = 4_096;

	// ---- bridges ---------------------------------------------------------------------------------------------------
	/** RF an item costs for each block between two item bridges (a straight line, to the nearest block). The sender pays, and its partner what the sender lacks. */
	public static final int ITEM_BRIDGE_PER_BLOCK = 10;
	/** What an item bridge holds. It never gives any of it out. */
	public static final int ITEM_BRIDGE_MAX = 100_000;
	/** So the farthest it can pay for a single item: 10,000 blocks. */
	public static final int ITEM_BRIDGE_REACH = ITEM_BRIDGE_MAX / ITEM_BRIDGE_PER_BLOCK;
	/** At most this many items every so many ticks each way, as fast as a tube. */
	public static final int ITEM_BRIDGE_ITEMS = 8, ITEM_BRIDGE_INTERVAL = 10;
	/** Thousandths of the power lost for each block between two power bridges: 1% for every 10. */
	public static final int POWER_BRIDGE_LOSS = 1;
	/** At 1,000 blocks nothing would arrive. */
	public static final int POWER_BRIDGE_REACH = 1_000 / POWER_BRIDGE_LOSS - 1;
	/** The most RF on their way in a power bridge. It holds the fractions its loss leaves; it doesn't limit what passes through. */
	public static final int POWER_BRIDGE_HELD = 10;

	// ---- generators ------------------------------------------------------------------------------------------------
	/** Perpetual Motion Generators 1 to 8. */
	public static final int MOTION_PER_TICK = 10, MOTION_2_PER_TICK = 25, MOTION_3_PER_TICK = 50, MOTION_4_PER_TICK = 100, MOTION_5_PER_TICK = 250, MOTION_6_PER_TICK = 500, MOTION_7_PER_TICK = 1_000, MOTION_8_PER_TICK = 2_500;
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
	/** What the second processing experiment takes for each block, and all that it holds; and the ticks it works on one. */
	public static final int PROCESSING_2_COST = 100_000, PROCESSING_2_TICKS = 60;
	/** What one blow of a damage machine costs, and the ticks between two. */
	public static final int DAMAGE_COST = 500, DAMAGE_TICKS = 20;
	public static final int DAMAGE_MAX = 10_000;
	/** Half of a player's health. Armor and resistance count, as for any blow. */
	public static final float DAMAGE = 10;
	/** At furnace speed, so 5,000 RF for an item of 200 ticks. It holds two of those. */
	public static final int FURNACE_PER_TICK = 25;
	public static final int FURNACE_MAX = 10_000;
	/** So 15,000 RF a nugget, which is also what it holds. */
	public static final int HANDIWORK_PER_TICK = 25;
	public static final int HANDIWORK_MAX = 15_000;
	/** External, it clicks once a second. After a click that did nothing, which is free, it waits before the next second starts. */
	public static final int CLICK_COST = 250, CLICK_TICKS = 20, CLICK_RETRY_TICKS = 20;

	/** The hyper-compression machine holds ten seconds' worth, a third of a sheet: a whole sheet is more than a battery bank holds. */
	public static final int COMPRESS_PER_TICK = 200, COMPRESS_MAX = 40_000;
	/** Ingots in a hyper-compressed sheet, and ticks it takes: 120,000 RF. A recipe can set its own. */
	public static final int COMPRESS_COUNT = 4, COMPRESS_TICKS = 600;
	/** The material encoding machine holds one item's worth: five seconds, or one battery bank. */
	public static final int ENCODE_PER_TICK = 1_000, ENCODE_MAX = 100_000;
	/** The same for an encoded ingot: 100,000 RF. */
	public static final int ENCODE_COUNT = 1, ENCODE_TICKS = 100;

	/** The drug machine; it holds two drugs' worth. */
	public static final int DRUG_PER_TICK = 50;
	public static final int DRUG_MAX = 20_000;
	/** Ticks a drug takes: 10,000 RF. A recipe can set its own. */
	public static final int DRUG_TICKS = 200;
	/** Its tank, and what a drug takes of it, in droplets (81,000 a bucket): four buckets, and a bottle, so a bucket does for three. */
	public static final int DRUG_TANK = 4 * 81_000, DRUG_FLUID = 27_000;

	// ---- the processing experiment ---------------------------------------------------------------------------------
	/** While it works, and to stay a source of data once complete. */
	public static final int EXPERIMENT_PER_TICK = 100;
	public static final int EXPERIMENT_MAX = 20_000;
	/** Cogs it takes in all, and ticks for each. */
	public static final int EXPERIMENT_IRON = 100, EXPERIMENT_STEEL = 10, EXPERIMENT_SCRANTONUM = 1, EXPERIMENT_COG_TICKS = 20;
	/** Processing after the last cog. */
	public static final int EXPERIMENT_END_TICKS = 2_000;

	// ---- Guide to Hide Tanning Vol. 3 ------------------------------------------------------------------------------
	/** Thirty seconds of reading a nugget, by hand or by machine; and how often a page turns. */
	public static final int GUIDE_TICKS = 600, GUIDE_PAGE_TICKS = 60;
	/** The one read after {@code /paratech read}. */
	public static final int GUIDE_HURRIED_TICKS = 20;

	// ---- the quiet library (how far apart they are is data: worldgen/structure_set/quiet_libraries.json) -----------
	public static final float LIBRARY_TABLE_CHANCE = 0.25f;
	/** Of a book of poems on the lectern, where there is one. */
	public static final float LIBRARY_POEMS_CHANCE = 0.75f;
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

	// ---- the second thaumaturgy experiment -------------------------------------------------------------------------
	/** What it takes to set it off, which is also all it holds. */
	public static final int THAUMATURGY_2_COST = 100_000;

	// ---- item tubes ------------------------------------------------------------------------------------------------
	/** Each extracting end moves up to this many items every {@link #TUBE_INTERVAL} ticks. */
	public static final int TUBE_ITEMS = 8;
	public static final int TUBE_INTERVAL = 10;
	/** Longest network one extraction looks through. */
	public static final int TUBE_MAX = 1_024;

	private Rf() {}
}
