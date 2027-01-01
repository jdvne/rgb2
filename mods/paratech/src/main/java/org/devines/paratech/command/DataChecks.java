package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Language;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataSources;

import java.util.List;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for what the pages say about each tier of data. */
final class DataChecks {
	/** The longest description that fits its page. */
	private static final int LENGTH = 140;

	static void run(ServerWorld world, BiConsumer<Boolean, String> check) {
		var items = DataSources.items();
		for (AnomalyData d : AnomalyData.values()) {
			String how = DataSources.how(d).getString();
			check.accept(Language.getInstance().hasTranslation(DataSources.key(d)) && !how.isBlank(), "nothing says how to get " + d + ": add " + DataSources.key(d) + " to the language file");
			check.accept(how.length() <= LENGTH, "the description of " + d + " is too long for its page: " + how.length());
			for (Item i : items.get(d)) {
				if (!(i instanceof SpawnEggItem egg)) continue;
				Entity mob = egg.getEntityType(world.getRegistryManager(), new ItemStack(egg)).create(world, SpawnReason.COMMAND);
				check.accept(mob != null && AnomalyData.of(mob) == d, i + " is shown for " + d + ", but holds " + (mob == null ? null : AnomalyData.of(mob)));
			}
		}
		check.accept(items.get(AnomalyData.PERPETUAL_MOTION_1).equals(List.of(Items.WATER_BUCKET)) && items.get(AnomalyData.FORMATION_1).equals(List.of(Items.SPAWNER))
			&& items.get(AnomalyData.PROCESSING_1).equals(List.of(ModBlocks.PROCESSING_EXPERIMENT.asItem())) && items.get(AnomalyData.PROCESSING_2).equals(List.of(ModBlocks.MEKHANITE_BLOCK.asItem())) && items.get(AnomalyData.THAUMATURGY_1).size() == 2, "the pages show the blocks that hold data, got " + items);
		check.accept(items.get(AnomalyData.MEMETICS_1).containsAll(ModBlocks.GLYPHS.stream().filter(g -> AnomalyData.of(g.getDefaultState()) == AnomalyData.MEMETICS_1).map(Block::asItem).toList()), "and glyphs");
		check.accept(items.get(AnomalyData.MONSTER_1).size() > 10 && items.get(AnomalyData.MONSTER_2).size() == 7 && items.get(AnomalyData.MONSTER_3).size() == 4, "and monsters");
	}

	private DataChecks() {}
}
