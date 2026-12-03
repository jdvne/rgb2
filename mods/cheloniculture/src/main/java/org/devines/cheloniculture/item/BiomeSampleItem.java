package org.devines.cheloniculture.item;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.climate.Climate;

import java.util.List;

/** Use an empty one to record the biome you stand in; sneak-use a recorded one to wipe it. */
public class BiomeSampleItem extends Item {
	public BiomeSampleItem(Settings settings) { super(settings); }

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		Identifier recorded = Climate.biomeOf(stack);
		if (recorded != null && !player.isSneaking()) {
			if (!world.isClient) player.sendMessage(Text.translatable("message.cheloniculture.sample_holds", Climate.biomeName(recorded)), true);
			return ActionResult.SUCCESS;
		}
		if (world.isClient) return ActionResult.SUCCESS;
		if (recorded != null) {
			stack.remove(ModComponents.BIOME);
			player.sendMessage(Text.translatable("message.cheloniculture.sample_wiped"), true);
		} else {
			Identifier here = world.getBiome(player.getBlockPos()).getKey().map(RegistryKey<Biome>::getValue).orElse(null);
			if (here == null) return ActionResult.FAIL;
			ItemStack full = stack.copyWithCount(1);
			full.set(ModComponents.BIOME, here);
			if (stack.getCount() == 1) player.setStackInHand(hand, full);
			else { stack.decrement(1); player.getInventory().offerOrDrop(full); }
			player.sendMessage(Text.translatable("message.cheloniculture.sample_recorded", Climate.biomeName(here)), true);
		}
		world.playSound(null, player.getBlockPos(), SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.PLAYERS, 0.8f, 1f);
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		Identifier biome = Climate.biomeOf(stack);
		tooltip.add(biome != null ? Climate.biomeName(biome).copy().formatted(Formatting.AQUA)
			: Text.translatable("tooltip.cheloniculture.sample_empty").formatted(Formatting.GRAY));
	}
}
