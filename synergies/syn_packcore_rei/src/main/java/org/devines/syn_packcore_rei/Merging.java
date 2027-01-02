package org.devines.syn_packcore_rei;

import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import me.shedaniel.rei.impl.common.registry.displays.ServerDisplayRegistryImpl;
import me.shedaniel.rei.plugin.common.displays.DefaultCampfireDisplay;
import me.shedaniel.rei.plugin.common.displays.cooking.DefaultBlastingDisplay;
import me.shedaniel.rei.plugin.common.displays.cooking.DefaultCookingDisplay;
import me.shedaniel.rei.plugin.common.displays.cooking.DefaultSmeltingDisplay;
import me.shedaniel.rei.plugin.common.displays.cooking.DefaultSmokingDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCraftingDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapedDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapelessDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultShapedDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultShapelessDisplay;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Recipes that make the same thing the same way from different parts, on one page that flips through them. "The same way" is a rule, so new
 * recipes need no list: the same result, number and components, the same slots filled with as many each, and the same {@link VariantDisplay#terms} (time, data).
 *
 * <p>On vanilla's own pages (cooking, crafting), only the recipes of mods, and only those that differ in just one slot: several would not turn over together there.
 */
public final class Merging {
	private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("syn_packcore_rei");

	/** Put every list of pages REI made from this server's recipes through {@link #merge}. */
	static void run(ServerDisplayRegistry registry) {
		if (!(registry instanceof ServerDisplayRegistryImpl impl)) return;
		for (List<Display> all : List.copyOf(registry.getAll().values())) {
			List<Display> before = List.copyOf(all), after = merge(before);
			if (after.size() == before.size()) continue;
			LOGGER.info("{} recipes on {} pages of {}", before.size(), after.size(), before.getFirst().getCategoryIdentifier());
			// all out and in again, to keep the order; REI remembers the recipe a page came from, for a merged one its first
			Map<Display, Object> origins = new IdentityHashMap<>();
			for (Display d : before) origins.put(d, registry.getDisplayOrigin(d));
			for (Display d : before) impl.holder().remove(d);
			for (Display d : after) {
				Display first = origins.containsKey(d) ? d : before.stream().filter(b -> b.getDisplayLocation().equals(d.getDisplayLocation())).findFirst().orElseThrow();
				registry.add(d, origins.get(first));
			}
		}
	}

	/** The same pages in the same order, with those that belong together as one in the place of the first. */
	public static List<Display> merge(List<Display> pages) {
		return oneSlotApart(grouped(pages, d -> d instanceof VariantDisplay v ? key(v) : null, group -> {
			VariantDisplay first = (VariantDisplay) group.getFirst();
			return first.with(group.stream().flatMap(d -> ((VariantDisplay) d).variants().stream()).distinct().toList());
		}));
	}

	private static List<Object> key(VariantDisplay d) {
		return List.of(d.getCategoryIdentifier(), made(d), d.variants().getFirst().slots().stream().map(Merging::amount).toList(), d.terms());
	}

	/** Cooking and crafting pages: for each slot in turn, those that are equal but for what goes in it. */
	private static List<Display> oneSlotApart(List<Display> pages) {
		Set<Display> merged = Collections.newSetFromMap(new IdentityHashMap<>());
		int slots = pages.stream().filter(Merging::isVanillaPage).mapToInt(d -> d.getInputEntries().size()).max().orElse(0);
		for (int s = 0; s < slots; s++) {
			int slot = s;
			pages = grouped(pages, d -> isVanillaPage(d) && !merged.contains(d) && slot < d.getInputEntries().size() && !d.getInputEntries().get(slot).isEmpty() ? key(d, slot) : null, group -> {
				List<EntryIngredient> in = new ArrayList<>(group.getFirst().getInputEntries());
				in.set(slot, EntryIngredient.of(group.stream().flatMap(d -> d.getInputEntries().get(slot).stream()).distinct().toList()));
				Display one = withInputs(group.getFirst(), in);
				merged.add(one);
				return one;
			});
		}
		return pages;
	}

	private static boolean isVanillaPage(Display d) {
		return (d instanceof DefaultSmeltingDisplay || d instanceof DefaultBlastingDisplay || d instanceof DefaultSmokingDisplay || d instanceof DefaultCampfireDisplay || d instanceof DefaultShapedDisplay || d instanceof DefaultShapelessDisplay)
			&& d.getDisplayLocation().filter(id -> !id.getNamespace().equals("minecraft")).isPresent();
	}

	private static List<Object> key(Display d, int slot) {
		List<EntryIngredient> rest = new ArrayList<>(d.getInputEntries());
		EntryIngredient turns = rest.remove(slot);
		Object terms = d instanceof DefaultCookingDisplay c ? List.of(c.xp(), c.cookTime()) : d instanceof DefaultCraftingDisplay c ? List.of(c.getWidth(), c.getHeight()) : ((DefaultCampfireDisplay) d).cookTime();
		return List.of(d.getClass(), made(d), rest, amount(turns), terms);
	}

	private static Display withInputs(Display d, List<EntryIngredient> in) {
		var out = d.getOutputEntries();
		var id = d.getDisplayLocation();
		if (d instanceof DefaultShapedDisplay c) return new DefaultCustomShapedDisplay(in, out, id, c.getWidth(), c.getHeight());
		if (d instanceof DefaultShapelessDisplay) return new DefaultCustomShapelessDisplay(in, out, id);
		if (d instanceof DefaultCampfireDisplay c) return new DefaultCampfireDisplay(in, out, id, c.cookTime().orElseThrow());
		float xp = (float) ((DefaultCookingDisplay) d).xp().orElseThrow();
		double time = ((DefaultCookingDisplay) d).cookTime().orElseThrow();
		return d instanceof DefaultSmeltingDisplay ? new DefaultSmeltingDisplay(in, out, id, xp, time) : d instanceof DefaultBlastingDisplay ? new DefaultBlastingDisplay(in, out, id, xp, time)
			: new DefaultSmokingDisplay(in, out, id, xp, time);
	}

	/** Pages with equal keys (null: never with another) joined, each in the place of its first. */
	private static List<Display> grouped(List<Display> pages, Function<Display, Object> key, Function<List<Display>, Display> join) {
		Map<Object, List<Display>> groups = new LinkedHashMap<>();
		for (Display d : pages) {
			Object k = key.apply(d);
			groups.computeIfAbsent(k == null ? new Object() : k, x -> new ArrayList<>()).add(d);
		}
		return groups.values().stream().map(g -> g.size() == 1 ? g.getFirst() : join.apply(g)).toList();
	}

	private static List<Object> made(Display d) {
		List<Object> out = new ArrayList<>();
		for (EntryIngredient slot : d.getOutputEntries()) for (EntryStack<?> e : slot)
			out.add(e.getValue() instanceof ItemStack s ? List.of(s.getItem(), s.getCount(), s.getComponentChanges()) : e);
		return out;
	}

	/** How much of something a slot takes, whatever it is; 0 for none. */
	private static long amount(EntryIngredient slot) {
		if (slot.isEmpty() || slot.getFirst().isEmpty()) return 0;
		return slot.getFirst().getValue() instanceof ItemStack s ? s.getCount() : slot.getFirst().getValue() instanceof FluidStack f ? f.getAmount() : 1;
	}

	/** For self-tests: each of {@code recipes} is a variant of exactly one page of {@code pages}, and no page has one that isn't there. Says what is wrong, or null. */
	public static String missing(Collection<Identifier> recipes, Collection<? extends Display> pages) {
		Map<net.minecraft.util.Identifier, Integer> on = new HashMap<>();
		for (Display d : pages) for (var id : new HashSet<>(((VariantDisplay) d).variants().stream().map(VariantDisplay.Variant::recipe).toList())) on.merge(id, 1, Integer::sum);
		for (var id : recipes) if (on.getOrDefault(id, 0) != 1) return id + " is on " + on.getOrDefault(id, 0) + " pages";
		return on.size() == recipes.size() ? null : on.size() + " recipes on pages, of " + recipes.size();
	}

	private Merging() {}
}
