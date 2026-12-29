package org.devines.cheloniculture;

import net.fabricmc.fabric.api.registry.FabricBrewingRecipeRegistryBuilder;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.recipe.Ingredient;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.genetics.Genetics;

/**
 * The Turtle Tank's modifier items are real potions, brewed in a brewing stand:
 * Awkward Potion + Fermented Spider Eye = Gene Catalyst, Awkward Potion + Amethyst Shard = Genetic Stabilizer.
 * (Their only "effects" are harmless markers that give the bottles their color.)
 */
public final class ModPotions {
	private static final class Marker extends StatusEffect {
		Marker(int color) { super(StatusEffectCategory.NEUTRAL, color); }
	}

	public static final RegistryEntry<StatusEffect> VOLATILE = Registry.registerReference(Registries.STATUS_EFFECT, id("volatile"), new Marker(0xFF8A2E));
	public static final RegistryEntry<StatusEffect> STABILIZED = Registry.registerReference(Registries.STATUS_EFFECT, id("stabilized"), new Marker(0x5C93F0));

	public static final RegistryEntry<Potion> GENE_CATALYST = Registry.registerReference(Registries.POTION, id("gene_catalyst"),
		new Potion("gene_catalyst", new StatusEffectInstance(VOLATILE, 1800)));
	public static final RegistryEntry<Potion> GENETIC_STABILIZER = Registry.registerReference(Registries.POTION, id("genetic_stabilizer"),
		new Potion("genetic_stabilizer", new StatusEffectInstance(STABILIZED, 1800)));

	private static Identifier id(String path) { return Identifier.of(Cheloniculture.MOD_ID, path); }

	/** True for a plain (not splash/lingering) potion of exactly this type. */
	public static boolean is(ItemStack stack, RegistryEntry<Potion> potion) {
		return stack.isOf(Items.POTION) && stack.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT)
			.potion().map(p -> p.equals(potion)).orElse(false);
	}

	/** What this modifier potion does to a clutch; NORMAL for anything else. */
	public static Genetics.Inheritance inheritance(ItemStack stack) {
		return is(stack, GENE_CATALYST) ? Genetics.Inheritance.CATALYZED : is(stack, GENETIC_STABILIZER) ? Genetics.Inheritance.STABILIZED : Genetics.Inheritance.NORMAL;
	}

	/** A Gene Catalyst or Genetic Stabilizer. */
	public static boolean isModifier(ItemStack stack) { return inheritance(stack) != Genetics.Inheritance.NORMAL; }

	public static ItemStack stack(RegistryEntry<Potion> potion) { return PotionContentsComponent.createStack(Items.POTION, potion); }

	public static void register() {
		FabricBrewingRecipeRegistryBuilder.BUILD.register(builder -> {
			builder.registerPotionRecipe(Potions.AWKWARD, Ingredient.ofItem(Items.FERMENTED_SPIDER_EYE), GENE_CATALYST);
			builder.registerPotionRecipe(Potions.AWKWARD, Ingredient.ofItem(Items.AMETHYST_SHARD), GENETIC_STABILIZER);
		});
	}

	private ModPotions() {}
}
