package org.devines.cheloniculture.mixin;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.RideableInventory;
import net.minecraft.entity.Saddleable;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.behavior.Duel;
import org.devines.cheloniculture.behavior.Pack;
import org.devines.cheloniculture.behavior.Flyer;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.Roles;
import org.devines.cheloniculture.behavior.TurtleBrain;
import org.devines.cheloniculture.behavior.TypeTicks;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Grow-up drops and release, plus riding: a saddled mount turtle behaves like other rideable animals (right-click to get
 * on, steer by looking, sneak-click or the inventory key for its saddle; with a chest on,
 * sneak-click opens the chest instead). The overrides below leave other turtles alone.
 */
@Mixin(TurtleEntity.class)
public abstract class TurtleEntityMixin extends AnimalEntity implements Saddleable, RideableInventory, Flyer {
	@Unique private boolean chelo$goalFlying;

	protected TurtleEntityMixin(EntityType<? extends AnimalEntity> type, World world) { super(type, world); }

	@Override public boolean chelo$goalFlying() { return chelo$goalFlying; }

	@Override public void chelo$setGoalFlying(boolean flying) { chelo$goalFlying = flying; }

	@Inject(method = "initGoals", at = @At("TAIL"))
	private void chelo$typeGoals(CallbackInfo ci) {
		TurtleBrain.addGoals((TurtleEntity) (Object) this, goalSelector);
	}

	/** A mining turtle stays exactly where it was put. */
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void chelo$holdStill(Vec3d input, CallbackInfo ci) {
		if (Miner.isMiner((TurtleEntity) (Object) this)) {
			setVelocity(Vec3d.ZERO);
			ci.cancel();
		}
	}

	/** An ender turtle jumps away when hurt. */
	@Override
	public boolean damage(ServerWorld world, DamageSource source, float amount) {
		// a dueling turtle's stray arrows hurt nobody else's turtle
		if (source.getAttacker() instanceof TurtleEntity attacker && Duel.dueling(attacker) && Duel.opponent(attacker) != (Object) this) return false;
		boolean hurt = super.damage(world, source, amount);
		if (hurt && isAlive() && Roles.of((TurtleEntity) (Object) this) == TurtleTypes.ENDER) {
			for (int i = 0; i < 16; i++) {
				double x = getX() + (getRandom().nextDouble() - 0.5) * 12, z = getZ() + (getRandom().nextDouble() - 0.5) * 12;
				if (teleport(x, getY() + getRandom().nextInt(7) - 3, z, true)) {
					world.playSound(null, getBlockPos(), SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.NEUTRAL, 1f, 1f);
					break;
				}
			}
		}
		return hurt;
	}

	/** It may have to swim through lava. */
	@Override public boolean isFireImmune() { return Miner.isMiner((TurtleEntity) (Object) this) || super.isFireImmune(); }

	@Override public boolean isPushable() { return !Miner.isMiner((TurtleEntity) (Object) this) && super.isPushable(); }

	@Override
	public boolean handleFallDamage(float distance, float multiplier, DamageSource source) {
		return !Roles.flies(Roles.of((TurtleEntity) (Object) this)) && super.handleFallDamage(distance, multiplier, source);
	}

	@Override
	protected float getOffGroundSpeed() {
		boolean ridingAir = getControllingPassenger() instanceof PlayerEntity && Roles.flies(Roles.of((TurtleEntity) (Object) this));
		return ridingAir ? getMovementSpeed() * 0.3f : super.getOffGroundSpeed();
	}

	@Inject(method = "onGrowUp", at = @At("TAIL"))
	private void chelo$productiveDrops(CallbackInfo ci) {
		TurtleHooks.onGrowUp((TurtleEntity) (Object) this);
	}

	@Inject(method = "tickMovement", at = @At("TAIL"))
	private void chelo$goToSea(CallbackInfo ci) {
		TurtleEntity self = (TurtleEntity) (Object) this;
		TurtleHooks.seaTick(self);
		if (getWorld() instanceof ServerWorld world) TypeTicks.tick(self, world);
	}

	@Override public boolean canBeSaddled() { return Saddles.canSaddle((TurtleEntity) (Object) this); }

	@Override public boolean isSaddled() { return Saddles.isSaddled((TurtleEntity) (Object) this); }

	@Override
	public void saddle(ItemStack stack, @Nullable SoundCategory category) {
		Saddles.set((TurtleEntity) (Object) this, true);
		if (category != null) getWorld().playSoundFromEntity(null, this, getSaddleSound(), category, 0.5f, 1f);
	}

	@Override public void openInventory(PlayerEntity player) { Saddles.openInventory((TurtleEntity) (Object) this, player); }

	@Override
	public ActionResult interactMob(PlayerEntity player, Hand hand) {
		TurtleEntity self = (TurtleEntity) (Object) this;
		ActionResult special = Miner.interact(self, player, hand);
		if (special == null) special = Pack.interact(self, player, hand);
		if (special == null) special = Loyalty.interact(self, player, hand);
		if (special != null) return special;
		// empty hand only, so food, the pliers, the scanner and carriers keep working on a mount turtle
		if (!isBaby() && Roles.rideable(Roles.of(self)) && player.getStackInHand(hand).isEmpty()) {
			if (player.shouldCancelInteraction()) {
				if (!canBeSaddled()) return ActionResult.PASS; // tame it first
				openInventory(player);
				return ActionResult.SUCCESS;
			}
			// untamed, it can be climbed onto bare (to break it in); tamed, it needs its saddle
			if ((isSaddled() || Loyalty.owner(self) == null) && !hasPassengers()) {
				if (!getWorld().isClient) player.startRiding(this);
				return ActionResult.SUCCESS;
			}
		}
		return super.interactMob(player, hand);
	}

	@Override
	@Nullable
	public LivingEntity getControllingPassenger() {
		return isSaddled() && getFirstPassenger() instanceof PlayerEntity player ? player : super.getControllingPassenger();
	}

	@Override
	protected void tickControlled(PlayerEntity rider, Vec3d input) {
		super.tickControlled(rider, input);
		setRotation(rider.getYaw(), rider.getPitch() * 0.5f);
		prevYaw = bodyYaw = headYaw = getYaw();
		if (Roles.flies(Roles.of((TurtleEntity) (Object) this))) setNoGravity(true); // hovers while ridden
	}

	/** Like a horse (slow backwards, gentle strafe); in water, looking up or down steers the dive. */
	@Override
	protected Vec3d getControlledMovementInput(PlayerEntity rider, Vec3d input) {
		float sideways = rider.sidewaysSpeed * 0.5f, forward = rider.forwardSpeed;
		if (forward <= 0) forward *= 0.25f;
		// flyers climb and dive by looking up and down, as every mount does in water
		double dive = isTouchingWater() || Roles.flies(Roles.of((TurtleEntity) (Object) this)) ? -MathHelper.sin(rider.getPitch() * MathHelper.RADIANS_PER_DEGREE) * forward : 0;
		return new Vec3d(sideways, dive, forward);
	}

	@Override
	protected float getSaddledSpeed(PlayerEntity rider) {
		return (float) (getAttributeValue(EntityAttributes.MOVEMENT_SPEED) * 0.7);
	}
}
