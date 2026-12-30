package org.devines.paratech.command;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Language;
import org.devines.packcore.Power;
import org.devines.packcore.PowerChecks;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.power.BatteryItem;

import java.util.function.BiConsumer;

/** The self test's part for how power reads: the shared rules ({@link PowerChecks}), and Paratech's own tooltips in both units. */
final class PowerDisplayChecks {
	static void run(ServerWorld world, BiConsumer<Boolean, String> check) {
		PowerChecks.run(world.getRegistryManager(), check);
		PowerChecks.language(Paratech.MOD_ID, check);
		if (!Language.getInstance().hasTranslation("tooltip.paratech.rf")) return; // a server without the mods' language files
		var battery = BatteryItem.setEnergy(new ItemStack(ModItems.ELECTRONUM_BATTERY), 1_234);
		Power.Unit was = Power.shown();
		try {
			for (var unit : Power.Unit.values()) {
				Power.show(unit);
				boolean spu = unit == Power.Unit.SPU;
				says(world, battery, spu ? "123.4 / 500 SPU" : "1,234 / 5,000 RF", check);
				says(world, new ItemStack(ModBlocks.THAUMATURGY_EXPERIMENT_2), spu ? "10,000 SPU" : "100,000 RF", check);
			}
		} finally {
			Power.show(was);
		}
	}

	private static void says(ServerWorld world, ItemStack stack, String amount, BiConsumer<Boolean, String> check) {
		var lines = stack.getTooltip(Item.TooltipContext.create(world), null, TooltipType.BASIC);
		check.accept(lines.stream().anyMatch(l -> l.getString().contains(amount)), stack + "'s tooltip says " + amount + ": " + lines.stream().map(l -> l.getString()).toList());
	}

	private PowerDisplayChecks() {}
}
