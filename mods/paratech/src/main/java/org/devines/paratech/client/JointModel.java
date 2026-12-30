package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.Baker;
import net.minecraft.client.render.model.GroupableModel;
import net.minecraft.client.render.model.ModelRotation;
import net.minecraft.client.render.model.WrapperBakedModel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockRenderView;
import org.devines.paratech.machine.Joints;
import org.jetbrains.annotations.Nullable;

import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The model of a block one can see into, plus a socket on each side where {@link Joints} finds something joined. That is looked up when the chunk is
 * drawn; a block that changes has those beside it drawn anew, over chunk borders too. Fabric's rendering API, so the same with and without Sodium.
 */
final class JointModel extends WrapperBakedModel {
	private static final Direction[] SIDES = Direction.values();
	private static final Joints.Kind[] KINDS = Joints.Kind.values();

	/** By side, then kind; null where there is no such thing. */
	private final BakedModel[][] joints;

	private JointModel(BakedModel block, BakedModel[][] joints) {
		super(block);
		this.joints = joints;
	}

	static void register() {
		ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelOnLoad().register(ModelModifier.WRAP_PHASE,
			(model, context) -> Joints.BLOCKS.contains(context.state().getBlock()) ? new Unbaked(model, context.state()) : model));
	}

	@Override public boolean isVanillaAdapter() { return false; }

	@Override
	public void emitBlockQuads(QuadEmitter emitter, BlockRenderView world, BlockState state, BlockPos pos, Supplier<Random> random, Predicate<@Nullable Direction> cull) {
		wrapped.emitBlockQuads(emitter, world, state, pos, random, cull);
		for (Direction side : SIDES) {
			Joints.Kind kind = Joints.at(world, pos, state, side);
			if (kind != null) joints[side.ordinal()][kind.ordinal()].emitBlockQuads(emitter, world, state, pos, random, cull);
		}
	}

	private record Unbaked(GroupableModel block, BlockState state) implements GroupableModel {
		@Override
		public void resolve(Resolver resolver) {
			block.resolve(resolver);
			for (Direction side : SIDES) for (Joints.Kind kind : KINDS) if (Joints.has(state.getBlock(), kind, side)) resolver.resolve(Joints.model(state, kind, side));
		}

		@Override
		public BakedModel bake(Baker baker) {
			BakedModel[][] joints = new BakedModel[SIDES.length][KINDS.length];
			for (Direction side : SIDES) for (Joints.Kind kind : KINDS) if (Joints.has(state.getBlock(), kind, side))
				joints[side.ordinal()][kind.ordinal()] = baker.bake(Joints.model(state, kind, side), ModelRotation.get(0, 90 * Joints.turns(state, side)));
			return new JointModel(block.bake(baker), joints);
		}

		@Override public Object getEqualityGroup(BlockState state) { return block.getEqualityGroup(state); }
	}
}
