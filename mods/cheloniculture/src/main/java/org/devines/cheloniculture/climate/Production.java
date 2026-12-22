package org.devines.cheloniculture.climate;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.random.Random;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What a turtle drops when it grows up, given where it grew up: the biome picks the wooden turtle's log, colored light picks a
 * multicolor turtle's color, and the climate scales the count. Used by wild turtles and the nursery alike.
 */
public final class Production {
	/** The grow-up drop (not the scute), or empty for non-productive types. */
	public static ItemStack drop(Genome g, Conditions c, Random random) {
		Item item = pick(g.turtleType(), c, random);
		if (item == null) return ItemStack.EMPTY;
		int n = Habitat.scale(TurtleHooks.dropCount(g), c.factor(g.turtleType()), random);
		return n > 0 ? new ItemStack(item, n) : ItemStack.EMPTY;
	}

	/** Which of the type's drops: by biome for wood, by light color for multicolor types, otherwise random. */
	public static @Nullable Item pick(TurtleType type, Conditions c, Random random) {
		List<Identifier> options = options(type, c);
		if (options.isEmpty()) return null;
		Item item = Registries.ITEM.get(options.get(random.nextInt(options.size())));
		return item == net.minecraft.item.Items.AIR ? TurtleHooks.dropItem(type, random) : item;
	}

	/** Everything {@link #pick} chooses from under these conditions. */
	public static List<Identifier> options(TurtleType type, Conditions c) {
		List<Identifier> ids = type.drops();
		List<Identifier> narrowed = ids;
		if (type == TurtleTypes.WOODEN || type == TurtleTypes.NETHER_WOOD) {
			List<Identifier> logs = logsFor(c.biome(), c.nether());
			if (type == TurtleTypes.NETHER_WOOD) logs = logs.stream().filter(ids::contains).toList(); // only ever stems
			if (!logs.isEmpty()) narrowed = logs;
		} else if (c.light() != null && multicolor(type)) { // the fur turtle's white wool is not a color choice
			List<Identifier> colored = colored(ids, c.light());
			if (!colored.isEmpty()) narrowed = colored;
		}
		return narrowed;
	}

	/**
	 * The drops in one color: vanilla names colored items {@code <color>_<thing>} (red_dye, red_wool, red_terracotta), so any
	 * multicolor type is covered without its own table. {@code light_blue_wool} does not count as blue.
	 */
	public static List<Identifier> colored(List<Identifier> drops, DyeColor color) {
		String prefix = color.getName() + "_";
		List<Identifier> out = new ArrayList<>();
		for (Identifier id : drops) if (id.getPath().startsWith(prefix)) out.add(id);
		return out;
	}

	/** Has drops in more than one color (rainbow, and any wool or terracotta turtles). */
	public static boolean multicolor(TurtleType type) {
		int colors = 0;
		for (DyeColor d : DyeColor.values()) if (!colored(type.drops(), d).isEmpty()) colors++;
		return colors > 1;
	}

	/**
	 * The logs a wooden turtle grows in a biome, by the biome's name so modded biomes work: birch forests give birch, jungles
	 * jungle, Nether forests their stems, and so on. Any other Nether biome gives either stem; anything unknown gives oak.
	 */
	public static List<Identifier> logsFor(@Nullable Identifier biome, boolean nether) {
		String b = biome == null ? "" : biome.getPath().toLowerCase(Locale.ROOT);
		if (b.contains("crimson")) return mc("crimson_stem");
		if (b.contains("warped")) return mc("warped_stem");
		if (nether || b.contains("nether") || b.contains("soul") || b.contains("basalt")) return mc("crimson_stem", "warped_stem");
		if (b.contains("pale")) return mc("pale_oak_log");
		if (b.contains("cherry")) return mc("cherry_log");
		if (b.contains("mangrove")) return mc("mangrove_log");
		if (b.contains("dark_forest") || b.contains("roofed")) return mc("dark_oak_log");
		if (b.contains("birch")) return mc("birch_log");
		if (b.contains("jungle") || b.contains("bamboo")) return mc("jungle_log");
		if (b.contains("savanna") || b.contains("acacia")) return mc("acacia_log");
		if (b.contains("taiga") || b.contains("grove") || b.contains("snowy") || b.contains("spruce") || b.contains("pine")
			|| b.contains("frozen") || b.contains("windswept")) return mc("spruce_log");
		if (b.isEmpty()) return List.of();
		return mc("oak_log");
	}

	private static List<Identifier> mc(String... paths) {
		List<Identifier> out = new ArrayList<>();
		for (String p : paths) out.add(Identifier.of("minecraft", p));
		return out;
	}

	private Production() {}
}
