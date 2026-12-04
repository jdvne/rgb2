package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModItems;
import org.jetbrains.annotations.Nullable;

/** One block of a tide gate's ring. Right-click it with a pearl to set the pearl into it, like an eye in an end portal frame. */
public class TideFrameBlock extends Block {
	public static final BooleanProperty PEARLED = BooleanProperty.of("pearled");

	public TideFrameBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(PEARLED, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(PEARLED); }

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (!stack.isOf(ModItems.PEARL)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (state.get(PEARLED) && TidePortal.find(world, pos, true) == null) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (!world.isClient) insertPearl(world, pos, stack, player);
		return ActionResult.SUCCESS;
	}

	/** Sets a pearl into the frame (if it has none) and opens the gate once all eight are in. True if the gate opened. */
	public static boolean insertPearl(World world, BlockPos pos, ItemStack stack, @Nullable PlayerEntity player) {
		BlockState state = world.getBlockState(pos);
		if (!state.isOf(ModAutomation.TIDE_FRAME)) return false;
		if (!state.get(PEARLED)) {
			world.setBlockState(pos, state.with(PEARLED, true), Block.NOTIFY_ALL);
			if (player == null || !player.isInCreativeMode()) stack.decrement(1);
			world.playSound(null, pos, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.BLOCKS, 1f, 1.4f);
		}
		boolean opened = TidePortal.tryOpen(world, pos);
		if (player != null) {
			TidePortal.Gate ring = TidePortal.find(world, pos, false);
			if (opened) player.sendMessage(Text.translatable("message.cheloniculture.tide_gate_open"), true);
			else if (ring != null) {
				long done = ring.frames().stream().filter(p -> TidePortal.pearled(world.getBlockState(p))).count();
				player.sendMessage(Text.translatable("message.cheloniculture.tide_gate_pearls", done, 8), true);
			}
		}
		return opened;
	}
}
