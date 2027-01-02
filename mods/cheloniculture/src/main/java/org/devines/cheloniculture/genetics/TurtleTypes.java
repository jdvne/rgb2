package org.devines.cheloniculture.genetics;

import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Registry of turtle types plus the breeding tree (cross recipes and mutations). Tune the tree here. */
public final class TurtleTypes {
	private static final Map<String, TurtleType> ALL = new LinkedHashMap<>();

	private static final List<Identifier> NONE = List.of();
	/** Rainbow turtles drop one random dye. */
	private static final List<Identifier> DYES = java.util.Arrays.stream(new String[] {"white", "orange", "magenta", "light_blue",
		"yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"})
		.map(c -> Identifier.of("minecraft", c + "_dye")).toList();

	/** Multicolor block turtles drop one of these at random, like the rainbow's dyes (colored light narrows it, climate/Production). */
	private static List<Identifier> colored(String suffix) {
		return java.util.Arrays.stream(DyeColor.values()).map(c -> Identifier.of("minecraft", c.asString() + suffix)).toList();
	}

	/** Wooden turtles drop one random overworld log. */
	private static final List<Identifier> LOGS = java.util.Arrays.stream(new String[] {"oak", "spruce", "birch", "jungle",
		"acacia", "dark_oak", "mangrove", "cherry", "pale_oak"}).map(w -> Identifier.of("minecraft", w + "_log")).toList();

	/** Fur turtles drop one random thing that comes off an animal. */
	private static final List<Identifier> HIDES = mc("leather", "white_wool", "rabbit_hide", "string", "phantom_membrane");

	/** Meat turtles drop one random raw meat; other mods add theirs with {@link #addDrops}. */
	private static final List<Identifier> MEATS = mc("beef", "porkchop", "mutton", "chicken", "rabbit", "cod", "salmon");

	private static List<Identifier> mc(String... paths) {
		return java.util.Arrays.stream(paths).map(p -> Identifier.of("minecraft", p)).toList();
	}

	/** Drops other mods gave a type ({@link #addDrops}), by type id. */
	private static final Map<String, List<Identifier>> EXTRA_DROPS = new java.util.concurrent.ConcurrentHashMap<>();

	/** {@code green} is the vanilla turtle (the id predates the diagram's "Green Turtle", which is {@code dark_green}). */
	public static final TurtleType GREEN = reg("green", 0xFFFFFF, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType RED = reg("red", 0xE23B3B, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType YELLOW = reg("yellow", 0xF5C92E, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType BLUE = reg("blue", 0x3559D8, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType PURPLE = reg("purple", 0xA23BE0, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType DARK_GREEN = reg("dark_green", 0x1E7A2A, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType ORANGE = reg("orange", 0xF2780C, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType BLACK = reg("black", 0x2A2A30, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType WHITE = reg("white", 0xF0F0F0, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType RAINBOW = reg("rainbow", 0xFF6FA8, DYES, EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType SOFT = reg("soft", 0xF2A07A, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType BRITTLE = reg("brittle", 0x9DC9A0, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType HARD = reg("hard", 0x8A55B5, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType NATURE = reg("nature", 0x2FAE4E, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType MAGIC = reg("magic", 0xC04FD0, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType INDUSTRIAL = reg("industrial", 0x6B6F78, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType DIRT = reg("dirt", 0x8A5F3C, drop("dirt"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType MOSS = reg("moss", 0x59702D, drop("moss_block"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType GRAVEL = reg("gravel", 0x8C8681, drop("gravel"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType SAND = reg("sand", 0xDDCF9F, drop("sand"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType STONE = reg("stone", 0x7F7F7F, drop("cobblestone"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType WOODEN = reg("wooden", 0x9C6B3C, LOGS, EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType ORE = reg("ore", 0xB4A89C, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType LAPIS = reg("lapis", 0x2C5AC8, drop("lapis_lazuli"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType REDSTONE = reg("redstone", 0xB01408, drop("redstone"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType COPPER = reg("copper", 0xC8704A, drop("raw_copper"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType COAL = reg("coal", 0x33302E, drop("coal"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType GOLD = reg("gold", 0xF4D03C, drop("raw_gold"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType IRON = reg("iron", 0xCFCBC6, drop("raw_iron"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType EMERALD = reg("emerald", 0x1FC862, drop("emerald"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType DIAMOND = reg("diamond", 0x52DCD4, drop("diamond"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType LAVA = reg("lava", 0xE8620C, own("raw_lava"), EnumSet.of(Marker.PRODUCTION, Marker.NETHER), 1.0f);
	public static final TurtleType OBSIDIAN = reg("obsidian", 0x2C1C48, List.of(Identifier.of("cheloniculture", "raw_obsidian")), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType NETHER = reg("nether", 0x6A2CA8, NONE, EnumSet.of(Marker.NETHER), 1.0f);
	public static final TurtleType NETHER_WOOD = reg("nether_wood", 0x4C9CB8, List.of(Identifier.of("minecraft", "warped_stem"), Identifier.of("minecraft", "crimson_stem")), EnumSet.of(Marker.PRODUCTION, Marker.NETHER), 1.0f);
	public static final TurtleType SOUL_SAND = reg("soul_sand", 0x5C4434, drop("soul_sand"), EnumSet.of(Marker.PRODUCTION, Marker.NETHER), 1.0f);
	public static final TurtleType NETHERRACK = reg("netherrack", 0x7C2C2C, drop("netherrack"), EnumSet.of(Marker.PRODUCTION, Marker.NETHER), 1.0f);
	public static final TurtleType ANCIENT_DEBRIS = reg("ancient_debris", 0x6A4438, drop("ancient_debris"), EnumSet.of(Marker.PRODUCTION, Marker.NETHER), 1.0f);
	public static final TurtleType QUARTZ = reg("quartz", 0xE4DCD0, drop("quartz"), EnumSet.of(Marker.PRODUCTION, Marker.NETHER), 1.0f);
	public static final TurtleType HOSTILE = reg("hostile", 0xA8A0A0, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType NEUTRAL = reg("neutral", 0xC8C4B8, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType FIRE = reg("fire", 0xF08010, NONE, EnumSet.of(Marker.NETHER), 1.0f);
	public static final TurtleType WATER = reg("water", 0x2858A8, own("raw_water"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType ICE = reg("ice", 0x9CC4F4, drop("ice"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType BARBARIAN = reg("barbarian", 0xA06030, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType WARRIOR = reg("warrior", 0x787C88, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType MOUNT = reg("mount", 0x8C5A30, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType LARGE = reg("large", 0x70A860, NONE, EnumSet.of(Marker.SIZE), 2.0f);
	public static final TurtleType SMALL = reg("small", 0xA8D890, NONE, EnumSet.of(Marker.SIZE), 0.5f);
	public static final TurtleType PEGASUS = reg("pegasus", 0xE8E4F4, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType MINING = reg("mining", 0xB08850, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType KNIGHT = reg("knight", 0xAEB8C8, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType RANGER = reg("ranger", 0x4C7434, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType WINGED_KNIGHT = reg("winged_knight", 0xD4DCEC, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType WINGED_RANGER = reg("winged_ranger", 0x9CC47C, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType MOB = reg("mob", 0x5C5460, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType MONSTER = reg("monster", 0x7C2C6C, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType FUR = reg("fur", 0xB07C4C, HIDES, EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType MEAT = reg("meat", 0xD86C70, MEATS, EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType UNDEAD = reg("undead", 0x5C8C54, drop("rotten_flesh"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR), 1.0f);
	public static final TurtleType GUARDIAN = reg("guardian", 0x5C9C8C, drop("prismarine_shard"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR), 1.0f);
	public static final TurtleType WITHER = reg("wither", 0x28282C, own("wither_bone_fragment"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR, Marker.NETHER), 1.0f);
	public static final TurtleType BLAZING = reg("blazing", 0xF8A020, own("blaze_splinter"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR, Marker.NETHER), 1.0f);
	public static final TurtleType CRYING = reg("crying", 0xBCE4EC, drop("ghast_tear"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR, Marker.NETHER), 1.0f);
	public static final TurtleType ENDER = reg("ender", 0x147868, own("ender_fragment"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR, Marker.END), 1.0f);
	public static final TurtleType CREEPER = reg("creeper", 0x24B040, drop("gunpowder"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR), 1.0f);
	public static final TurtleType CHORUS = reg("chorus", 0x8C5C94, drop("chorus_fruit"), EnumSet.of(Marker.PRODUCTION, Marker.END), 1.0f);
	public static final TurtleType END_STONE = reg("end_stone", 0xDCE0A4, drop("end_stone"), EnumSet.of(Marker.PRODUCTION, Marker.END), 1.0f);
	public static final TurtleType RESOURCEFUL = reg("resourceful", 0xC89C40, NONE, EnumSet.of(Marker.NETHER), 1.0f);
	public static final TurtleType MISSILE = reg("missile", 0xC44434, NONE, EnumSet.of(Marker.BEHAVIOR), 1.0f);
	public static final TurtleType EMPLOYED = reg("employed", 0x5C8CA8, NONE, EnumSet.of(Marker.SIZE), 0.7f);
	public static final TurtleType ANCIENT = reg("ancient", 0xCCBC94, NONE, EnumSet.of(Marker.SIZE, Marker.END), 1.8f);
	public static final TurtleType CHAOS = reg("chaos", 0x9C24C4, NONE, EnumSet.of(Marker.SIZE), 1.6f);
	public static final TurtleType ORDER = reg("order", 0x54D0E8, NONE, EnumSet.of(Marker.SIZE), 0.8f);
	public static final TurtleType WORLD = reg("world", 0x3C8C64, NONE, EnumSet.of(Marker.SIZE, Marker.BEHAVIOR), 30.0f);
	/** Has a chest built in (behavior/Storage, sizes there): sneak + empty hand opens it. */
	public static final TurtleType STORAGE = reg("storage", 0xA87C3C, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType TERRACOTTA = reg("terracotta", 0x985E43, drop("terracotta"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	/** Multicolor: drops wool in a random color, which colored light can pick. */
	public static final TurtleType WOOL = reg("wool", 0xE8E4DC, colored("_wool"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	/** Harvests and replants fully grown crops (behavior/Farmer): a straw hat and overalls. */
	public static final TurtleType FARMER = reg("farmer", 0xD6B45C, NONE, EnumSet.noneOf(Marker.class), 1.0f);

	public static final TurtleType CLAY = reg("clay", 0xA0A6B3, drop("clay_ball"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	/** Multicolor: drops terracotta in a random color, which colored light can pick. */
	public static final TurtleType STAINED_TERRACOTTA = reg("stained_terracotta", 0xD8A038, colored("_terracotta"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	public static final TurtleType GLASS = reg("glass", 0xC8E4EC, drop("glass"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	/** Multicolor: drops stained glass in a random color, which colored light can pick. */
	public static final TurtleType STAINED_GLASS = reg("stained_glass", 0xA8BC7C, colored("_stained_glass"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	/** Drops what a spider does. Hostile, and climbs walls. */
	public static final TurtleType ARTHROPOD = reg("arthropod", 0x4A3C34, mc("string", "spider_eye"), EnumSet.of(Marker.PRODUCTION, Marker.BEHAVIOR), 1.0f);
	public static final TurtleType SLIME = reg("slime", 0x70C05C, drop("slime_ball"), EnumSet.of(Marker.PRODUCTION), 1.0f);
	/** The other storage turtles: a barrel, a double chest and a whole warehouse (behavior/Storage). */
	public static final TurtleType BARREL = reg("barrel", 0x7E5C34, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType LARGE_STORAGE = reg("large_storage", 0xB4823A, NONE, EnumSet.noneOf(Marker.class), 1.0f);
	public static final TurtleType WAREHOUSE = reg("warehouse", 0x8C949C, NONE, EnumSet.noneOf(Marker.class), 1.0f);

	/** Unordered parent pair -> child type, with a base chance (before the mutation multiplier). */
	public record Cross(TurtleType a, TurtleType b, TurtleType result, double chance) {
		boolean matches(TurtleType x, TurtleType y) { return (a == x && b == y) || (a == y && b == x); }
	}

	/** A turtle of type {@code from} can spontaneously produce {@code to}. */
	public record Mutation(TurtleType from, TurtleType to, double chance) {}

	/**
	 * The friend group's breeding tree (v2, docs/cheloniculture/breeding-tree-v2.md). Crosses sharing a parent pair are
	 * exclusive slices of one roll. The first parent is the branch the recipe browser's simple tree grows the child from
	 * when both are equally deep.
	 */
	public static final List<Cross> CROSSES = List.of(
		new Cross(GREEN, GREEN, RED, 0.083),
		new Cross(GREEN, GREEN, YELLOW, 0.083),
		new Cross(GREEN, GREEN, BLUE, 0.083),
		new Cross(RED, YELLOW, SOFT, 0.5),
		new Cross(BLUE, YELLOW, BRITTLE, 0.5),
		new Cross(BLUE, RED, HARD, 0.3),
		new Cross(BLUE, RED, PURPLE, 0.1),
		new Cross(BLUE, YELLOW, DARK_GREEN, 0.1),
		new Cross(RED, YELLOW, ORANGE, 0.1),
		new Cross(RED, DARK_GREEN, BLACK, 0.85),
		new Cross(YELLOW, PURPLE, BLACK, 0.85),
		new Cross(BLUE, ORANGE, BLACK, 0.85),
		new Cross(RED, DARK_GREEN, WHITE, 0.1),
		new Cross(YELLOW, PURPLE, WHITE, 0.1),
		new Cross(BLUE, ORANGE, WHITE, 0.1),
		new Cross(RED, DARK_GREEN, RAINBOW, 0.05),
		new Cross(YELLOW, PURPLE, RAINBOW, 0.05),
		new Cross(BLUE, ORANGE, RAINBOW, 0.05),
		new Cross(SOFT, BLUE, NATURE, 0.4),
		new Cross(BRITTLE, YELLOW, MAGIC, 0.4),
		new Cross(HARD, RED, INDUSTRIAL, 0.4),
		new Cross(NATURE, SOFT, DIRT, 0.25),
		new Cross(NATURE, DIRT, MOSS, 0.25),
		new Cross(DIRT, HARD, GRAVEL, 0.25),
		new Cross(MOSS, NATURE, WOODEN, 0.1),
		new Cross(GRAVEL, INDUSTRIAL, SAND, 0.25),
		new Cross(GRAVEL, HARD, STONE, 0.25),
		new Cross(STONE, INDUSTRIAL, ORE, 0.25),
		new Cross(STONE, FIRE, LAVA, 0.05),
		new Cross(LAVA, WATER, OBSIDIAN, 0.5),
		new Cross(ORE, MAGIC, LAPIS, 0.1),
		new Cross(ORE, RED, REDSTONE, 0.05),
		new Cross(ORE, INDUSTRIAL, COPPER, 0.1),
		new Cross(ORE, WOODEN, COAL, 0.1),
		new Cross(COPPER, SOFT, GOLD, 0.05),
		new Cross(COPPER, HARD, IRON, 0.05),
		new Cross(COAL, MAGIC, EMERALD, 0.05),
		new Cross(COAL, HARD, DIAMOND, 0.02),
		new Cross(OBSIDIAN, MAGIC, NETHER, 0.1),
		new Cross(NETHER, WOODEN, NETHER_WOOD, 0.1),
		new Cross(NETHER, SAND, SOUL_SAND, 0.25),
		new Cross(NETHER, STONE, NETHERRACK, 0.25),
		new Cross(NETHERRACK, DIAMOND, ANCIENT_DEBRIS, 0.005),
		new Cross(NETHERRACK, ORE, QUARTZ, 0.1),
		new Cross(MAGIC, HARD, HOSTILE, 0.3),
		new Cross(NATURE, INDUSTRIAL, NEUTRAL, 0.3),
		new Cross(MAGIC, RED, FIRE, 0.25),
		new Cross(MAGIC, BLUE, WATER, 0.25),
		new Cross(WATER, BLUE, ICE, 0.25),
		new Cross(HOSTILE, INDUSTRIAL, BARBARIAN, 0.15),
		new Cross(BARBARIAN, INDUSTRIAL, WARRIOR, 0.1),
		new Cross(NEUTRAL, INDUSTRIAL, MOUNT, 0.2),
		new Cross(NEUTRAL, MAGIC, LARGE, 0.1),
		new Cross(NEUTRAL, MAGIC, SMALL, 0.1),
		new Cross(MOUNT, MAGIC, PEGASUS, 0.01),
		new Cross(SMALL, INDUSTRIAL, MINING, 0.05),
		new Cross(WARRIOR, IRON, KNIGHT, 0.05),
		new Cross(WARRIOR, GOLD, RANGER, 0.05),
		new Cross(KNIGHT, PEGASUS, WINGED_KNIGHT, 0.01),
		new Cross(RANGER, PEGASUS, WINGED_RANGER, 0.01),
		new Cross(HOSTILE, NEUTRAL, MOB, 0.2),
		new Cross(MOB, MAGIC, MONSTER, 0.1),
		new Cross(MOB, SOFT, FUR, 0.1),
		new Cross(MOB, RED, MEAT, 0.1),
		new Cross(MONSTER, BRITTLE, UNDEAD, 0.05),
		new Cross(MONSTER, WATER, GUARDIAN, 0.05),
		new Cross(UNDEAD, NETHER, WITHER, 0.005),
		new Cross(MONSTER, NETHER, BLAZING, 0.01),
		new Cross(BLAZING, WHITE, CRYING, 0.05),
		new Cross(BLAZING, MAGIC, ENDER, 0.01),
		new Cross(BLAZING, COAL, CREEPER, 0.05),
		new Cross(ENDER, NATURE, CHORUS, 0.25),
		new Cross(ENDER, STONE, END_STONE, 0.25),
		new Cross(ANCIENT_DEBRIS, ENDER, RESOURCEFUL, 0.01),
		new Cross(WINGED_KNIGHT, CREEPER, MISSILE, 0.01),
		new Cross(MINING, PEGASUS, EMPLOYED, 0.01),
		new Cross(LARGE, WITHER, ANCIENT, 0.01),
		new Cross(MISSILE, ANCIENT, CHAOS, 0.5),
		new Cross(EMPLOYED, RESOURCEFUL, ORDER, 0.5),
		new Cross(CHAOS, ORDER, WORLD, 1.0),
		new Cross(SMALL, NATURE, FARMER, 0.05),
		// the additions diagram (docs/cheloniculture/breeding-tree-additions.png) and issue #15's slime
		new Cross(WATER, DIRT, CLAY, 0.25),
		new Cross(CLAY, HARD, TERRACOTTA, 0.25),
		new Cross(TERRACOTTA, RAINBOW, STAINED_TERRACOTTA, 0.05),
		new Cross(SAND, FIRE, GLASS, 0.25),
		new Cross(GLASS, RAINBOW, STAINED_GLASS, 0.05),
		new Cross(FUR, RAINBOW, WOOL, 0.05),
		new Cross(MONSTER, FUR, ARTHROPOD, 0.05),
		new Cross(MONSTER, DARK_GREEN, SLIME, 0.05),
		new Cross(WOODEN, NEUTRAL, STORAGE, 0.2),
		new Cross(STORAGE, INDUSTRIAL, BARREL, 0.2),
		new Cross(STORAGE, LARGE, LARGE_STORAGE, 0.1),
		new Cross(LARGE_STORAGE, LARGE, WAREHOUSE, 0.01)
	);

	/** None in the current tree. */
	public static final List<Mutation> MUTATIONS = List.of();

	/** One edge of the breeding tree. {@code b} is null for a mutation (the other parent can be anything). */
	public record Route(TurtleType a, @Nullable TurtleType b, TurtleType result, double chance) {
		public boolean mutation() { return b == null; }
		public boolean uses(TurtleType t) { return a == t || b == t; }
	}

	/** Every way to get a new type: crosses first, then mutations. */
	public static List<Route> routes() {
		List<Route> out = new ArrayList<>();
		for (Cross c : CROSSES) out.add(new Route(c.a(), c.b(), c.result(), c.chance()));
		for (Mutation m : MUTATIONS) out.add(new Route(m.from(), null, m.to(), m.chance()));
		return out;
	}

	/** Breeding steps from a green turtle: 0 for green, otherwise one more than the deepest parent of its shortest route. */
	public static int generation(TurtleType type) {
		Map<TurtleType, Integer> gen = new LinkedHashMap<>();
		gen.put(GREEN, 0);
		for (boolean changed = true; changed; ) {
			changed = false;
			for (Route r : routes()) {
				if (!gen.containsKey(r.a()) || (r.b() != null && !gen.containsKey(r.b()))) continue;
				int g = 1 + Math.max(gen.get(r.a()), r.b() == null ? 0 : gen.get(r.b()));
				if (g < gen.getOrDefault(r.result(), Integer.MAX_VALUE)) { gen.put(r.result(), g); changed = true; }
			}
		}
		return gen.getOrDefault(type, 0);
	}

	/** All types by {@link #generation}, the first ones first, and within one as they are registered. */
	public static List<TurtleType> byGeneration() {
		Map<TurtleType, Integer> gen = new java.util.HashMap<>();
		for (TurtleType type : ALL.values()) gen.put(type, generation(type));
		return ALL.values().stream().sorted(java.util.Comparator.comparing(gen::get)).toList();
	}

	/** Lets a synergy add to what a type can drop when it grows up. Call it while mods load. */
	public static void addDrops(TurtleType type, List<Identifier> items) {
		EXTRA_DROPS.merge(type.id(), List.copyOf(items), (a, b) -> java.util.stream.Stream.concat(a.stream(), b.stream()).distinct().toList());
	}

	static List<Identifier> withExtras(String type, List<Identifier> own) {
		List<Identifier> extra = EXTRA_DROPS.get(type);
		return extra == null ? own : java.util.stream.Stream.concat(own.stream(), extra.stream()).distinct().toList();
	}

	private static List<Identifier> drop(String path) { return List.of(Identifier.of("minecraft", path)); }

	private static List<Identifier> own(String path) { return List.of(Identifier.of("cheloniculture", path)); }

	private static TurtleType reg(String id, int tint, List<Identifier> drops, EnumSet<Marker> markers, float size) {
		TurtleType t = new TurtleType(id, tint, false, drops, Collections.unmodifiableSet(markers), size);
		ALL.put(id, t);
		return t;
	}

	public static TurtleType byId(String id) { return ALL.getOrDefault(id, GREEN); }

	public static boolean exists(String id) { return ALL.containsKey(id); }

	public static List<String> ids() { return new ArrayList<>(ALL.keySet()); }

	public static List<TurtleType> all() { return new ArrayList<>(ALL.values()); }

	private TurtleTypes() {}
}
