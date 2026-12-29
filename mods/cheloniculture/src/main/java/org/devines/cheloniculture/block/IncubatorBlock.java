package org.devines.cheloniculture.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.climate.Climate;
import net.minecraft.util.math.random.Random;

public class IncubatorBlock extends BlockWithEntity {
	public static final MapCodec<IncubatorBlock> CODEC = createCodec(IncubatorBlock::new);

	/** Number of clutches inside (0-3); selects how many egg clusters the model shows. */
	public static final IntProperty EGGS = IntProperty.of("eggs", 0, 3);

	public IncubatorBlock(Settings settings) {
		super(settings);
		setDefaultState(Climate.basic(getStateManager().getDefaultState().with(EGGS, 0)));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		builder.add(EGGS);
		Climate.appendProperties(builder);
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) { Climate.ambience(state, world, pos, random); }

	@Override
	protected MapCodec<IncubatorBlock> getCodec() { return CODEC; }

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new IncubatorBlockEntity(pos, state); }

	@Override
	protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return world.isClient ? null : validateTicker(type, ModBlocks.INCUBATOR_BE, IncubatorBlockEntity::tick);
	}

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof IncubatorBlockEntity old) old.returnOldModifier(player);
		if (stack.isOf(ModItems.INCUBATOR_CLIMATE_KIT)) {
			if (!world.isClient) {
				if (state.get(Climate.CLIMATE)) player.sendMessage(Text.translatable("message.cheloniculture.already_upgraded"), true);
				else {
					world.setBlockState(pos, state.with(Climate.CLIMATE, true));
					stack.decrementUnlessCreative(1, player);
					world.playSound(null, pos, SoundEvents.BLOCK_SMITHING_TABLE_USE, SoundCategory.BLOCKS, 0.8f, 1.1f);
				}
			}
			return ActionResult.SUCCESS;
		}
		if (state.get(Climate.CLIMATE) && (Climate.isSample(stack) || Climate.isDye(stack))) {
			if (!world.isClient && world.getBlockEntity(pos) instanceof IncubatorBlockEntity be) {
				Climate.swapIn(player, stack, be, Climate.isDye(stack) ? IncubatorBlockEntity.SLOT_LAMP : IncubatorBlockEntity.SLOT_BIOME);
				be.syncLook();
			}
			return ActionResult.SUCCESS;
		}
		if (!stack.isOf(Items.TURTLE_EGG)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (!world.isClient && world.getBlockEntity(pos) instanceof IncubatorBlockEntity be) {
			int taken = be.addEggs(stack.getCount(), org.devines.cheloniculture.world.NestEggs.parentsOf(stack),
				org.devines.cheloniculture.world.NestEggs.isWild(stack), world.getRandom());
			if (taken > 0) {
				stack.decrementUnlessCreative(taken, player);
				world.playSound(null, pos, SoundEvents.ENTITY_TURTLE_LAY_EGG, SoundCategory.BLOCKS, 0.5f, 1.1f);
			} else {
				player.sendMessage(Text.translatable("message.cheloniculture.incubator_full"), true);
			}
		}
		return ActionResult.SUCCESS;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof IncubatorBlockEntity be) {
			be.returnOldModifier(player);
			player.openHandledScreen(be);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof IncubatorBlockEntity be) {
			// the eggs come back as items that keep their clutch (parents, tank potion)
			for (IncubatorClutch c : be.clutches()) ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, org.devines.cheloniculture.world.NestEggs.of(c));
		}
		if (!state.isOf(newState.getBlock()) && world instanceof net.minecraft.server.world.ServerWorld sw && world.getBlockEntity(pos) instanceof IncubatorBlockEntity be) {
			be.waiting().forEach(t -> t.spawn(sw, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
		}
		if (!state.isOf(newState.getBlock()) && !world.isClient && state.get(Climate.CLIMATE)) {
			ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(ModItems.INCUBATOR_CLIMATE_KIT));
		}
		ItemScatterer.onStateReplaced(state, newState, world, pos); // spills every machine slot
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
