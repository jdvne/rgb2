package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ConnectingBlock;
import net.minecraft.block.HopperBlock;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.power.ElectronumWireBlock;
import org.devines.paratech.tube.TubeBlock;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What is joined to each side of the blocks one can see into, so that a cable ends in a socket and not in the opening of a frame. It is worked out
 * from the two blocks' states alone, by the client as it draws a chunk ({@code client/JointModel}), and is no block state itself: nothing to save, nothing
 * out of date in an old world, and it shows just when the wire or tube beside it is drawn as reaching the block. The models are from tools/gen_paratech_models.py.
 */
public final class Joints {
	public enum Kind implements StringIdentifiable {
		/** Electronum Wire, or a machine right beside this one that power passes to or from. */
		CABLE,
		/** The end of a tube, or a hopper's spout. */
		TUBE,
		/** Copper dust, at the foot of a side or lying on top. */
		DUST;

		@Override public String asString() { return name().toLowerCase(Locale.ROOT); }
	}

	/** Another mod's block on a side of one of ours; null if it isn't joined. */
	public interface Foreign { @Nullable Kind at(BlockState self, Direction side, BlockState neighbor); }

	public static final List<Foreign> FOREIGN = new ArrayList<>();

	/** Everything of {@link ModBlocks#OPENWORK} that anything joins. The first Thaumaturgy Experiment, the Glyph Experiment and the Reconstitution Table take neither power nor items from outside. */
	public static final List<Block> BLOCKS = ModBlocks.OPENWORK.stream().filter(b -> b != ModBlocks.THAUMATURGY_EXPERIMENT && b != ModBlocks.GLYPH_EXPERIMENT && b != ModBlocks.RECONSTITUTION_TABLE).toList();

	@Nullable
	public static Kind at(BlockView world, BlockPos pos, BlockState self, Direction side) {
		BlockState neighbor = world.getBlockState(pos.offset(side));
		if (neighbor.isAir() || !BLOCKS.contains(self.getBlock())) return null;
		Kind kind = joined(self, side, neighbor);
		return kind != null && has(self.getBlock(), kind, side) ? kind : null;
	}

	@Nullable
	private static Kind joined(BlockState self, Direction side, BlockState neighbor) {
		Direction back = side.getOpposite();
		Block block = neighbor.getBlock();
		if (block instanceof TubeBlock) return neighbor.get(TubeBlock.ENDS.get(back)).container() ? Kind.TUBE : null;
		if (block instanceof HopperBlock) return neighbor.get(HopperBlock.FACING) == back ? Kind.TUBE : null;
		if (!(self.getBlock() instanceof PoweredBlock)) return null;
		if (block instanceof ElectronumWireBlock) return neighbor.get(ConnectingBlock.FACING_PROPERTIES.get(back)) ? Kind.CABLE : null;
		if (block instanceof PoweredBlock) return passes(self, gives(block), takes(block), block == ModBlocks.ELECTRONUM_BATTERY_BANK) ? Kind.CABLE : null;
		for (Foreign f : FOREIGN) {
			Kind kind = f.at(self, side, neighbor);
			if (kind != null) return kind;
		}
		return null;
	}

	// ---- machines that touch ---------------------------------------------------------------------------------------

	private static boolean generates(Block b) { return b instanceof PerpetualMotionBlock || b instanceof SpawnerGeneratorBlock || b == ModBlocks.CREATIVE_GENERATOR; }
	private static boolean gives(Block b) { return generates(b) || b == ModBlocks.ELECTRONUM_BATTERY_BANK || b == ModBlocks.POWER_BRIDGE; }
	private static boolean takes(Block b) { return !generates(b); }

	/** Whether power passes between one of our machines and one beside it, either way. Buffers never feed buffers. */
	public static boolean passes(BlockState self, boolean gives, boolean takes, boolean buffer) {
		Block b = self.getBlock();
		return !(buffer && b == ModBlocks.ELECTRONUM_BATTERY_BANK) && (gives(b) && takes || gives && takes(b));
	}

	// ---- models ----------------------------------------------------------------------------------------------------

	/** Whether there is a model for this: dust comes in at the foot of a side or lies on a full top, and only machines with power have to do with it or with cables. */
	public static boolean has(Block block, Kind kind, Direction side) {
		if (kind == Kind.TUBE) return true;
		return block instanceof PoweredBlock && (kind == Kind.CABLE || side != Direction.DOWN && !(side == Direction.UP && block == ModBlocks.GATEWAY_EXPERIMENT));
	}

	/** Quarter turns from north, by way of east. */
	private static int turns(Direction d) { return (d.getHorizontalQuarterTurns() + 2) % 4; }

	/** How often the model for this side is turned: with the block, or if it has no front, from the north side to this one. */
	public static int turns(BlockState self, Direction side) {
		if (self.contains(FacingPoweredBlock.FACING)) return turns(self.get(FacingPoweredBlock.FACING));
		return side.getAxis().isHorizontal() ? turns(side) : 0;
	}

	/** The model, before it is turned. Blocks with no front have one for all four sides, called north. */
	public static Identifier model(BlockState self, Kind kind, Direction side) {
		Direction from = side;
		if (side.getAxis().isHorizontal()) for (int i = turns(self, side); i > 0; i--) from = from.rotateYCounterclockwise();
		String end = "_" + kind.asString() + "_" + from.asString();
		return Registries.BLOCK.getId(self.getBlock()).withPath(name -> "block/joint/" + name + end);
	}

	private Joints() {}
}
