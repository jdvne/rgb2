package org.devines.gunner.mob;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.goal.GoToWalkTargetGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.mob.AbstractSkeletonEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.devines.gunner.Gun;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.wave.Waves;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/**
 * A grunt: to a dog what a piglin is to a pig, always armed, after players and skeletons. It stays by its {@link #post} if it has one (Outposts), or tracks down
 * its {@link #quarry} (Grunt Waves).
 */
public class Doglin extends HostileEntity {
	/** What it wears, and the coat under it; only looks. */
	public static final int OUTFITS = 3;
	private static final TrackedData<Integer> OUTFIT = DataTracker.registerData(Doglin.class, TrackedDataHandlerRegistry.INTEGER);

	/** Guns to draw from, the common ones more than once; and the plainer ones that the first waves have. */
	private static final Gun[] GUNS = {Gun.PISTOL, Gun.PISTOL, Gun.REVOLVER, Gun.REVOLVER, Gun.SMG, Gun.SMG, Gun.SMG, Gun.SHOTGUN, Gun.SHOTGUN, Gun.AK_RIFLE, Gun.AK_RIFLE, Gun.AK_RIFLE,
		Gun.ASSAULT_RIFLE, Gun.ASSAULT_RIFLE, Gun.HUNTING_RIFLE, Gun.HUNTING_RIFLE, Gun.SNIPER_RIFLE, Gun.LIGHT_MACHINE_GUN, Gun.CLIP_SHOTGUN, Gun.JUDGE_SHOTGUN};
	private static final Gun[] PLAIN = {Gun.PISTOL, Gun.PISTOL, Gun.REVOLVER, Gun.SMG, Gun.SHOTGUN};

	@Nullable private BlockPos post;
	/** A lookout: fires from where it stands. */
	private boolean holds;
	@Nullable private UUID quarry;
	/** The number of its quarry's wave, 0 for none, and how much longer it tracks them. */
	private int wave, hunting;
	/** So many waves ago that it may despawn. */
	private boolean stale;

	public Doglin(EntityType<? extends Doglin> type, World world) {
		super(type, world);
		experiencePoints = 5;
	}

	public static DefaultAttributeContainer.Builder attributes() {
		return HostileEntity.createHostileAttributes().add(EntityAttributes.MAX_HEALTH, Tuning.DOGLIN_HEALTH).add(EntityAttributes.MOVEMENT_SPEED, Tuning.DOGLIN_SPEED)
			.add(EntityAttributes.FOLLOW_RANGE, Tuning.DOGLIN_SIGHT).add(EntityAttributes.ATTACK_DAMAGE, 3);
	}

	@Override
	protected void initGoals() {
		goalSelector.add(0, new SwimGoal(this));
		goalSelector.add(2, new GunGoal(this, () -> !holds, true));
		goalSelector.add(4, new Hunt());
		goalSelector.add(5, new GoToWalkTargetGoal(this, 1));
		goalSelector.add(7, new WanderAroundFarGoal(this, 0.8) {
			@Override public boolean canStart() { return !holds && super.canStart(); }
		});
		goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 12));
		goalSelector.add(8, new LookAroundGoal(this));
		targetSelector.add(1, new RevengeGoal(this, Doglin.class).setGroupRevenge());
		targetSelector.add(2, new ActiveTargetGoal<>(this, PlayerEntity.class, true));
		targetSelector.add(3, new ActiveTargetGoal<>(this, AbstractSkeletonEntity.class, true));
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		super.initDataTracker(builder);
		builder.add(OUTFIT, 0);
	}

	public int outfit() { return dataTracker.get(OUTFIT); }
	public void setOutfit(int outfit) { dataTracker.set(OUTFIT, Math.floorMod(outfit, OUTFITS)); }

	@Override
	public EntityData initialize(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason reason, @Nullable EntityData data) {
		Random random = world.getRandom();
		setOutfit(random.nextInt(OUTFITS));
		if (Gun.of(getMainHandStack()) == null) draw(random, false);
		if (reason == SpawnReason.NATURAL) setPost(getBlockPos(), false); // an Outpost's, by day
		return super.initialize(world, difficulty, reason, data);
	}

	/** Takes up a gun at random. */
	public void draw(Random random, boolean plain) {
		Gun[] from = plain ? PLAIN : GUNS;
		MobGuns.arm(this, from[random.nextInt(from.length)]);
	}

	/** @param holds never leaves the spot, not even to fight */
	public void setPost(BlockPos at, boolean holds) {
		post = at;
		this.holds = holds;
		setPositionTarget(at, holds ? 1 : Tuning.OUTPOST_BEAT);
	}

	@Nullable public BlockPos post() { return post; }

	/** One of a player's nth wave. */
	public void hunt(UUID quarry, int wave) {
		this.quarry = quarry;
		this.wave = wave;
		hunting = Tuning.WAVE_HUNT;
		getAttributeInstance(EntityAttributes.FOLLOW_RANGE).setBaseValue(Tuning.WAVE_FAR + 12);
		setPersistent();
	}

	public int wave() { return wave; }
	@Nullable public UUID quarry() { return quarry; }

	@Override
	protected void mobTick(ServerWorld world) {
		super.mobTick(world);
		if (hunting > 0) hunting--;
		if (wave > 0 && age % 100 == 0) lookBack(world.getServer().getPlayerManager().getPlayer(quarry));
	}

	/** Whether its wave was so long ago that it may go. */
	public void lookBack(@Nullable PlayerEntity player) { if (player != null) stale = Waves.fought(player) - wave >= Tuning.WAVE_KEPT; }

	@Override public boolean isPersistent() { return super.isPersistent() && !stale; }

	/** No Doglin harms another. */
	@Override protected boolean isInSameTeam(Entity other) { return other instanceof Doglin || super.isInSameTeam(other); }

	/** Day or night is all the same to it. */
	@Override public float getPathfindingFavor(BlockPos pos, WorldView world) { return 0; }
	/** Nor does it age faster in the light, as a zombie does. */
	@Override protected void updateDespawnCounter() {}

	/** By nature only where a structure says so, by day, and not without end. */
	public static boolean canSpawn(EntityType<Doglin> type, ServerWorldAccess world, SpawnReason reason, BlockPos pos, Random random) {
		if (world.getDifficulty() == Difficulty.PEACEFUL || !canMobSpawn(type, world, reason, pos, random)) return false;
		return reason != SpawnReason.NATURAL || isDay(world.toServerWorld()) && world.getEntitiesByClass(Doglin.class, new Box(pos).expand(Tuning.OUTPOST_NEAR), e -> true).size() < Tuning.OUTPOST_MOST;
	}

	/** From sunrise to sunset by the clock, whatever the weather. */
	private static boolean isDay(ServerWorld world) { return world.getTimeOfDay() % 24_000 < 13_000; }

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		nbt.putInt("Outfit", outfit());
		if (post != null) nbt.put("Post", NbtHelper.fromBlockPos(post));
		if (holds) nbt.putBoolean("Holds", true);
		if (quarry != null) {
			nbt.putUuid("Quarry", quarry);
			nbt.putInt("Wave", wave);
			nbt.putInt("Hunting", hunting);
			nbt.putBoolean("Stale", stale);
		}
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		setOutfit(nbt.getInt("Outfit"));
		NbtHelper.toBlockPos(nbt, "Post").ifPresent(p -> setPost(p, nbt.getBoolean("Holds")));
		if (nbt.containsUuid("Quarry")) {
			quarry = nbt.getUuid("Quarry");
			wave = nbt.getInt("Wave");
			hunting = nbt.getInt("Hunting");
			stale = nbt.getBoolean("Stale");
		}
	}

	@Override protected SoundEvent getAmbientSound() { return getTarget() == null ? ModSounds.DOGLIN_AMBIENT : ModSounds.DOGLIN_BARK; }
	@Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.DOGLIN_HURT; }
	@Override protected SoundEvent getDeathSound() { return ModSounds.DOGLIN_DEATH; }
	@Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.ENTITY_WOLF_STEP, 0.15f, 0.8f); }

	/** After its quarry, seen or not, for as long as it tracks them. */
	private final class Hunt extends Goal {
		private int path;

		Hunt() { setControls(EnumSet.of(Control.MOVE)); }

		@Nullable private PlayerEntity player() {
			if (hunting <= 0 || quarry == null) return null;
			PlayerEntity p = getWorld().getPlayerByUuid(quarry);
			return p != null && p.isAlive() && !p.isCreative() && !p.isSpectator() && p.squaredDistanceTo(Doglin.this) < 96 * 96 ? p : null;
		}

		@Override public boolean canStart() { return getTarget() == null && player() != null; }
		@Override public void start() { path = 0; }
		@Override public void stop() { getNavigation().stop(); }

		@Override
		public void tick() {
			PlayerEntity p = player();
			if (p == null || --path > 0) return;
			path = 15;
			getNavigation().startMovingTo(p, 1.1);
		}
	}
}
