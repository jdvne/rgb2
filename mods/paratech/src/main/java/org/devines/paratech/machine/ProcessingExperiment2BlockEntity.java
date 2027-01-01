package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.ProcessingExperiment2Block.Stage;

/**
 * Takes power while its structure stands, and with {@link Rf#PROCESSING_2_COST} RF turns the block above it into what {@link Mekhanite} says. It leaves alone what it
 * has just made until that is taken out, or it would process that as well.
 */
public class ProcessingExperiment2BlockEntity extends MachineBlockEntity implements Ticking {
	/** What it waits for, for the message: {@code message.paratech.processing_2.<name>}. */
	public enum Status { EMPTY, POWER, HOLDS, FIXED, DONE, WORKING }

	/** What has just come out of it. */
	public enum Result { NONE, MEKHANITE, SCRAP, NOTHING }

	/**
	 * All that players' games are told, for how it looks: how full it is in {@link #FILL_STEPS} steps; the world time at which the work began, -1 if it isn't at it; what the
	 * last work made, once it is done, and when. Sent when one of these changes, so a handful of times for each block.
	 */
	public record Shown(int fill, long began, Result result, long finished) {}

	public static final int FILL_STEPS = 8;

	private Shown shown = new Shown(0, -1, Result.NONE, 0);
	private int work;
	/** What it was working on last tick. */
	private BlockState on = Blocks.AIR.getDefaultState();
	/** What is in it is its own work. */
	private boolean done;

	public ProcessingExperiment2BlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.PROCESSING_EXPERIMENT_2_BE, pos, state, 0, Role.SINK, Rf.PROCESSING_2_COST); }

	public boolean formed() { return getCachedState().get(ProcessingExperiment2Block.STAGE) != Stage.LOOSE; }

	@Override public boolean accepts(boolean fromBuffer) { return formed() && super.accepts(fromBuffer); }

	public Status status() {
		BlockPos at = pos.up();
		BlockState in = world.getBlockState(at);
		if (in.isReplaceable()) return Status.EMPTY; // air, water, fire
		if (done) return Status.DONE;
		if (in.getHardness(world, at) < 0) return Status.FIXED;
		if (holds(world.getBlockEntity(at))) return Status.HOLDS;
		return energy < Rf.PROCESSING_2_COST ? Status.POWER : Status.WORKING;
	}

	/** Whether something would be lost with the block. */
	private static boolean holds(BlockEntity be) { return !Spills.contents(be).isEmpty() || be instanceof Inventory inv && !inv.isEmpty() || be instanceof BeehiveBlockEntity hive && !hive.hasNoBees(); }

	Text message() {
		Status status = status();
		if (status == Status.EMPTY && energy < Rf.PROCESSING_2_COST) status = Status.POWER;
		MutableText text = status == Status.POWER ? Text.translatable("message.paratech.gateway_power", Power.asNumber(energy), Power.asText(Rf.PROCESSING_2_COST)) : Text.translatable("message.paratech.processing_2." + status.name().toLowerCase(java.util.Locale.ROOT));
		return status == Status.WORKING ? text : text.formatted(Formatting.RED);
	}

	public Shown shown() { return shown; }

	private void show(ServerWorld world, Result result, long finished) {
		Shown now = new Shown((int) ((long) energy * FILL_STEPS / Rf.PROCESSING_2_COST), work == 0 ? -1 : shown.began < 0 ? world.getTime() : shown.began, result, finished);
		if (now.equals(shown)) return;
		shown = now;
		world.getChunkManager().markForUpdate(pos);
	}

	@Override
	public void serverTick(ServerWorld world) {
		tick(world);
		show(world, shown.result, shown.finished);
	}

	private void tick(ServerWorld world) {
		if (!formed() || !ProcessingStructure.loaded(world, pos)) return;
		if (ProcessingStructure.mistakes(world, pos, getCachedState().get(ProcessingExperiment2Block.DOOR)) > 0) {
			stage(world, Stage.LOOSE);
			work = 0;
			world.playSound(null, pos, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 1, 1.3f);
			return;
		}
		stage(world, energy >= Rf.PROCESSING_2_COST ? Stage.CHARGED : Stage.FORMED);
		BlockPos at = pos.up();
		BlockState in = world.getBlockState(at);
		if (done && !in.isOf(ModBlocks.ENCODED_SCRAP) && !in.isOf(ModBlocks.MEKHANITE_BLOCK)) { done = false; markDirty(); }
		if (status() != Status.WORKING || !in.isOf(on.getBlock())) { work = 0; on = in; return; }
		if (work++ == 0) world.playSound(null, at, SoundEvents.BLOCK_BEACON_POWER_SELECT, SoundCategory.BLOCKS, 1, 0.7f);
		if (work % 4 == 0) world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.45, 0.45, 0.45, 0.05);
		if (work >= Rf.PROCESSING_2_TICKS) process(world, at, in);
	}

	private void process(ServerWorld world, BlockPos at, BlockState in) {
		work = 0;
		setEnergy(energy - Rf.PROCESSING_2_COST);
		Block out = Mekhanite.of(world.getServer()).process(world.getServer(), in);
		world.setBlockState(at, out.getDefaultState());
		done = out != Blocks.AIR;
		markDirty();
		show(world, out == ModBlocks.MEKHANITE_BLOCK ? Result.MEKHANITE : done ? Result.SCRAP : Result.NOTHING, world.getTime());
		world.playSound(null, at, out == ModBlocks.MEKHANITE_BLOCK ? SoundEvents.BLOCK_END_PORTAL_FRAME_FILL : done ? SoundEvents.BLOCK_ANVIL_LAND : SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.BLOCKS, 1, done ? 0.6f : 1);
		world.spawnParticles(done ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SMOKE, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 40, 0.4, 0.4, 0.4, 0.1);
		if (out == ModBlocks.MEKHANITE_BLOCK) PackCore.signal("paratech:mekhanite");
		stage(world, energy >= Rf.PROCESSING_2_COST ? Stage.CHARGED : Stage.FORMED);
	}

	private void stage(ServerWorld world, Stage stage) {
		BlockState state = getCachedState();
		if (state.get(ProcessingExperiment2Block.STAGE) != stage) world.setBlockState(pos, state.with(ProcessingExperiment2Block.STAGE, stage));
	}

	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return null; }

	@Override public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }

	@Override
	public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
		NbtCompound nbt = new NbtCompound();
		nbt.putByte("Fill", (byte) shown.fill);
		nbt.putLong("Began", shown.began);
		nbt.putByte("Result", (byte) shown.result.ordinal());
		nbt.putLong("Finished", shown.finished);
		return nbt;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putBoolean("Done", done);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		if (nbt.contains("Fill")) { // on a player's side; never saved
			shown = new Shown(nbt.getByte("Fill"), nbt.getLong("Began"), Result.values()[Math.floorMod(nbt.getByte("Result"), Result.values().length)], nbt.getLong("Finished"));
			return;
		}
		super.readNbt(nbt, registries);
		done = nbt.getBoolean("Done");
	}
}
