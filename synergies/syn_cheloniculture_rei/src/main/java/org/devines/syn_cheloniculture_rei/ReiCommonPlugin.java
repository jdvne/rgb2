package org.devines.syn_cheloniculture_rei;

import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.settings.EntrySettingsAdapterRegistry;
import me.shedaniel.rei.api.common.entry.type.EntryTypeRegistry;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.item.ItemStack;
import org.devines.packcore.PackCore;

import java.util.function.BiFunction;

/** rei_common entrypoint: the turtle entry type, and which mod our potions belong to. */
public class ReiCommonPlugin implements REICommonPlugin {
	@Override
	public void registerEntryTypes(EntryTypeRegistry registry) {
		if (!PackCore.isEnabled(ReiClientPlugin.MOD_ID)) return;
		registry.register(TurtleEntries.TYPE, TurtleEntries.DEFINITION);
	}

	/** Our potions are {@code minecraft:potion} stacks; list them (mod tooltip, "@" search) under the mod that brews them. */
	@Override
	public void registerEntrySettingsAdapters(EntrySettingsAdapterRegistry registry) {
		if (!PackCore.isEnabled(ReiClientPlugin.MOD_ID)) return;
		registry.register(VanillaEntryTypes.ITEM, EntryStack.Settings.CONTAINING_NS, (entry, settings, value) -> {
			String ns = potionNamespace(entry.getValue());
			if (!"cheloniculture".equals(ns)) return value;
			BiFunction<EntryStack<?>, String, String> ours = (stack, original) -> ns;
			return ours;
		});
	}

	private static String potionNamespace(ItemStack stack) {
		return stack.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT)
			.potion().flatMap(p -> p.getKey()).map(k -> k.getValue().getNamespace()).orElse(null);
	}
}
