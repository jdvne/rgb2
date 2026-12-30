package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BucketItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What a nursery floor holds. There is one floor to craft ({@link NurseryFloorBlock}, empty); right-clicking it with one of
 * these turns it into that filling's block, which is what the nursery is built from ({@link NurseryRealm}). Another filling
 * swaps, an empty bucket or a shovel takes it out again, and breaking a filled floor drops the floor and any solid filling
 * (the blocks' loot tables): water and lava are just gone.
 */
public enum FloorFilling {
	SAND(Items.SAND, false, SoundEvents.BLOCK_SAND_PLACE, SoundEvents.BLOCK_SAND_BREAK),
	WATER(Items.WATER_BUCKET, true, SoundEvents.ITEM_BUCKET_EMPTY, SoundEvents.ITEM_BUCKET_FILL),
	SOUL_SAND(Items.SOUL_SAND, false, SoundEvents.BLOCK_SOUL_SAND_PLACE, SoundEvents.BLOCK_SOUL_SAND_BREAK),
	LAVA(Items.LAVA_BUCKET, true, SoundEvents.ITEM_BUCKET_EMPTY_LAVA, SoundEvents.ITEM_BUCKET_FILL_LAVA),
	END_STONE(Items.END_STONE, false, SoundEvents.BLOCK_STONE_PLACE, SoundEvents.BLOCK_STONE_BREAK);

	/** What you click with: the block itself, or the full bucket. */
	public final Item item;
	public final boolean fluid;
	private final SoundEvent in, out;

	FloorFilling(Item item, boolean fluid, SoundEvent in, SoundEvent out) {
		this.item = item;
		this.fluid = fluid;
		this.in = in;
		this.out = out;
	}

	/** The floor block with this in it. */
	public Block block() {
		return switch (this) {
			case SAND -> ModAutomation.NURSERY_DRY;
			case WATER -> ModAutomation.NURSERY_WET;
			case SOUL_SAND -> ModAutomation.NURSERY_SOUL;
			case LAVA -> ModAutomation.NURSERY_LAVA;
			case END_STONE -> ModAutomation.NURSERY_END;
		};
	}

	/** What is in this floor, or null (an empty floor, or no floor at all). */
	public static @Nullable FloorFilling of(Block floor) {
		for (FloorFilling f : values()) if (floor == f.block()) return f;
		return null;
	}

	private static @Nullable FloorFilling by(ItemStack stack) {
		for (FloorFilling f : values()) if (stack.isOf(f.item)) return f;
		return null;
	}

	/** Blocks and buckets do their usual thing on a loose nursery part, so you can build without sneaking; anything else gets the hint. */
	static boolean passes(PlayerEntity player) {
		Item held = player.getMainHandStack().getItem();
		return held instanceof BlockItem || held instanceof BucketItem;
	}

	/**
	 * A click on a nursery block with {@code stack}: fills, swaps or empties a floor. Null if this click is not about the
	 * filling, so the block does what it would have done.
	 *
	 * <p>In a formed nursery its own dimension's materials, buckets and shovels still open the screen; only another
	 * dimension's material changes the floor. That takes the nursery apart, so it must be empty first.
	 */
	static @Nullable ActionResult use(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		FloorFilling now = of(state.getBlock());
		if (now == null && !state.isOf(ModAutomation.NURSERY_FLOOR)) return null;
		FloorFilling next = by(stack);
		boolean scoop = now != null && (now.fluid ? stack.isOf(Items.BUCKET) : stack.isIn(ItemTags.SHOVELS));
		if (next == null && !scoop) return null;
		boolean formed = now != null && state.get(NurseryBlock.FORMED);
		if (formed && (scoop || NurseryRealm.of(next.block()) == NurseryRealm.of(state.getBlock()))) return null;
		// the rules a bucket or a placed block follows: spawn protection, and adventure mode's can_place_on
		if (!world.canPlayerModifyAt(player, pos) || !player.canPlaceOn(pos.offset(hit.getSide()), hit.getSide(), stack)) return null;
		if (next == now) return ActionResult.CONSUME; // full of it already: don't pour a second bucket over it
		if (world.isClient) return ActionResult.SUCCESS;
		if (formed && world.getBlockEntity(pos) instanceof NurseryBlockEntity n && !n.vacant()) {
			player.sendMessage(Text.translatable("message.cheloniculture.nursery_floor_busy"), true);
			return ActionResult.SUCCESS;
		}

		Block floor = next == null ? ModAutomation.NURSERY_FLOOR : next.block();
		world.setBlockState(pos, floor.getDefaultState().with(Properties.WATERLOGGED, state.get(Properties.WATERLOGGED)), Block.NOTIFY_ALL);
		world.playSound(null, pos, next == null ? now.out : next.in, SoundCategory.BLOCKS, 1f, 1f);
		world.emitGameEvent(player, next == null ? now.fluid ? GameEvent.FLUID_PICKUP : GameEvent.BLOCK_CHANGE : next.fluid ? GameEvent.FLUID_PLACE : GameEvent.BLOCK_CHANGE, pos);
		player.incrementStat(Stats.USED.getOrCreateStat(stack.getItem()));
		pay(stack, now, next, player, hand);

		if (formed) player.sendMessage(Text.translatable("message.cheloniculture.nursery_apart"), true);
		else if (next != null) {
			NurseryBlock.Problem p = NurseryBlock.problem(world, pos);
			if (p == NurseryBlock.Problem.EMPTY || p == NurseryBlock.Problem.MIXED) player.sendMessage(p.text(), true);
		}
		return ActionResult.SUCCESS;
	}

	/** Takes the new filling out of the hand and gives the old one back. Creative uses nothing up and gets nothing back. */
	private static void pay(ItemStack stack, @Nullable FloorFilling now, @Nullable FloorFilling next, PlayerEntity player, Hand hand) {
		if (next == null) {
			if (now.fluid) player.setStackInHand(hand, ItemUsage.exchangeStack(stack, player, new ItemStack(now.item)));
			else stack.damage(1, player, LivingEntity.getSlotForHand(hand));
		} else if (next.fluid) {
			// one bucket pours in and, if there was a fluid, scoops the old one up
			ItemStack left = now != null && now.fluid && !player.isInCreativeMode() ? new ItemStack(now.item) : BucketItem.getEmptiedStack(stack, player);
			player.setStackInHand(hand, ItemUsage.exchangeStack(stack, player, left));
		} else stack.decrementUnlessCreative(1, player);
		if (now != null && !now.fluid && !player.isInCreativeMode()) player.getInventory().offerOrDrop(new ItemStack(now.item));
	}
}
