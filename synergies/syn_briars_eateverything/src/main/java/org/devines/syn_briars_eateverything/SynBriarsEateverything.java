package org.devines.syn_briars_eateverything;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.FoodComponents;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.AbstractCookingRecipe;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import org.devines.briars.ModBlocks;
import org.devines.eateverything.EatCommand;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.BiConsumer;

/**
 * Kudzu cooks into Kudzu Chips (issue #42), in a furnace, a smoker or over a campfire like kelp. They fill as much as dried
 * kelp but take as long to eat as any other food. Recipes are JSON in data/syn_briars_eateverything/recipe/.
 */
public class SynBriarsEateverything implements ModInitializer {
	public static final String MOD_ID = "syn_briars_eateverything";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static Item chips;

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(MOD_ID, "kudzu_chips"));
		chips = Registry.register(Registries.ITEM, key, new Item(new Item.Settings().registryKey(key).food(FoodComponents.DRIED_KELP)));
		ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK).register(e -> e.addAfter(Items.DRIED_KELP, chips));
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, Identifier.of("eateverything", "eateverything"))).register(e -> e.add(chips));
		EatCommand.EXTRA_CHECKS.add((world, at, check) -> selftest(world, check));
		LOGGER.info("Synergy: briars + eateverything loaded");
	}

	private static void selftest(ServerWorld world, BiConsumer<Boolean, String> check) {
		cooks(world, RecipeType.SMELTING, "a furnace", check);
		cooks(world, RecipeType.SMOKING, "a smoker", check);
		cooks(world, RecipeType.CAMPFIRE_COOKING, "a campfire", check);
		ItemStack stack = new ItemStack(chips), kelp = new ItemStack(Items.DRIED_KELP);
		check.accept(stack.get(DataComponentTypes.FOOD).equals(kelp.get(DataComponentTypes.FOOD)), "kudzu chips restore the same as dried kelp");
		PlayerEntity eater = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		int time = stack.getMaxUseTime(eater);
		check.accept(time == new ItemStack(Items.BREAD).getMaxUseTime(eater) && time > kelp.getMaxUseTime(eater), "...but take as long to eat as bread, got " + time);
	}

	private static <T extends AbstractCookingRecipe> void cooks(ServerWorld world, RecipeType<T> type, String where, BiConsumer<Boolean, String> check) {
		SingleStackRecipeInput kudzu = new SingleStackRecipeInput(new ItemStack(ModBlocks.KUDZU_ITEM)), kelp = new SingleStackRecipeInput(new ItemStack(Items.KELP));
		T recipe = world.getRecipeManager().getFirstMatch(type, kudzu, world).map(r -> r.value()).orElse(null);
		T like = world.getRecipeManager().getFirstMatch(type, kelp, world).map(r -> r.value()).orElseThrow();
		check.accept(recipe != null && recipe.craft(kudzu, world.getRegistryManager()).isOf(chips) && recipe.getCookingTime() == like.getCookingTime(),
			where + " cooks kudzu into chips, as fast as kelp");
	}
}
