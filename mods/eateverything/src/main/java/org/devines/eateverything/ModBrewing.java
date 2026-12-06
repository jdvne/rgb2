package org.devines.eateverything;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potions;
import org.jetbrains.annotations.Nullable;

/**
 * Brewing stand rules for mead and vinegar, brewed the traditional way: fill the bottle slots with honey bottles (or
 * mead) and brew Yeast into them. Honey Bottle + Yeast = Mead; Mead + Yeast = Vinegar. Neither is a potion, so vanilla's
 * brewing registry and slots can't handle them: the mixins in {@code mixin/} ask here first.
 * Holds no registry entries of its own, so the mixins loading it never register anything when the mod is off.
 */
public final class ModBrewing {
	private static Item mead, vinegar, yeast; // set by register(); null while the mod is off

	/** What brewing {@code input} (a bottle slot) with {@code ingredient} makes, or null if it's not one of ours. */
	public static @Nullable ItemStack result(ItemStack ingredient, ItemStack input) {
		if (yeast == null || !ingredient.isOf(yeast)) return null;
		if (input.isOf(Items.HONEY_BOTTLE)) return new ItemStack(mead);
		if (input.isOf(mead)) return new ItemStack(vinegar);
		return null;
	}

	public static boolean isIngredient(ItemStack stack) { return yeast != null && stack.isOf(yeast); }

	/** Honey bottles and mead may go in the brewing stand's bottle slots. */
	public static boolean isBottle(ItemStack stack) { return mead != null && (stack.isOf(Items.HONEY_BOTTLE) || stack.isOf(mead)); }

	public static boolean isWater(ItemStack stack) {
		return stack.isOf(Items.POTION) && stack.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT)
			.potion().map(p -> p.equals(Potions.WATER)).orElse(false);
	}

	public static ItemStack water() { return PotionContentsComponent.createStack(Items.POTION, Potions.WATER); }

	static void register() {
		mead = ModFoods.MEAD;
		vinegar = ModFoods.VINEGAR;
		yeast = ModFoods.YEAST;
	}

	private ModBrewing() {}
}
