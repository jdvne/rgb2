package org.devines.syn_eateverything_rubies;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import org.devines.eateverything.EatCommand;
import org.devines.eateverything.ModBlocks;
import org.devines.eateverything.ModFoods;
import org.devines.packcore.PackCore;
import org.devines.rubies.recipe.ModRecipes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * With the burr mill, coleslaw's makings must be milled: mustard seeds grind into Mustard Powder (2), peppercorns into
 * Black Pepper (2), and oily seeds (pumpkin, melon, cabbage; a sunflower gives 3) into Oil Drops. Mustard is then 2 powder
 * + a bottle, oil 2 drops + a bottle, and coleslaw takes black pepper. Eateverything's hand recipes for mustard, oil and
 * peppercorn coleslaw carry a {@code packcore:mods_enabled} load condition that drops them while this synergy is on.
 * Every recipe names one item per slot (no tags or either/or lists) so recipe viewers show it plainly.
 * Recipes are JSON in data/syn_eateverything_rubies/recipe/.
 */
public class SynEateverythingRubies implements ModInitializer {
	public static final String MOD_ID = "syn_eateverything_rubies";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		SynItems.register();
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(e -> e.addAfter(ModFoods.PEPPERCORNS, SynItems.BLACK_PEPPER, SynItems.MUSTARD_POWDER, SynItems.OIL_DROPS));
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of("eateverything", "eateverything")))
			.register(e -> e.addAfter(ModFoods.PEPPERCORNS, SynItems.BLACK_PEPPER, SynItems.MUSTARD_POWDER, SynItems.OIL_DROPS));
		EatCommand.EXTRA_CHECKS.add((world, at, check) -> selftest(world, check));
		if (FabricLoader.getInstance().isModLoaded("tryitout") && PackCore.isEnabled("tryitout")) MillTutorial.register();
		LOGGER.info("Synergy: eateverything + rubies loaded");
	}

	private static void selftest(ServerWorld world, BiConsumer<Boolean, String> check) {
		record Grind(Item in, Item out, int count) {}
		for (Grind g : List.of(new Grind(ModBlocks.MUSTARD_SEEDS, SynItems.MUSTARD_POWDER, 2), new Grind(ModFoods.PEPPERCORNS, SynItems.BLACK_PEPPER, 2),
			new Grind(net.minecraft.item.Items.PUMPKIN_SEEDS, SynItems.OIL_DROPS, 1), new Grind(net.minecraft.item.Items.MELON_SEEDS, SynItems.OIL_DROPS, 1),
			new Grind(ModBlocks.CABBAGE_SEEDS, SynItems.OIL_DROPS, 1), new Grind(net.minecraft.item.Items.SUNFLOWER, SynItems.OIL_DROPS, 3))) {
			SingleStackRecipeInput in = new SingleStackRecipeInput(new ItemStack(g.in));
			ItemStack out = world.getRecipeManager().getFirstMatch(ModRecipes.GRINDING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
			check.accept(out.isOf(g.out) && out.getCount() == g.count, "the burr mill grinds " + g.in + " into " + g.count + " " + g.out + ", got " + out);
		}
		check.accept(craft(world, SynItems.MUSTARD_POWDER, SynItems.MUSTARD_POWDER, net.minecraft.item.Items.GLASS_BOTTLE).isOf(ModFoods.MUSTARD), "2 mustard powder + bottle = mustard");
		check.accept(craft(world, SynItems.OIL_DROPS, SynItems.OIL_DROPS, net.minecraft.item.Items.GLASS_BOTTLE).isOf(ModFoods.OIL), "2 oil drops + bottle = oil");
		check.accept(craft(world, ModFoods.CABBAGE, net.minecraft.item.Items.CARROT, ModFoods.MAYONNAISE, ModFoods.VINEGAR, net.minecraft.item.Items.SUGAR,
			ModFoods.MUSTARD, SynItems.BLACK_PEPPER, net.minecraft.item.Items.BOWL).isOf(ModFoods.COLESLAW), "coleslaw takes black pepper");
		check.accept(craft(world, ModFoods.CABBAGE, net.minecraft.item.Items.CARROT, ModFoods.MAYONNAISE, ModFoods.VINEGAR, net.minecraft.item.Items.SUGAR,
			ModFoods.MUSTARD, ModFoods.PEPPERCORNS, net.minecraft.item.Items.BOWL).isEmpty(), "with the mill, coleslaw takes black pepper only (no peppercorn recipe)");
		check.accept(craft(world, ModBlocks.MUSTARD_SEEDS, ModBlocks.MUSTARD_SEEDS, ModBlocks.MUSTARD_SEEDS, net.minecraft.item.Items.GLASS_BOTTLE).isEmpty(), "with the mill, mustard comes from powder only");
		check.accept(craft(world, net.minecraft.item.Items.PUMPKIN_SEEDS, net.minecraft.item.Items.PUMPKIN_SEEDS, net.minecraft.item.Items.PUMPKIN_SEEDS, net.minecraft.item.Items.GLASS_BOTTLE).isEmpty()
			&& craft(world, net.minecraft.item.Items.MELON_SEEDS, net.minecraft.item.Items.MELON_SEEDS, net.minecraft.item.Items.MELON_SEEDS, net.minecraft.item.Items.GLASS_BOTTLE).isEmpty(), "with the mill, oil comes from oil drops only");
	}

	private static ItemStack craft(ServerWorld world, Item... items) {
		List<ItemStack> stacks = new ArrayList<>();
		for (Item i : items) stacks.add(new ItemStack(i));
		while (stacks.size() < 9) stacks.add(ItemStack.EMPTY);
		CraftingRecipeInput in = CraftingRecipeInput.create(3, 3, stacks);
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}
}
