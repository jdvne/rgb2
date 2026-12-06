package org.devines.syn_eateverything_rubies;

import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;

/** What the burr mill makes from coleslaw's makings. Loaded (and so registered) only when the synergy is on. */
public final class SynItems {
	public static final Item MUSTARD_POWDER = item("mustard_powder");
	public static final Item BLACK_PEPPER = item("black_pepper");
	public static final Item OIL_DROPS = item("oil_drops");

	private static Item item(String name) {
		RegistryKey<Item> key = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(SynEateverythingRubies.MOD_ID, name));
		return Registry.register(Registries.ITEM, key, new Item(new Item.Settings().registryKey(key)));
	}

	static void register() {} // forces class load

	private SynItems() {}
}
