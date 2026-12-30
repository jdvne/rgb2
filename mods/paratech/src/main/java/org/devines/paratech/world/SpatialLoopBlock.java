package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.PositionFlag;
import net.minecraft.entity.player.PlayerPosition;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModItems;
import org.devines.paratech.mixin.TeleportAccessor;

/**
 * Invisible and walk-through. A player who steps in is put {@link StaircaseLayout#PERIOD} blocks higher, where the staircase
 * looks exactly the same, so going down never ends. When a block beside it is broken it vanishes, and so do its neighbors.
 */
public class SpatialLoopBlock extends Block {
	public SpatialLoopBlock(Settings settings) { super(settings); }

	@Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }
	@Override protected boolean isTransparent(BlockState state) { return true; }
	@Override protected float getAmbientOcclusionLightLevel(BlockState state, BlockView world, BlockPos pos) { return 1; }

	/** Only a held data tool can point at it. */
	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return context.isHolding(ModItems.ANOMALOUS_DATA_TOOL) ? VoxelShapes.fullCube() : VoxelShapes.empty();
	}

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction side,
			BlockPos neighborPos, BlockState neighborState, Random random) {
		return neighborState.isAir() ? Blocks.AIR.getDefaultState() : state;
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		if (!(entity instanceof ServerPlayerEntity player) || player.isSpectator() || player.hasVehicle()) return;
		// Until their client confirms a teleport, the server puts the player back here every tick. Lifting them again each time would add up on the
		// client, and only the latest teleport can be confirmed: over a network they would rise for good.
		if (((TeleportAccessor) player.networkHandler).paratech$pendingTeleport() != null) return;
		// one step touches several of these: after the first, the player is no longer here
		if (!player.getBoundingBox().intersects(new Box(pos))) return;
		// blocks only: whoever stands up there must not stop the loop
		if (!world.isBlockSpaceEmpty(player, player.getBoundingBox().offset(0, StaircaseLayout.PERIOD, 0))) return;
		player.networkHandler.requestTeleport(new PlayerPosition(new Vec3d(0, StaircaseLayout.PERIOD, 0), Vec3d.ZERO, 0, 0), PositionFlag.VALUES);
		PackCore.signal("paratech:looped");
	}
}
