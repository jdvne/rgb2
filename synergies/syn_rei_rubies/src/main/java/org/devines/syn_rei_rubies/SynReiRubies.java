package org.devines.syn_rei_rubies;

import io.netty.buffer.Unpooled;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.InputIngredient;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import me.shedaniel.rei.api.common.transfer.info.stack.SlotAccessor;
import me.shedaniel.rei.impl.common.transfer.NewInputSlotCrafter;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import me.shedaniel.rei.plugin.common.displays.cooking.DefaultBlastingDisplay;
import me.shedaniel.rei.plugin.common.displays.cooking.DefaultCookingDisplay;
import me.shedaniel.rei.plugin.common.displays.cooking.DefaultSmeltingDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCraftingDisplay;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultShapedDisplay;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.recipe.BlastingRecipe;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.recipe.ShapelessRecipe;
import net.minecraft.recipe.SmeltingRecipe;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.devines.packcore.PackCore;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.ModItems;
import org.devines.rubies.Spu;
import org.devines.rubies.command.RubiesCommand;
import org.devines.rubies.machine.BurrMillBlockEntity;
import org.devines.rubies.machine.MachiningTableBlockEntity;
import org.devines.rubies.recipe.GrindingRecipe;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.rubies.recipe.ModRecipes;
import org.devines.rubies.screen.BurrMillScreenHandler;
import org.devines.rubies.screen.MachiningTableScreenHandler;
import org.devines.syn_packcore_rei.Merging;
import org.devines.syn_packcore_rei.VariantDisplay.Variant;
import org.devines.syn_packcore_rei.VariantDisplay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** Only here for the self test: the pages themselves come from REI's own entrypoints. */
public class SynReiRubies implements ModInitializer {
	@Override
	public void onInitialize() {
		if (PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) RubiesCommand.EXTRA_CHECKS.add(SynReiRubies::selftest);
	}

	/** Looks at the displays REI made on this server and sends to its players, not at ones made for the test. */
	private static void selftest(ServerWorld world, BiConsumer<Boolean, String> check) {
		BlockPos pos = world.getSpawnPos();
		FakePlayer player = FakePlayer.get(world);
		player.getInventory().clear();
		Map<Identifier, Recipe<?>> recipes = new HashMap<>();
		for (RecipeEntry<?> e : world.getRecipeManager().values()) recipes.put(e.id().getValue(), e.value());
		for (var type : List.of(ModRecipes.GRINDING, ModRecipes.MACHINING)) {
			String wrong = Merging.missing(recipes.entrySet().stream().filter(e -> e.getValue().getType() == type).map(Map.Entry::getKey).toList(), pages(type == ModRecipes.GRINDING ? GrindingDisplay.ID : MachiningDisplay.ID));
			check.accept(wrong == null, "every " + type + " recipe is on one page: " + wrong);
		}

		for (Display d : pages(GrindingDisplay.ID)) {
			GrindingDisplay page = (GrindingDisplay) d;
			turns(page, check);
			for (Display sent : sent(page, world)) check.accept(sent instanceof GrindingDisplay g && same(page, g) && g.ticks == page.ticks, "the page of " + name(page) + " reaches players whole");
			for (Variant v : page.variants()) {
				GrindingRecipe recipe = (GrindingRecipe) recipes.get(v.recipe());
				List<ItemStack> in = first(v.slots());
				check.accept(page.ticks == recipe.grindTime() && in.size() == 1 && recipe.matches(new SingleStackRecipeInput(in.getFirst()), world)
					&& shows(page, recipe.result()), "the page of " + v.recipe() + " shows its recipe");
				var mill = new BurrMillBlockEntity(pos, ModBlocks.BURR_MILL.getDefaultState());
				mill.setWorld(world);
				fill(player, new BurrMillScreenHandler(0, player.getInventory(), mill, mill.gui), page, in, 1);
				check.accept(ItemStack.areEqual(mill.getStack(BurrMillBlockEntity.SLOT_INPUT), in.getFirst()) && player.getInventory().isEmpty(), "REI's + puts the input of " + v.recipe() + " in the mill");
				player.getInventory().clear();
			}
		}
		for (Display d : pages(MachiningDisplay.ID)) {
			MachiningDisplay page = (MachiningDisplay) d;
			turns(page, check);
			for (Display sent : sent(page, world)) check.accept(sent instanceof MachiningDisplay m && same(page, m), "the page of " + name(page) + " reaches players whole");
			for (Variant v : page.variants()) {
				MachiningRecipe recipe = (MachiningRecipe) recipes.get(v.recipe());
				List<ItemStack> in = first(v.slots());
				check.accept(in.size() == MachiningTableBlockEntity.GRID && recipe.matches(new MachiningInput(in), world) && shows(page, recipe.result()), "each layout of " + v.recipe() + " makes it");
				var table = new MachiningTableBlockEntity(pos, ModBlocks.MACHINING_TABLE.getDefaultState());
				table.setWorld(world);
				table.setEnergy(Spu.TABLE_MAX);
				var handler = new MachiningTableScreenHandler(0, player.getInventory(), table, table.gui);
				fill(player, handler, page, in, MachiningTableBlockEntity.GRID);
				Variant laid = page.variants().stream().filter(o -> sameItems(first(o.slots()), in)).findFirst().orElseThrow(); // the same parts: mirrored, the first will do
				check.accept(player.getInventory().isEmpty() && ItemStack.areEqual(handler.getSlot(MachiningTableBlockEntity.GRID).getStack(), recipe.result())
					&& IntStream.range(0, in.size()).allMatch(i -> ItemStack.areEqual(handler.getSlot(i).getStack(), first(laid.slots()).get(i))), "REI's + lays out one whole layout of " + v.recipe());
				handler.onClosed(player);
				player.getInventory().clear();
			}
		}
		mirrored(check);
		merged(world, check);
	}

	/** The burr turns into its mirror image right after the written pattern, on one page; the plate has none. */
	private static void mirrored(BiConsumer<Boolean, String> check) {
		VariantDisplay burr = page(MachiningDisplay.ID, "rubies:burr"), plate = page(MachiningDisplay.ID, "rubies:lithium_plate");
		check.accept(plate != null && plate.variants().size() == 1 && !plate.flips(), "the lithium plate has one layout");
		check.accept(burr != null && burr.variants().size() == 2 && burr.flips(), "the burr has two");
		if (burr == null) return;
		List<ItemStack> written = show(burr, 999), mirror = show(burr, 1_000);
		int w = MachiningInput.WIDTH;
		check.accept(IntStream.range(0, written.size()).allMatch(i -> ItemStack.areEqual(written.get(i), mirror.get(i / w * w + w - 1 - i % w))) && !same(written, mirror) && same(written, show(burr, 2_000)),
			"a second after the burr's pattern comes its mirror image, and then the pattern again");
	}

	/** Whenever a player looks, the slots show one whole variant, and each has its turn. An item looked up keeps the page to the variants with it. */
	private static void turns(VariantDisplay page, BiConsumer<Boolean, String> check) {
		int n = page.variants().size();
		Set<Integer> seen = new HashSet<>();
		for (int s = 0; s < n; s++) {
			List<EntryStack<?>> now = page.shown(s * 1_000L + 500, List.of());
			for (int v = 0; v < n; v++) if (whole(page.variants().get(v), now)) seen.add(v);
		}
		check.accept(seen.size() == n, "the page of " + name(page) + " shows each of its " + n + " layouts in turn, all slots together");
		for (Variant v : page.variants()) for (EntryIngredient slot : v.slots()) for (EntryStack<?> item : slot) for (int s = 0; s < n; s++) {
			List<EntryStack<?>> now = page.shown(s * 1_000L, List.of(item));
			check.accept(now.contains(item) && page.variants().stream().anyMatch(o -> whole(o, now)), "looked up by " + item.getValue() + ", the page of " + name(page) + " shows it in a whole layout");
		}
	}

	private static boolean whole(Variant v, List<EntryStack<?>> shown) {
		return IntStream.range(0, shown.size()).allMatch(i -> v.slots().get(i).isEmpty() ? shown.get(i).isEmpty() : v.slots().get(i).contains(shown.get(i)));
	}

	/** What belongs on one page is, what doesn't isn't, and vanilla's pages lost no recipe. */
	private static void merged(ServerWorld world, BiConsumer<Boolean, String> check) {
		VariantDisplay gravel = pages(GrindingDisplay.ID).stream().filter(d -> shows(d, new ItemStack(Items.GRAVEL))).map(d -> (VariantDisplay) d).findFirst().orElse(null);
		check.accept(gravel != null && gravel.variants().size() == 3 && gravel.getInputEntries().getFirst().size() == 3, "one page has all three stones that grind into gravel");
		check.accept(pages(GrindingDisplay.ID).stream().filter(d -> first(d.getOutputEntries()).getFirst().isOf(ModItems.IRON_DUST)).count() == 2, "an ingot into one iron dust and raw iron into two are apart");

		for (RecipeEntry<?> e : world.getRecipeManager().values()) {
			Display own = switch (e.value()) {
				case SmeltingRecipe r -> new DefaultSmeltingDisplay(new RecipeEntry<>((RegistryKey<Recipe<?>>) e.id(), r));
				case BlastingRecipe r -> new DefaultBlastingDisplay(new RecipeEntry<>((RegistryKey<Recipe<?>>) e.id(), r));
				case ShapedRecipe r -> DefaultCraftingDisplay.of(e);
				case ShapelessRecipe r -> DefaultCraftingDisplay.of(e);
				default -> null;
			};
			if (own == null || e.id().getValue().getNamespace().equals("minecraft")) continue;
			long on = pages(own.getCategoryIdentifier()).stream().filter(d -> covers(d, own)).count();
			check.accept(own instanceof DefaultCraftingDisplay ? on >= 1 : on == 1, e.id().getValue() + " is on one of vanilla's pages, got " + on);
		}
		check.accept(pages(BuiltinPlugin.SMELTING).stream().filter(d -> d instanceof DefaultSmeltingDisplay c && shows(d, new ItemStack(ModItems.LITHIUM_INGOT)) && c.xp().orElse(0) > 0.5).count() == 1, "raw lithium and its ores smelt on one page");

		// the rule itself, on pages made up for it
		Item a = Items.STICK, b = Items.BONE, c = Items.FLINT, out = Items.ARROW;
		Display ab = shaped("t:ab", out, 1, a, b), cb = shaped("t:cb", out, 1, c, b), two = shaped("t:two", out, 2, a, b), cc = shaped("t:cc", out, 1, c, c), vanilla = shaped("minecraft:x", out, 1, b, b);
		List<Display> made = Merging.merge(List.of(two, ab, vanilla, cb));
		check.accept(made.size() == 3 && made.get(0) == two && made.get(2) == vanilla && made.get(1).getInputEntries().get(0).size() == 2 && made.get(1).getInputEntries().get(1).size() == 1
			&& made.get(1).getDisplayLocation().equals(ab.getDisplayLocation()), "crafting recipes one item apart share a page, where the first was; another number made or a recipe of vanilla's doesn't join");
		check.accept(Merging.merge(List.of(ab, cc)).size() == 2, "nor do those two items apart");
	}

	private static Display shaped(String id, Item out, int count, Item... in) {
		return new DefaultShapedDisplay(new RecipeEntry<>(RegistryKey.of(RegistryKeys.RECIPE, Identifier.of(id)), new ShapedRecipe("", net.minecraft.recipe.book.CraftingRecipeCategory.MISC,
			net.minecraft.recipe.RawShapedRecipe.create(Map.of('a', net.minecraft.recipe.Ingredient.ofItem(in[0]), 'b', net.minecraft.recipe.Ingredient.ofItem(in[1])), "ab"), new ItemStack(out, count))));
	}

	/** Whether {@code page} shows all that {@code own} does. */
	private static boolean covers(Display page, Display own) {
		if (!sameEntries(page.getOutputEntries(), own.getOutputEntries()) || page.getInputEntries().size() != own.getInputEntries().size()) return false;
		if (own instanceof DefaultCookingDisplay o && !(page instanceof DefaultCookingDisplay p && p.xp().equals(o.xp()) && p.cookTime().equals(o.cookTime()))) return false;
		return IntStream.range(0, own.getInputEntries().size()).allMatch(i -> page.getInputEntries().get(i).containsAll(own.getInputEntries().get(i)));
	}

	private static String name(Display page) { return page.getDisplayLocation().map(Identifier::toString).orElse("?"); }

	private static List<? extends Display> pages(CategoryIdentifier<?> category) {
		return ServerDisplayRegistry.getInstance().getAll().getOrDefault(category, List.of());
	}

	private static VariantDisplay page(CategoryIdentifier<?> category, String recipe) {
		return pages(category).stream().map(d -> (VariantDisplay) d).filter(d -> d.variants().stream().anyMatch(v -> v.recipe().toString().equals(recipe))).findFirst().orElse(null);
	}

	private static List<ItemStack> show(VariantDisplay page, long millis) { return page.shown(millis, List.of()).stream().map(e -> e.isEmpty() ? ItemStack.EMPTY : e.<ItemStack>castValue()).toList(); }

	private static boolean same(List<ItemStack> a, List<ItemStack> b) { return a.size() == b.size() && IntStream.range(0, a.size()).allMatch(i -> ItemStack.areEqual(a.get(i), b.get(i))); }

	/** The same items in any places. */
	private static boolean sameItems(List<ItemStack> a, List<ItemStack> b) {
		java.util.function.Function<List<ItemStack>, List<String>> sorted = l -> l.stream().filter(s -> !s.isEmpty()).map(ItemStack::toString).sorted().toList();
		return sorted.apply(a).equals(sorted.apply(b));
	}

	private static List<ItemStack> first(List<EntryIngredient> entries) {
		return entries.stream().map(e -> e.isEmpty() ? ItemStack.EMPTY : e.getFirst().<ItemStack>castValue()).toList();
	}

	private static boolean shows(Display page, ItemStack result) {
		return page.getOutputEntries().size() == 1 && ItemStack.areEqual(first(page.getOutputEntries()).getFirst(), result);
	}

	/** The display after a trip through REI's network codec, and through its saved form. */
	private static List<Display> sent(Display page, ServerWorld world) {
		var buf = new RegistryByteBuf(Unpooled.buffer(), world.getRegistryManager());
		try {
			Display.streamCodec().encode(buf, page);
			Display received = Display.streamCodec().decode(buf);
			var ops = world.getRegistryManager().getOps(NbtOps.INSTANCE);
			return List.of(received, Display.codec().parse(ops, Display.codec().encodeStart(ops, page).getOrThrow()).getOrThrow());
		} finally {
			buf.release();
		}
	}

	private static boolean same(VariantDisplay a, VariantDisplay b) {
		return a.getDisplayLocation().equals(b.getDisplayLocation()) && sameEntries(a.getInputEntries(), b.getInputEntries()) && sameEntries(a.getOutputEntries(), b.getOutputEntries())
			&& a.variants().size() == b.variants().size() && IntStream.range(0, a.variants().size()).allMatch(i -> a.variants().get(i).recipe().equals(b.variants().get(i).recipe()) && sameEntries(a.variants().get(i).slots(), b.variants().get(i).slots()));
	}

	private static boolean sameEntries(List<EntryIngredient> a, List<EntryIngredient> b) {
		return a.size() == b.size() && IntStream.range(0, a.size()).allMatch(i -> a.get(i).size() == b.get(i).size()
			&& IntStream.range(0, a.get(i).size()).allMatch(j -> ItemStack.areEqual(a.get(i).get(j).castValue(), b.get(i).get(j).castValue())));
	}

	/** What REI's server side does when a player who has just the items {@code in} clicks the +. */
	private static void fill(FakePlayer player, ScreenHandler handler, Display page, List<ItemStack> in, int inputSlots) {
		for (ItemStack s : in) if (!s.isEmpty()) player.getInventory().insertStack(s.copy());
		List<InputIngredient<ItemStack>> inputs = new ArrayList<>();
		for (var i : page.getInputIngredients(handler, player)) inputs.add(InputIngredient.withType(i, VanillaEntryTypes.ITEM));
		new NewInputSlotCrafter<>(handler, IntStream.range(0, inputSlots).mapToObj(i -> SlotAccessor.fromSlot(handler.getSlot(i))).toList(),
			IntStream.range(0, player.getInventory().main.size()).mapToObj(i -> SlotAccessor.fromPlayerInventory(player, i)).toList(), inputs).fillInputSlots(player, false);
	}
}
