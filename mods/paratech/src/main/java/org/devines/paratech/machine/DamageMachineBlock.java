package org.devines.paratech.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.function.Supplier;

/** Points any of six ways, like the breaking machine. Broken, it lets out the experience it holds. */
public class DamageMachineBlock extends BreakingMachineBlock {
	public DamageMachineBlock(Settings settings, Supplier<BlockEntityType<?>> type) { super(settings, type); }

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(s -> new DamageMachineBlock(s, type)); }

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld sw && world.getBlockEntity(pos) instanceof DamageMachineBlockEntity be) be.dropExperience(sw, Vec3d.ofCenter(pos));
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
