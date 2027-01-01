package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.DamageMachineScreenHandler;

import java.util.Comparator;
import java.util.List;

/**
 * Hurts one mob in the block in front of it at a time, for {@link Rf#DAMAGE_COST} RF a blow, and keeps the items and the experience of those it kills.
 * They drop what they drop for a player ({@link Executioner}). It strikes only while a slot is free; what still doesn't fit falls where the mob was.
 */
public class DamageMachineBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen: {@code gui.paratech.damage.<name>}. */
	public enum Status { WORKING, NOTHING, REFUSED, POWER, FULL, REDSTONE }

	public static final RegistryKey<DamageType> DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id("damage_machine"));
	public static final int SLOTS = 9;
	/** As much experience as the screen can show. */
	private static final int EXPERIENCE_MAX = 1_000_000_000;
	/** Ticks until the next blow. */
	private int cooldown;
	private int experience;
	private Status status = Status.NOTHING;

	public DamageMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.DAMAGE_MACHINE_BE, pos, state, SLOTS, Role.SINK, Rf.DAMAGE_MAX); }

	public BlockPos front() { return pos.offset(getCachedState().get(BreakingMachineBlock.FACING)); }
	public Status status() { return status; }
	public int experience() { return experience; }

	/** Every mob but somebody's pet. Players and armor stands are no mobs. */
	private static boolean prey(MobEntity mob) { return mob.isAlive() && !(mob instanceof TameableEntity pet && pet.isTamed()) && !(mob instanceof AbstractHorseEntity horse && horse.isTame()); }

	/** Those in the block in front, nearest first. */
	private List<MobEntity> mobs(ServerWorld world, BlockPos at) {
		Vec3d from = pos.toCenterPos();
		return world.getEntitiesByClass(MobEntity.class, new Box(at), DamageMachineBlockEntity::prey).stream().sorted(Comparator.comparingDouble(m -> m.squaredDistanceTo(from))).toList();
	}

	@Override
	public void serverTick(ServerWorld world) {
		if (cooldown > 0) { cooldown--; markDirty(); }
		BlockPos at = front();
		if (!world.isPosLoaded(at)) { status = Status.NOTHING; return; }
		if (world.isReceivingRedstonePower(pos)) { status = Status.REDSTONE; return; }
		if (cooldown > 0) return; // and the screen goes on showing how the last blow went
		List<MobEntity> mobs = mobs(world, at);
		if (mobs.isEmpty()) { status = Status.NOTHING; return; }
		if (items.stream().noneMatch(ItemStack::isEmpty)) { status = Status.FULL; return; }
		if (energy < Rf.DAMAGE_COST) { status = Status.POWER; return; }
		status = Status.REFUSED;
		DamageSource source = world.getDamageSources().create(DAMAGE);
		for (MobEntity mob : mobs) if (strike(world, at, mob, source)) { status = Status.WORKING; return; }
	}

	/** False, and free, if it does nothing to this mob: one that can't be hurt, or that something else has only just hurt. */
	private boolean strike(ServerWorld world, BlockPos at, MobEntity mob, DamageSource source) {
		boolean[] hurt = {false};
		Spills.Left left = Spills.during(() -> hurt[0] = Executioner.strike(world, mob, source, Rf.DAMAGE));
		keep(world, at, left);
		if (!hurt[0]) return false;
		setEnergy(energy - Rf.DAMAGE_COST);
		cooldown = Rf.DAMAGE_TICKS;
		markDirty();
		Direction way = getCachedState().get(BreakingMachineBlock.FACING);
		world.playSound(null, pos, SoundEvents.BLOCK_PISTON_EXTEND, SoundCategory.BLOCKS, 0.4f, 1.6f);
		world.spawnParticles(ParticleTypes.CRIT, pos.getX() + 0.5 + 0.7 * way.getOffsetX(), pos.getY() + 0.5 + 0.7 * way.getOffsetY(), pos.getZ() + 0.5 + 0.7 * way.getOffsetZ(), 6, 0.2, 0.2, 0.2, 0.2);
		return true;
	}

	private void keep(ServerWorld world, BlockPos at, Spills.Left left) {
		for (ItemStack rest : store(left.items(), false)) world.spawnEntity(new ItemEntity(world, at.getX() + 0.5, at.getY() + 0.25, at.getZ() + 0.5, rest));
		int fits = Math.min(left.experience(), EXPERIENCE_MAX - experience);
		experience += fits;
		if (left.experience() > fits) ExperienceOrbEntity.spawn(world, at.toCenterPos(), left.experience() - fits);
		if (!left.items().isEmpty() || fits > 0) markDirty();
	}

	/** Give all of it to a player. */
	public void takeExperience(PlayerEntity player) {
		if (experience == 0) return;
		int all = experience;
		experience = 0;
		markDirty();
		player.addExperience(all);
		player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 0.3f, 1);
	}

	/** Let it out, as the machine breaks. */
	void dropExperience(ServerWorld world, Vec3d at) {
		int all = experience;
		experience = 0;
		if (all > 0) ExperienceOrbEntity.spawn(world, at, all);
	}

	@Override public boolean isValid(int slot, ItemStack stack) { return false; }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return true; }
	@Override protected int guiValues() { return 5; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> cooldown > 0 ? Rf.DAMAGE_TICKS - cooldown : 0; case 2 -> Rf.DAMAGE_TICKS; case 3 -> status.ordinal(); default -> experience; }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new DamageMachineScreenHandler(syncId, inv, this, gui); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Cooldown", cooldown);
		nbt.putInt("Experience", experience);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		cooldown = Math.clamp(nbt.getInt("Cooldown"), 0, Rf.DAMAGE_TICKS);
		experience = Math.clamp(nbt.getInt("Experience"), 0, EXPERIENCE_MAX);
	}

	/** Its item never holds the experience, which comes out as it breaks. */
	@Override public void removeFromCopiedStackNbt(NbtCompound nbt) { super.removeFromCopiedStackNbt(nbt); nbt.remove("Experience"); }
}
