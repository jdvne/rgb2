package org.devines.paratech.heart;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.machine.Blueprints;

/**
 * The middle of an {@link IronHeartStructure}. Used, it shows how to build that, says how much is wrong with it, or sets it going. Once walled in it is out of reach, so
 * using any part of the structure with an empty hand does the same ({@link IronHearts}).
 */
public class IronHeartCoreBlock extends BlockWithEntity {
	/** What using it did. */
	public enum Used { BLUEPRINT, WRONG, ACTIVATED, RUNNING }

	public static final BooleanProperty ACTIVE = BooleanProperty.of("active");
	/** The axis its two hollows are on, once it runs. */
	public static final EnumProperty<Direction.Axis> AXIS = Properties.HORIZONTAL_AXIS;

	public IronHeartCoreBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(ACTIVE, false).with(AXIS, Direction.Axis.X));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(IronHeartCoreBlock::new); }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(ACTIVE, AXIS); }
	@Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }
	@Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new IronHeartCoreBlockEntity(pos, state); }

	@Override
	protected BlockState rotate(BlockState state, BlockRotation rotation) {
		return rotation == BlockRotation.CLOCKWISE_90 || rotation == BlockRotation.COUNTERCLOCKWISE_90 ? state.with(AXIS, state.get(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X) : state;
	}

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return world.isClient ? null : (w, p, s, be) -> { if (be instanceof IronHeartCoreBlockEntity core) core.serverTick((ServerWorld) w); };
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world instanceof ServerWorld sw && player instanceof ServerPlayerEntity sp) use(sw, pos, sp);
		return ActionResult.SUCCESS;
	}

	public static Used use(ServerWorld world, BlockPos pos, ServerPlayerEntity player) {
		if (!(world.getBlockEntity(pos) instanceof IronHeartCoreBlockEntity core) || core.active()) return Used.RUNNING;
		Direction.Axis axis = IronHeartStructure.nearest(world, pos, player.getHorizontalFacing().getAxis());
		int mistakes = IronHeartStructure.mistakes(world, pos, axis);
		if (mistakes == 0) {
			core.activate(world, axis);
			return Used.ACTIVATED;
		}
		if (GlobalPos.create(world.getRegistryKey(), pos).equals(Blueprints.shown(player))) {
			Blueprints.hide(player);
			player.sendMessage(Text.translatable("message.paratech.processing_2.wrong", mistakes, IronHeartStructure.spots(axis).size()).formatted(Formatting.RED), true);
			return Used.WRONG;
		}
		Blueprints.show(player, pos, Direction.from(axis, Direction.AxisDirection.POSITIVE));
		PackCore.signal("paratech:iron_heart_blueprint");
		return Used.BLUEPRINT;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld sw) {
			Blueprints.done(world, pos);
			if (world.getBlockEntity(pos) instanceof IronHeartCoreBlockEntity core) core.gone(sw);
		}
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
