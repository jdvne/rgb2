package org.devines.paratech.machine;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorageUtil;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.function.Supplier;

/** Also filled, or emptied, with a bucket in hand. */
public class DrugMachineBlock extends LitPoweredBlock {
	public DrugMachineBlock(Settings settings, Supplier<BlockEntityType<?>> type) { super(settings, type); }

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		// the client can't tell which fluids it takes, so it lets the server decide
		if (world.getBlockEntity(pos) instanceof DrugMachineBlockEntity machine && (DrugMachineBlockEntity.holdsFluid(stack) || stack.isOf(Items.BUCKET)))
			return world.isClient || FluidStorageUtil.interactWithFluidStorage(machine.tank, player, hand) ? ActionResult.SUCCESS : ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		return super.onUseWithItem(stack, state, world, pos, player, hand, hit);
	}
}
