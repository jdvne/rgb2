package org.devines.paratech.thaumaturgy;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.Ticking;
import org.jetbrains.annotations.Nullable;

/** The charge, and the countdown. That stands still while the chunk isn't running and goes on afterwards; breaking the block ends it, and what was paid is lost. Has no screen. */
public class ThaumaturgyExperiment2BlockEntity extends MachineBlockEntity implements Ticking {
	/** Ticks until it goes off, or 0. */
	private int fuse;

	public ThaumaturgyExperiment2BlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.THAUMATURGY_EXPERIMENT_2_BE, pos, state, 0, Role.SINK, Rf.THAUMATURGY_2_COST); }

	public boolean counting() { return fuse > 0; }
	public int fuse() { return fuse; }

	public void start(int ticks) {
		fuse = ticks;
		markDirty();
		if (world != null) world.setBlockState(pos, getCachedState().with(ThaumaturgyExperiment2Block.LIT, true));
	}

	/** Seconds left, for the bottom of the screen. */
	public Text message() {
		int seconds = (fuse + 19) / 20;
		return Text.translatable("message.paratech.thaumaturgy_experiment_2", seconds).formatted(seconds <= 3 ? Formatting.RED : Formatting.GOLD);
	}

	@Override
	public void serverTick(ServerWorld world) {
		if (fuse <= 0) return;
		warn(world);
		markDirty();
		if (--fuse == 0) Blasts.detonate(world, pos);
	}

	/** Louder than its reach is wide, faster and higher toward the end; and light drawn in from all round. */
	private void warn(ServerWorld world) {
		double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
		float gone = 1 - Math.min(1, fuse / (float) Tuning.THAUMATURGY_2_COUNTDOWN);
		if (fuse % (fuse > 200 ? 20 : fuse > 60 ? 10 : 4) == 0) world.playSound(null, pos, SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.BLOCKS, 5, 0.6f + 1.4f * gone);
		if (fuse % 40 == 0) world.playSound(null, pos, SoundEvents.BLOCK_BEACON_AMBIENT, SoundCategory.BLOCKS, 5, 0.5f + gone);
		if (fuse % 20 == 0) for (ServerPlayerEntity player : world.getPlayers(p -> p.squaredDistanceTo(x, y, z) <= Tuning.BLAST_WARNING * Tuning.BLAST_WARNING)) player.sendMessage(message(), true);
		world.spawnParticles(ParticleTypes.REVERSE_PORTAL, true, false, x, y + 0.6, z, 2 + (int) (10 * gone), 0.2, 0.4, 0.2, 0.05 + 0.4 * gone);
		if (fuse % 4 == 0) world.spawnParticles(ParticleTypes.FLAME, true, false, x, y + 1 + 3 * gone, z, 3 + (int) (12 * gone), 0.1 + gone, 0.1 + gone, 0.1 + gone, 0.02);
	}

	@Nullable @Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return null; }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Fuse", fuse);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		fuse = Math.min(nbt.getInt("Fuse"), Tuning.THAUMATURGY_2_COUNTDOWN); // it was 30 seconds once
	}

	@Override public void removeFromCopiedStackNbt(NbtCompound nbt) { super.removeFromCopiedStackNbt(nbt); nbt.remove("Fuse"); }
}
