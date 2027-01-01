package org.devines.paratech.memetic;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;
import org.devines.paratech.Feat;

import java.util.function.Consumer;

/** A drug with no recipe that costs nothing and is never used up, whoever takes it. */
public class CreativeDrugItem extends Item {
	private final Consumer<PlayerEntity> effect;

	public CreativeDrugItem(Settings settings, Consumer<PlayerEntity> effect) {
		super(settings.maxCount(1).component(DataComponentTypes.CONSUMABLE, ConsumableComponents.DRINK));
		this.effect = effect;
	}

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		super.finishUsing(stack.copy(), world, user);
		if (!world.isClient && user instanceof PlayerEntity player) effect.accept(player);
		return stack;
	}

	/** Creative Amnestics: every cognitohazard of every class, those still to come included. */
	public static void forget(PlayerEntity player) {
		boolean cleared = Cognitohazards.clearAll(player) > 0;
		if (cleared) Feat.HAZARD_CLEARED.by(player);
		player.sendMessage(Text.translatable(cleared ? "message.paratech.amnestics" : "message.paratech.amnestics_nothing").formatted(cleared ? Formatting.GREEN : Formatting.GRAY), true);
	}

	/** The Cognitohazard Blocker: on, and off the next time. */
	public static void block(PlayerEntity player) {
		boolean on = !Cognitohazards.blocked(player);
		Cognitohazards.block(player, on);
		player.sendMessage(Text.translatable(on ? "message.paratech.blocker_on" : "message.paratech.blocker_off").formatted(on ? Formatting.GREEN : Formatting.GRAY), true);
	}
}
