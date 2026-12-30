package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.power.ElectronumWireBlock;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.world.BuiltStructure.Kind;

import java.util.ArrayList;
import java.util.List;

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

	public BlockPos origin() { return origin; }
	public BlockPos toWorld(BlockPos local) { return place(local, origin, rotation); }

	/** The bounds of a sealed chamber itself. */
	public BlockBox room() { return room(origin, rotation); }
	static BlockBox room(BlockPos origin, BlockRotation rotation) {
		return BlockBox.create(place(new BlockPos(-ChamberLayout.WIDE, 0, -ChamberLayout.LONG), origin, rotation), place(new BlockPos(ChamberLayout.WIDE, ChamberLayout.TOP, ChamberLayout.LONG), origin, rotation));
	}

	private static BlockBox box(Kind kind, BlockPos origin, BlockRotation rotation) {
		// a chunk more on every side, from the blocks that touch it: see generate
		if (kind == Kind.SEALED_CHAMBER) { BlockBox room = room(origin, rotation); return new BlockBox(room.getMinX() - 17, room.getMinY(), room.getMinZ() - 17, room.getMaxX() + 17, room.getMaxY(), room.getMaxZ() + 17); }
		if (kind == Kind.QUIET_LIBRARY) return QuietLibrary.box(origin, rotation);
		if (kind == Kind.MICRO_FACTORY) return BlockBox.create(place(new BlockPos(-MicroFactoryLayout.WIDE, 0, -1), origin, rotation), place(new BlockPos(MicroFactoryLayout.WIDE, MicroFactoryLayout.ROOF, MicroFactoryLayout.Z1), origin, rotation));
		int r = ObeliskLayout.RADIUS;
		return kind == Kind.BASALT_OBELISK
			? BlockBox.create(origin.add(-r, -ObeliskLayout.FOOTING, -r), origin.add(r, ObeliskLayout.TOP, r))
			: BlockBox.create(place(new BlockPos(StaircaseLayout.X0, -StaircaseLayout.BOTTOM - 1, StaircaseLayout.Z0), origin, rotation),
				place(new BlockPos(StaircaseLayout.X1, -StaircaseLayout.ROOF, StaircaseLayout.Z1), origin, rotation));
	}

	@Override
	public void generate(StructureWorldAccess world, StructureAccessor structures, ChunkGenerator generator, Random random, BlockBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
		// sculk spreads into the chunks beside the one it starts in, bricks and all. So every chunk near a chamber, as its last step, puts back all
		// of the chamber it can reach (its neighbors too), and whichever comes last leaves it clean
		if (kind == Kind.SEALED_CHAMBER) chunkBox = new BlockBox(chunkPos.getStartX() - 16, chunkBox.getMinY(), chunkPos.getStartZ() - 16, chunkPos.getEndX() + 16, chunkBox.getMaxY(), chunkPos.getEndZ() + 16);
		build(world, chunkBox);
		if (kind == Kind.SEALED_CHAMBER) ChamberRock.cover(world, chunkBox, room(), seed);
	}

	/** Build the part inside {@code clip}. Also used by the commands and the self test. */
	public void build(StructureWorldAccess world, BlockBox clip) {
		if (kind == Kind.QUIET_LIBRARY) { QuietLibrary.build(world, clip, origin, rotation, seed); return; }
		if (kind == Kind.SEALED_CHAMBER) { ChamberLayout.blocks(seed).forEach((p, state) -> set(world, clip, toWorld(p), state.rotate(rotation))); return; }
		if (kind == Kind.MICRO_FACTORY) factory(world, clip);
		else if (kind == Kind.BASALT_OBELISK) obelisk(world, clip); else staircase(world, clip);
	}

	private void staircase(StructureWorldAccess world, BlockBox clip) {
		for (int d = StaircaseLayout.BOTTOM + 1; d >= StaircaseLayout.ROOF; d--)
			for (int x = StaircaseLayout.X0; x <= StaircaseLayout.X1; x++) for (int z = StaircaseLayout.Z0; z <= StaircaseLayout.Z1; z++) {
				BlockState state = StaircaseLayout.at(x, z, d);
				if (state != null) set(world, clip, place(new BlockPos(x, -d, z), origin, rotation), state.rotate(rotation));
			}
	}

	/** The ground stays as it was (part of not being noticed), with ordinary basalt where it falls away. */
	private void obelisk(StructureWorldAccess world, BlockBox clip) {
		int r = ObeliskLayout.RADIUS;
		for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
			if (!clip.contains(toWorld(new BlockPos(x, 0, z)).withY(clip.getMinY()))) continue;
			for (int y = 0; y >= -ObeliskLayout.FOOTING; y--) {
				BlockPos p = toWorld(new BlockPos(x, y, z));
				if (!world.getBlockState(p).isOpaqueFullCube()) set(world, clip, p, Blocks.SMOOTH_BASALT.getDefaultState());
			}
			for (int y = 1; y <= ObeliskLayout.TOP; y++) {
				BlockState state = ObeliskLayout.at(x, y, z);
				if (state != null) set(world, clip, toWorld(new BlockPos(x, y, z)), state.rotate(rotation));
			}
		}
	}

	private void factory(StructureWorldAccess world, BlockBox clip) {
		List<BlockPos> joined = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(-MicroFactoryLayout.WIDE, 0, -1, MicroFactoryLayout.WIDE, MicroFactoryLayout.ROOF, MicroFactoryLayout.Z1)) {
			BlockPos at = toWorld(p);
			BlockState state = MicroFactoryLayout.at(p, rotation);
			if (state == null || !clip.contains(at)) continue;
			set(world, clip, at, state);
			if (state.getBlock() instanceof TubeBlock || state.getBlock() instanceof ElectronumWireBlock) joined.add(p.toImmutable());
			if (world.getBlockEntity(at) instanceof ProcessingExperimentBlockEntity experiment) experiment.setProcessed(new Processed(Tuning.FACTORY_IRON, Tuning.FACTORY_STEEL, Tuning.FACTORY_SCRANTONUM, 0));
			if (world.getBlockEntity(at) instanceof StorageBlockEntity container) container.stock(MicroFactoryLayout.contents(p, seed));
			if (world.getBlockEntity(at) instanceof CrafterBlockEntity machine) MicroFactoryLayout.fit(machine, p);
		}
		// in a world that is already there (commands, tests) tubes and wires joined up with only what stood before them
		for (BlockPos p : joined) set(world, clip, toWorld(p), MicroFactoryLayout.at(p, rotation));
	}

	static void set(StructureWorldAccess world, BlockBox clip, BlockPos pos, BlockState state) {
		if (clip.contains(pos)) world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}
}
