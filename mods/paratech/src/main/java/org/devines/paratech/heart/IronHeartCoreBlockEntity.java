package org.devines.paratech.heart;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.Blueprints;
import org.devines.paratech.machine.Ticking;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Runs an Iron Heart: keeps its {@link TheHeart} there, adds up what that is hurt for, calls players when it is left alone too long, and sees to rust. It counts its own ticks,
 * so nothing goes on while it is unloaded. The blocks round it are never replaced; whether it runs is in its block state.
 */
public class IronHeartCoreBlockEntity extends BlockEntity implements Ticking {
	/** Ticks since it was last hurt, up to {@link Tuning#HEART_PATIENCE}; and since it last mended a frame. */
	private int quiet, mending;
	/** Half hearts toward the next ingot. */
	private float hurt;
	/** World time of the last blow and the last wail; for the looks and the sound only, so not saved. */
	private long struck = Long.MIN_VALUE / 2, wailed = Long.MIN_VALUE / 2;
	@Nullable private TheHeart heart;
	/** Who has been told, this time. */
	private final Set<UUID> told = new HashSet<>();
	/** On a player's side: what the server said. */
	private boolean calls;

	public IronHeartCoreBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.IRON_HEART_CORE_BE, pos, state); }

	@Override
	public void setWorld(World world) {
		super.setWorld(world);
		IronHearts.add(this);
	}

	public boolean active() { return getCachedState().get(IronHeartCoreBlock.ACTIVE); }
	public Direction.Axis axis() { return getCachedState().get(IronHeartCoreBlock.AXIS); }
	@Nullable public TheHeart heart() { return heart; }
	public float hurt() { return hurt; }
	public int quiet() { return quiet; }
	public boolean calls() { return world != null && world.isClient ? calls : active() && quiet >= Tuning.HEART_PATIENCE; }
	/** World time of the last blow. */
	public long struck() { return struck; }

	/** For testing and for rigs: as if it had been left alone this long. */
	public void setQuiet(int ticks) { quiet = ticks; markDirty(); }

	/** Whether this block is the core or one of the blocks round it that belong to it. */
	boolean covers(BlockPos at) {
		int x = at.getX() - pos.getX(), y = at.getY() - pos.getY(), z = at.getZ() - pos.getZ();
		if (x == 0 && y == 0 && z == 0) return true;
		IronHeartStructure.Part part = IronHeartStructure.part(axis(), x, y, z);
		return part != null && part != IronHeartStructure.Part.AIR;
	}

	// ---- starting and stopping ------------------------------------------------------------------------------------------

	public void activate(ServerWorld world, Direction.Axis axis) {
		quiet = mending = 0;
		hurt = 0;
		told.clear();
		world.setBlockState(pos, getCachedState().with(IronHeartCoreBlock.ACTIVE, true).with(IronHeartCoreBlock.AXIS, axis));
		Blueprints.done(world, pos);
		keepHeart(world);
		world.playSound(null, pos, SoundEvents.BLOCK_PISTON_EXTEND, SoundCategory.BLOCKS, 2, 0.5f);
		world.playSound(null, pos, SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 2, 0.5f);
		markDirty();
		PackCore.signal("paratech:iron_heart_active");
	}

	/** Back to its blocks, as they are. */
	private void stop(ServerWorld world) {
		gone(world);
		world.setBlockState(pos, getCachedState().with(IronHeartCoreBlock.ACTIVE, false));
		world.playSound(null, pos, SoundEvents.BLOCK_PISTON_CONTRACT, SoundCategory.BLOCKS, 2, 0.5f);
		world.playSound(null, pos, SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.BLOCKS, 2, 0.5f);
		markDirty();
		PackCore.signal("paratech:iron_heart_stopped");
	}

	/** It has stopped, or its core is gone: nothing of it stays behind. */
	void gone(ServerWorld world) {
		hush(world);
		quiet = mending = 0;
		hurt = 0;
		if (heart != null) heart.discard();
		heart = null;
	}

	// ---- running ----------------------------------------------------------------------------------------------------------

	@Override
	public void serverTick(ServerWorld world) {
		if (!active() || !IronHeartStructure.loaded(world, pos)) return;
		IronHeartStructure.Look look = IronHeartStructure.look(world, pos, axis());
		if (look.missing() > 0 || IronHeartStructure.seized(look.rusted())) { stop(world); return; }
		keepHeart(world);
		mend(world, look.rusted());
		if (quiet < Tuning.HEART_PATIENCE) {
			quiet++;
			markDirty();
			if (!calls()) return;
			show(world);
		}
		if (world.getTime() % HeartCall.EVERY == 0) call(world, world.getPlayers());
	}

	/** There is always one, and only one. */
	private void keepHeart(ServerWorld world) {
		Vec3d home = TheHeart.home(pos);
		if (heart == null || heart.isRemoved() || heart.getWorld() != world) {
			heart = null;
			for (TheHeart other : world.getEntitiesByClass(TheHeart.class, new Box(pos), h -> h.getPos().squaredDistanceTo(home) < 1)) other.discard();
			TheHeart made = HeartThings.THE_HEART.create(world, SpawnReason.TRIGGERED);
			if (made == null) return;
			made.refreshPositionAndAngles(home.x, home.y, home.z, 0, 0);
			heart = made;
			world.spawnEntity(made);
		} else if (!heart.getPos().equals(home)) heart.refreshPositionAndAngles(home.x, home.y, home.z, 0, 0);
	}

	/** One frame at a time loses its rust, if it is out of the water. */
	private void mend(ServerWorld world, int rusted) {
		if (rusted == 0) { mending = 0; return; }
		if (++mending < Tuning.HEART_MEND) return;
		mending = 0;
		List<BlockPos> dry = new ArrayList<>();
		for (IronHeartStructure.Spot s : IronHeartStructure.spots(axis())) {
			BlockPos at = pos.add(s.offset());
			if (s.part() == IronHeartStructure.Part.FRAME && world.getBlockState(at).get(IronSheetFrameBlock.RUSTED) && !IronSheetFrameBlock.wet(world, at)) dry.add(at);
		}
		if (dry.isEmpty()) return;
		BlockPos at = dry.get(world.getRandom().nextInt(dry.size()));
		world.setBlockState(at, world.getBlockState(at).with(IronSheetFrameBlock.RUSTED, false));
		world.playSound(null, at, SoundEvents.BLOCK_GRINDSTONE_USE, SoundCategory.BLOCKS, 0.6f, 0.6f);
	}

	// ---- being hurt ---------------------------------------------------------------------------------------------------------

	void hurt(ServerWorld world, DamageSource source, float amount) {
		hurt += Math.min(amount, Tuning.HEART_BLOW_MOST);
		int ingots = (int) (hurt / Tuning.HEART_PER_INGOT);
		hurt -= ingots * Tuning.HEART_PER_INGOT;
		if (calls()) hush(world);
		quiet = 0;
		struck = world.getTime();
		markDirty();
		show(world);
		Vec3d at = side(source);
		for (int left = ingots; left > 0; left -= Items.IRON_INGOT.getMaxCount()) {
			ItemEntity item = new ItemEntity(world, at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT, Math.min(left, Items.IRON_INGOT.getMaxCount())), 0, 0.1, 0);
			item.setToDefaultPickupDelay();
			world.spawnEntity(item);
		}
		world.spawnParticles(ParticleTypes.LAVA, at.x, at.y + 0.2, at.z, 4, 0.2, 0.2, 0.2, 0);
		world.playSound(null, at.x, at.y, at.z, SoundEvents.ENTITY_IRON_GOLEM_DAMAGE, SoundCategory.BLOCKS, 1, 0.5f);
		if (struck - wailed >= Tuning.HEART_WAIL) {
			wailed = struck;
			world.playSound(null, pos, HeartThings.WAIL, SoundCategory.BLOCKS, 1, 0.94f + 0.12f * world.getRandom().nextFloat());
		}
	}

	/** Just outside, on the side the blow came from. */
	private Vec3d side(DamageSource source) {
		Entity by = source.getAttacker() != null ? source.getAttacker() : source.getSource();
		Vec3d from = by != null ? by.getPos().add(0, 0.5, 0) : source.getPosition(), middle = pos.toCenterPos();
		double out = TheHeart.SIZE / 2 + 0.3;
		if (from == null) from = middle.add(0, out, 0);
		Vec3d at = new Vec3d(Math.clamp(from.x, middle.x - out, middle.x + out), Math.clamp(from.y, middle.y - out, middle.y + out), Math.clamp(from.z, middle.z - out, middle.z + out));
		return at.equals(from) && new Box(pos).expand(out - 0.5).contains(from) ? new Vec3d(from.x, middle.y + out, from.z) : at; // from within, as a blast might be
	}

	// ---- calling --------------------------------------------------------------------------------------------------------------

	/** Who hears it: everyone in this world this near. */
	public boolean reaches(ServerPlayerEntity player) { return player.isAlive() && player.getWorld() == world && player.squaredDistanceTo(pos.toCenterPos()) <= Tuning.HEART_RANGE * Tuning.HEART_RANGE; }

	/** Calls those in reach, and tells each of them once. Returns how many were told just now. */
	public int call(ServerWorld world, List<? extends ServerPlayerEntity> players) {
		int n = 0;
		for (ServerPlayerEntity p : players) {
			if (!reaches(p)) continue;
			ServerPlayNetworking.send(p, new HeartCall(pos, true));
			if (p.isSpectator() || !told.add(p.getUuid())) continue;
			p.sendMessage(Text.translatable("message.paratech.iron_heart.unfinished").formatted(Formatting.DARK_RED));
			n++;
		}
		return n;
	}

	private void hush(ServerWorld world) {
		told.clear();
		if (calls()) for (ServerPlayerEntity p : world.getPlayers()) ServerPlayNetworking.send(p, new HeartCall(pos, false));
	}

	// ---- what players' games are told -----------------------------------------------------------------------------------------

	private void show(ServerWorld world) { world.getChunkManager().markForUpdate(pos); }

	@Override public Packet<ClientPlayPacketListener> toUpdatePacket() { return BlockEntityUpdateS2CPacket.create(this); }

	@Override
	public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registries) {
		NbtCompound nbt = new NbtCompound();
		nbt.putBoolean("Calls", calls());
		nbt.putLong("Struck", struck);
		return nbt;
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Quiet", quiet);
		nbt.putInt("Mending", mending);
		nbt.putFloat("Hurt", hurt);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		if (nbt.contains("Struck")) { // on a player's side; never saved
			calls = nbt.getBoolean("Calls");
			struck = nbt.getLong("Struck");
			return;
		}
		super.readNbt(nbt, registries);
		quiet = Math.clamp(nbt.getInt("Quiet"), 0, Tuning.HEART_PATIENCE);
		mending = Math.max(0, nbt.getInt("Mending"));
		float saved = nbt.getFloat("Hurt");
		hurt = saved >= 0 && saved < Tuning.HEART_PER_INGOT ? saved : 0;
	}
}
