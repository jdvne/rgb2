package org.devines.paratech.data;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.mob.ModMobs;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * How each kind and tier of data is had, for whoever looks it up (the REI synergy's pages). The items are worked out from what
 * {@link AnomalyData} records, so new data needs only its description, {@code data.paratech.<name>.how}; the self test asks for it.
 */
public final class DataSources {
	/** Stand-ins for sources that have no item. */
	private static final Map<AnomalyData, Item> STAND_INS = Map.of(AnomalyData.PERPETUAL_MOTION_1, Items.WATER_BUCKET, AnomalyData.SPATIAL_2, ModBlocks.GATEWAY_EXPERIMENT.asItem(),
		AnomalyData.THAUMATURGY_3, ModBlocks.THAUMATURGY_EXPERIMENT_2.asItem());

	public static String key(AnomalyData data) { return "data.paratech." + data.asString() + ".how"; }

	/** "Sneak and use the tool on..." */
	public static MutableText how(AnomalyData data) { return Text.translatable(key(data), (int) Rf.CAPTURE_RANGE); }

	/** An item for every source that has one: blocks, and spawn eggs for monsters. Needs the entity tags, so ask once a world is there. */
	public static Map<AnomalyData, List<Item>> items() {
		Map<AnomalyData, Set<Item>> found = new EnumMap<>(AnomalyData.class);
		for (AnomalyData d : AnomalyData.values()) found.put(d, new LinkedHashSet<>());
		STAND_INS.forEach((d, item) -> found.get(d).add(item));
		for (Block b : Registries.BLOCK) for (var state : b.getStateManager().getStates()) {
			AnomalyData d = AnomalyData.of(state);
			if (d != null && b.asItem() != Items.AIR) found.get(d).add(b.asItem());
		}
		for (EntityType<?> type : Registries.ENTITY_TYPE) {
			AnomalyData d = type == ModMobs.TYPE_BLUE_BEING ? AnomalyData.THAUMATURGY_2 : type.isIn(AnomalyData.TIER_3) ? AnomalyData.MONSTER_3 : type.isIn(AnomalyData.TIER_2) ? AnomalyData.MONSTER_2 : type.getSpawnGroup() == SpawnGroup.MONSTER ? AnomalyData.MONSTER_1 : null;
			SpawnEggItem egg = SpawnEggItem.forEntity(type);
			if (d != null && egg != null) found.get(d).add(egg);
		}
		Map<AnomalyData, List<Item>> out = new EnumMap<>(AnomalyData.class);
		found.forEach((d, items) -> out.put(d, new ArrayList<>(items)));
		return out;
	}

	private DataSources() {}
}
