package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.structure.StructureContext;
import net.minecraft.structure.StructurePiece;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.world.BuiltStructure.Kind;

import java.util.Map;

/** The one piece of a {@link BuiltStructure}; its origin is the ground block the layout's (0, 0, 0) stands for. */
public class BuiltPiece extends StructurePiece {
	private final Kind kind;
	private final BlockPos origin;
	private final BlockRotation rotation;
	private final long seed;

	public BuiltPiece(Kind kind, BlockPos origin, BlockRotation rotation, long seed) {
		super(ModWorld.BUILT_PIECE, 0, box(kind, origin, rotation));
		this.kind = kind;
		this.origin = origin;
		this.rotation = rotation;
		this.seed = seed;
	}

	public BuiltPiece(NbtCompound nbt) {
		super(ModWorld.BUILT_PIECE, nbt);
		kind = Kind.valueOf(nbt.getString("Kind"));
		origin = NbtHelper.toBlockPos(nbt, "Origin").orElse(BlockPos.ORIGIN);
		rotation = BlockRotation.values()[nbt.getInt("Rot")];
		seed = nbt.getLong("Seed");
	}

	@Override
	protected void writeNbt(StructureContext context, NbtCompound nbt) {
		nbt.putString("Kind", kind.name());
		nbt.put("Origin", NbtHelper.fromBlockPos(origin));
		nbt.putInt("Rot", rotation.ordinal());
		nbt.putLong("Seed", seed);
	}

	/** Where a layout position ends up in the world. */
	public static BlockPos place(BlockPos local, BlockPos origin, BlockRotation rotation) { return origin.add(local.rotate(rotation)); }

	private static BlockBox box(Kind kind, BlockPos origin, BlockRotation rotation) {
		int r = Drones.LARGE_RADIUS;
		return kind == Kind.DEAD_LARGE_DRONE
			? BlockBox.create(origin.add(-r, Drones.LARGE_LOW, -r), origin.add(r, Drones.LARGE_HIGH, r))
			: BlockBox.create(place(new BlockPos(StaircaseLayout.X0, -StaircaseLayout.BOTTOM - 1, StaircaseLayout.Z0), origin, rotation),
				place(new BlockPos(StaircaseLayout.X1, -StaircaseLayout.ROOF, StaircaseLayout.Z1), origin, rotation));
	}

	@Override
	public void generate(StructureWorldAccess world, StructureAccessor structures, ChunkGenerator generator, Random random, BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
		build(world, chunkBox);
	}

	/** Build the part inside {@code clip}. Also used by the commands and the self test. */
	public void build(StructureWorldAccess world, BlockBox clip) {
		if (kind == Kind.DEAD_LARGE_DRONE) drone(world, clip); else staircase(world, clip);
	}

	private void staircase(StructureWorldAccess world, BlockBox clip) {
		for (int d = StaircaseLayout.BOTTOM + 1; d >= StaircaseLayout.ROOF; d--)
			for (int x = StaircaseLayout.X0; x <= StaircaseLayout.X1; x++) for (int z = StaircaseLayout.Z0; z <= StaircaseLayout.Z1; z++) {
				BlockState state = StaircaseLayout.at(x, z, d);
				if (state != null) set(world, clip, place(new BlockPos(x, -d, z), origin, rotation), state.rotate(rotation));
			}
	}

	private void drone(StructureWorldAccess world, BlockBox clip) {
		for (Map.Entry<BlockPos, BlockState> e : Drones.large(seed).entrySet()) {
			BlockPos p = place(e.getKey(), origin, rotation);
			set(world, clip, p, e.getValue());
			// a foot over lower ground reaches down to it
			if (e.getKey().getY() != 0) continue;
			for (int y = 1; y <= -Drones.LARGE_LOW; y++) {
				BlockPos under = p.down(y);
				if (!clip.contains(under) || !world.getBlockState(under).getCollisionShape(world, under).isEmpty()) break;
				set(world, clip, under, ModBlocks.DRONE_SHELL.getDefaultState());
			}
		}
	}

	private static void set(StructureWorldAccess world, BlockBox clip, BlockPos pos, BlockState state) {
		if (clip.contains(pos)) world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}
}
