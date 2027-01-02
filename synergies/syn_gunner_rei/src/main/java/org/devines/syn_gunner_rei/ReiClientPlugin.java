package org.devines.syn_gunner_rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.client.BuiltinClientPlugin;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapelessDisplay;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Unit;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;
import org.devines.gunner.ModItems;

import java.util.List;
import java.util.Optional;

/** rei_client entrypoint: a silencer on each gun and off it, which is a recipe REI can't read, and what can't be guessed about guns. */
public class ReiClientPlugin implements REIClientPlugin {
	@Override
	public void registerDisplays(DisplayRegistry registry) {
		if (!SynGunnerRei.enabled()) return;
		for (Gun gun : Gun.values()) {
			if (gun.hold == Gun.Hold.ONE_HAND) info(gun.item(), "pair");
			if (!gun.silenceable()) continue;
			ItemStack plain = new ItemStack(gun.item()), silenced = plain.copy();
			silenced.set(ModData.SILENCED, Unit.INSTANCE);
			registry.add(new DefaultCustomShapelessDisplay(List.of(EntryIngredients.of(plain), EntryIngredients.of(ModItems.SILENCER)), List.of(EntryIngredients.of(silenced)), Optional.empty()));
		}
		info(ModItems.SILENCER, "silencer");
	}

	private static void info(ItemConvertible item, String key) {
		var stack = EntryStacks.of(item);
		BuiltinClientPlugin.getInstance().registerInformation(stack, stack.getValue().getName(), lines -> {
			lines.add(Text.translatable("rei.syn_gunner_rei.info." + key));
			return lines;
		});
	}
}
