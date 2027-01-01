package org.devines.paratech.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockMirror;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Processing Experiment 2, the heart of a {@link ProcessingStructure}. Used, it shows how to build that, says what is wrong with it, or takes it into use. The blocks
 * around it stay what they are: the finished look is drawn over them ({@code client/HullRenderer}) for as long as the state here says so, so none can be lost.
 */
public class ProcessingExperiment2Block extends PoweredBlock {
	/** On its own; built around; and with all the power it needs as well. */
	public enum Stage implements StringIdentifiable {
		LOOSE, FORMED, CHARGED;

		@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	}

	/** What using it did. */
	public enum Used { BLUEPRINT, WRONG, FORMED, STATUS }

	public static final EnumProperty<Stage> STAGE = EnumProperty.of("stage", Stage.class);
	/** The side the trapdoor is on, once it is built. */
	public static final EnumProperty<Direction> DOOR = EnumProperty.of("door", Direction.class, Direction.Type.HORIZONTAL);

	public ProcessingExperiment2Block(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(STAGE, Stage.LOOSE).with(DOOR, Direction.NORTH));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(s -> new ProcessingExperiment2Block(s, type)); }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { super.appendProperties(builder); builder.add(STAGE, DOOR); }
	@Override protected BlockState rotate(BlockState state, BlockRotation rotation) { return state.with(DOOR, rotation.rotate(state.get(DOOR))); }
	@Override protected BlockState mirror(BlockState state, BlockMirror mirror) { return state.with(DOOR, mirror.apply(state.get(DOOR))); }

	/** In a finished one, a block in hand goes on top of it, where it is worked on. */
	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (state.get(STAGE) != Stage.LOOSE && hit.getSide() == Direction.UP && stack.getItem() instanceof BlockItem) return ActionResult.PASS;
		return super.onUseWithItem(stack, state, world, pos, player, hand, hit);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world instanceof ServerWorld sw && player instanceof ServerPlayerEntity sp) use(sw, pos, sp);
		return ActionResult.SUCCESS;
	}

	public static Used use(ServerWorld world, BlockPos pos, ServerPlayerEntity player) {
		if (world.getBlockState(pos).get(STAGE) != Stage.LOOSE) {
			if (world.getBlockEntity(pos) instanceof ProcessingExperiment2BlockEntity be) player.sendMessage(be.message(), true);
			return Used.STATUS;
		}
		Direction door = ProcessingStructure.nearest(world, pos, player.getHorizontalFacing().getOpposite());
		int mistakes = ProcessingStructure.mistakes(world, pos, door);
		if (mistakes == 0) {
			form(world, pos, door);
			player.sendMessage(Text.translatable("message.paratech.processing_2.formed"), true);
			return Used.FORMED;
		}
		if (GlobalPos.create(world.getRegistryKey(), pos).equals(Blueprints.shown(player))) {
			Blueprints.hide(player);
			player.sendMessage(Text.translatable("message.paratech.processing_2.wrong", mistakes, ProcessingStructure.spots(door).size()).formatted(Formatting.RED), true);
			return Used.WRONG;
		}
		Blueprints.show(player, pos, door);
		return Used.BLUEPRINT;
	}

	/** Takes a finished structure into use. */
	public static void form(ServerWorld world, BlockPos pos, Direction door) {
		world.setBlockState(pos, world.getBlockState(pos).with(STAGE, Stage.FORMED).with(DOOR, door));
		Blueprints.done(world, pos);
		world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1, 1.3f);
		PackCore.signal("paratech:processing_2_formed");
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && !world.isClient) Blueprints.done(world, pos);
		super.onStateReplaced(state, world, pos, newState, moved);
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType options) {
		for (int i = 1; i <= 2; i++) tooltip.add(Text.translatable("tooltip.paratech.processing_experiment_2_" + i).formatted(Formatting.GRAY));
	}
}
