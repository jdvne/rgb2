package org.devines.cheloniculture.automation;

import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Holds at most one cargo and hands it on after {@link TubeBlock#ticksPerBlock} (half as long when water-filled). Waits if the way is blocked or full. */
public class TubeBlockEntity extends SyncedBlockEntity {
	public static final int TICKS_PER_BLOCK = 20;

	private Cargo cargo;
	private int progress;
	/** The direction the cargo is moving, for the renderer. */
	private Direction heading = Direction.NORTH;
	/** The last level direction it traveled, which it keeps facing while going up or down. */
	private Direction facing = Direction.NORTH;
	/** Where it will leave this block, for the renderer; null while there is nowhere to go. */
	private Direction exit;

	public TubeBlockEntity(BlockPos pos, BlockState state) { super(ModAutomation.TUBE_BE, pos, state); }

	@Nullable public Cargo cargo() { return cargo; }
	public Direction heading() { return heading; }
	public int progress() { return progress; }
	public Direction facing() { return facing; }
	@Nullable public Direction exit() { return exit; }

	/** Cargo is coming in moving {@code d}, having last faced {@code level}. */
	void head(Direction d, Direction level) {
		heading = d;
		facing = d.getAxis().isHorizontal() ? d : level;
	}

	public void put(Cargo c) {
		cargo = c;
		progress = 0;
		Tubes.Step step = world instanceof ServerWorld sw ? Tubes.route(sw, pos, c) : null;
		exit = step == null ? null : step.direction();
		sync();
	}

	/** Only advances the animation. */
	public static void clientTick(World world, BlockPos pos, BlockState state, TubeBlockEntity be) {
		if (be.cargo != null) be.progress++;
	}

	public static void tick(World world, BlockPos pos, BlockState state, TubeBlockEntity be) {
		if (be.cargo == null || !(world instanceof ServerWorld sw) || ++be.progress < TubeBlock.ticksPerBlock(state)) return;
		be.progress = 0;
		Tubes.Step step = Tubes.route(sw, pos, be.cargo);
		if (step == null) return; // nowhere to go yet; try again later
		BlockPos next = pos.offset(step.direction());
		if (step.kind() == Tubes.Kind.OUT) {
			// out of the open end, or inside the tube's own space if something solid is in the way
			BlockPos at = sw.getBlockState(next).getCollisionShape(sw, next).isEmpty() ? next : pos;
			var turtle = be.cargo.turtle().orElseThrow();
			if (turtle.spawn(sw, at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5) == null) return;
		} else if (step.kind() == Tubes.Kind.MACHINE && Tubes.portAt(sw, next) instanceof TubePort port) {
			port.receive(be.cargo);
		} else if (sw.getBlockEntity(next) instanceof TubeBlockEntity tube && tube.cargo == null) {
			tube.head(step.direction(), be.facing);
			tube.put(be.cargo);
		} else {
			return;
		}
		be.cargo = null;
		be.sync();
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		putList(nbt, "Cargo", Cargo.CODEC, cargo == null ? List.of() : List.of(cargo), registries);
		nbt.putInt("Heading", heading.getId());
		nbt.putInt("Facing", facing.getId());
		if (exit != null) nbt.putInt("Exit", exit.getId());
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		List<Cargo> list = getList(nbt, "Cargo", Cargo.CODEC, registries);
		cargo = list.isEmpty() ? null : list.get(0);
		heading = Direction.byId(nbt.getInt("Heading"));
		facing = nbt.contains("Facing") ? Direction.byId(nbt.getInt("Facing")) : Direction.NORTH;
		exit = nbt.contains("Exit") ? Direction.byId(nbt.getInt("Exit")) : null;
		progress = 0;
	}
}
