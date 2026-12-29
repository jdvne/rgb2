package org.devines.paratech;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Guide to Hide Tanning Vol. 3: every {@link Rf#GUIDE_TICKS} of reading, a copper nugget falls out. It is never used up. */
public class GuideItem extends Item {
	/** Lines of the description; read together they are Noah's text. */
	public static final int LINES = 3;
	/** Players whose next nugget comes quickly ({@code /paratech read}). Only the server looks: it decides when a read ends. */
	public static final Set<UUID> HURRIED = ConcurrentHashMap.newKeySet();

	public GuideItem(Settings settings) { super(settings.maxCount(1)); }

	/** What one read gives, by hand or by machine. */
	public static ItemStack nugget() { return new ItemStack(ModItems.COPPER_NUGGET); }

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		user.setCurrentHand(hand);
		return ActionResult.CONSUME;
	}

	@Override
	public int getMaxUseTime(ItemStack stack, LivingEntity user) {
		return user != null && !user.getWorld().isClient && HURRIED.contains(user.getUuid()) ? Rf.GUIDE_HURRIED_TICKS : Rf.GUIDE_TICKS;
	}

	@Override
	public void usageTick(World world, LivingEntity user, ItemStack stack, int left) {
		if (!world.isClient && left % Rf.GUIDE_PAGE_TICKS == 0) world.playSound(null, user.getBlockPos(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 0.6f, 0.9f + world.random.nextFloat() * 0.2f);
	}

	/** The book stays in hand, so holding the button on starts the next read. */
	@Override
	public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
		if (!world.isClient && user instanceof PlayerEntity player) {
			HURRIED.remove(player.getUuid());
			player.dropItem(nugget(), false);
		}
		return stack;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		for (int i = 1; i <= LINES; i++) tooltip.add(Text.translatable("tooltip.paratech.guide_" + i).formatted(Formatting.GRAY));
	}
}
