package org.devines.syn_cheloniculture_rubies;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.loot.function.SetCountLootFunction;
import net.minecraft.loot.provider.number.UniformLootNumberProvider;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.ModBlocks;
import org.devines.packcore.PackCore;
import org.devines.rubies.ModItems;
import org.devines.rubies.command.RubiesCommand;
import org.devines.rubies.recipe.ModRecipes;

/**
 * Raw ruby used to be a Cheloniculture item found by brushing its gravel nests and ruined labs. The item now lives in
 * Rubies, so this puts it back into those archaeology pools (same weights as before) when both mods are on.
 * The burr mill also grinds end stone into Cheloniculture's crushed end stone (JSON in data/syn_cheloniculture_rubies/recipe/).
 */
public class SynChelonicultureRubies implements ModInitializer {
	public static final String MOD_ID = "syn_cheloniculture_rubies";
	public static final RegistryKey<LootTable> GRAVEL_NEST = key("archaeology/gravel_nest_finds");
	public static final RegistryKey<LootTable> RUINED_LAB = key("archaeology/ruined_lab");

	private static RegistryKey<LootTable> key(String path) {
		return RegistryKey.of(RegistryKeys.LOOT_TABLE, Identifier.of("cheloniculture", path));
	}

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		RubiesCommand.EXTRA_CHECKS.add((world, check) -> {
			SingleStackRecipeInput in = new SingleStackRecipeInput(new ItemStack(Items.END_STONE));
			ItemStack out = world.getRecipeManager().getFirstMatch(ModRecipes.GRINDING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
			check.accept(out.isOf(ModBlocks.CRUSHED_END_STONE.asItem()) && out.getCount() == 1, "end stone grinds into one crushed end stone, got " + out);
		});
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (key.equals(GRAVEL_NEST)) table.modifyPools(pool -> pool.with(ItemEntry.builder(ModItems.RAW_RUBY).weight(1)));
			else if (key.equals(RUINED_LAB)) table.modifyPools(pool -> pool.with(ItemEntry.builder(ModItems.RAW_RUBY).weight(2)
				.apply(SetCountLootFunction.builder(UniformLootNumberProvider.create(1, 2)))));
		});
	}
}
