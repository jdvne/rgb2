package org.devines.paratech.memetic;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.Tuning;

import java.util.List;

/** Drunk: half the time it clears one class F cognitohazard; failing that, one time in five, a class E one. It always hurts. */
public class AmnesiaEssenceItem extends Item {
	public AmnesiaEssenceItem(Settings settings) { super(settings.maxCount(16).component(DataComponentTypes.CONSUMABLE, ConsumableComponents.DRINK)); }

	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		ItemStack left = super.finishUsing(stack, world, user);
		if (world instanceof ServerWorld server) drink(server, user);
		return left;
	}

	public static void drink(ServerWorld world, LivingEntity user) {
		Random random = world.getRandom();
		Cognitohazard cleared = random.nextFloat() < Tuning.ESSENCE_CURE ? Cognitohazards.clearOne(user, 'F', random) : null;
		if (cleared == null && random.nextFloat() < Tuning.ESSENCE_CURE_E) cleared = Cognitohazards.clearOne(user, 'E', random);
		user.damage(world, world.getDamageSources().magic(), Tuning.ESSENCE_DAMAGE);
		if (user instanceof PlayerEntity player) player.sendMessage(cleared == null ? Text.translatable("message.paratech.essence_nothing").formatted(Formatting.GRAY)
			: Text.translatable("message.paratech.essence_cleared", cleared.text()).formatted(Formatting.GREEN), true);
		PackCore.signal("paratech:essence");
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) { tooltip.add(Text.translatable("tooltip.paratech.essence").formatted(Formatting.GRAY)); }
}
