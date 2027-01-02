package org.devines.gunner.item;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.gunner.Arsenal;
import org.devines.gunner.Enchants;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;

import java.util.List;

/** A gun. What it does when fired is in {@code shoot/}; the keys are read by {@code client/GunControl}. */
public class GunItem extends Item {
	public final Gun gun;

	public GunItem(Gun gun, Settings settings) {
		super(settings);
		this.gun = gun;
	}

	public static int rounds(ItemStack stack) { return stack.getOrDefault(ModData.AMMO, 0); }

	public static void setRounds(ItemStack stack, int rounds) { stack.set(ModData.AMMO, rounds); }

	public static boolean isSilenced(ItemStack stack) { return hasSilencer(stack) && Gun.of(stack).silenceable(); }

	/** A revolver from before those couldn't have one may: it does nothing there, and comes off as from any other gun. */
	public static boolean hasSilencer(ItemStack stack) { return Gun.of(stack) != null && stack.contains(ModData.SILENCED); }

	public static boolean isBottomless(ItemStack stack) { return Enchants.level(stack, Enchants.BOTTOMLESS_CLIP) > 0; }

	/** A gun with its magazine full: for loot, mobs and kits. */
	public static ItemStack loaded(Gun gun) {
		ItemStack stack = new ItemStack(gun.item());
		setRounds(stack, gun.stats.magazine());
		return stack;
	}

	/** One of the one-handed guns in each hand. */
	public static boolean isAkimbo(ItemStack main, ItemStack off) {
		Gun a = Gun.of(main), b = Gun.of(off);
		return a != null && b != null && a.hold == Gun.Hold.ONE_HAND && b.hold == Gun.Hold.ONE_HAND;
	}

	/** Every way into an inventory ends here within a tick. */
	@Override
	public void inventoryTick(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
		if (entity instanceof ServerPlayerEntity player) Arsenal.obtained(player);
	}

	@Override public boolean canMine(BlockState state, World world, BlockPos pos, PlayerEntity miner) { return false; }

	/** Spending a round changes the stack, which must not look like drawing another gun. */
	@Override public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack old, ItemStack now) { return false; }

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("tooltip.gunner.rounds", gun.ammo.item().getName(), rounds(stack), gun.stats.magazine()).formatted(Formatting.GRAY));
		if (hasSilencer(stack)) tooltip.add(Text.translatable(gun.silenceable() ? "tooltip.gunner.silenced" : "tooltip.gunner.silencer_useless").formatted(Formatting.GRAY));
	}
}
