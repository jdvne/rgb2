package org.devines.paratech.machine;

import com.google.common.collect.MapMaker;
import com.mojang.authlib.GameProfile;
import com.mojang.datafixers.util.Either;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.advancement.PlayerAdvancementTracker;
import net.minecraft.block.BellBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Leashable;
import net.minecraft.entity.passive.AbstractHorseEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.BucketItem;
import net.minecraft.item.GlassBottleItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.predicate.entity.EntityPredicates;
import net.minecraft.registry.RegistryKey;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Unit;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.village.Merchant;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.UUID;

/**
 * Who clicks for a handiwork machine: a player with its eyes at the machine's front, who reaches one block. It goes by the UUID of whoever placed the
 * machine, so what it tames is theirs and a vault it opens is open for them, once. It gets no advancements or statistics, and can't look at screens,
 * ride, sleep or hold a button down: what asks for that has done nothing.
 */
final class Clicker extends FakePlayer {
	/** For machines nobody is known to have placed. */
	private static final UUID NOBODY = UUID.nameUUIDFromBytes("paratech:handiwork_machine".getBytes(StandardCharsets.UTF_8));
	private static final Map<Key, Clicker> ALL = new MapMaker().weakValues().makeMap();
	private static final double REACH = 0.999;

	private record Key(ServerWorld world, UUID owner) {}

	private Direction facing = Direction.NORTH;
	/** Whether the last click asked for something that only a real player can do. */
	private boolean refused;

	private Clicker(Key key) { super(key.world, new GameProfile(key.owner, "[Handiwork Machine]")); }

	static Clicker of(ServerWorld world, @Nullable UUID owner) { return ALL.computeIfAbsent(new Key(world, owner == null ? NOBODY : owner), Clicker::new); }

	/** Stand in the machine's place with these and nothing else. */
	void prepare(BlockPos machine, Direction facing, ItemStack main, ItemStack off) {
		this.facing = facing;
		Vec3d eye = machine.toCenterPos().add(Vec3d.of(facing.getVector()).multiply(0.5001)); // just outside, or a look would end in the machine itself
		float yaw = facing.getAxis().isHorizontal() ? facing.getPositiveHorizontalDegrees() : 0;
		refreshPositionAndAngles(eye.x, eye.y - getStandingEyeHeight(), eye.z, yaw, -90 * facing.getOffsetY());
		setHeadYaw(yaw);
		setSneaking(false);
		getInventory().clear();
		getInventory().selectedSlot = 0;
		setStackInHand(Hand.MAIN_HAND, main);
		setStackInHand(Hand.OFF_HAND, off);
		for (int i = 0; i < 20; i++) getItemCooldownManager().update(); // it never ticks; clicks are about a second apart
	}

	/** What there is to click in that block, the nearest first. */
	static List<Entity> targets(ServerWorld world, BlockPos front, Direction facing) {
		Vec3d eye = front.toCenterPos().subtract(Vec3d.of(facing.getVector()).multiply(0.5));
		List<Entity> found = new ArrayList<>(world.getOtherEntities(null, new Box(front), e -> EntityPredicates.CAN_HIT.test(e) && !(e instanceof PlayerEntity)));
		found.sort(Comparator.comparingDouble((Entity e) -> e.getBoundingBox().squaredMagnitude(eye)).thenComparingInt(Entity::getId));
		return found;
	}

	/** One click on what is in that block, a creature or else the block, with one hand or else the other, as the game does it. False if nothing came of it. */
	boolean click(ServerWorld world, BlockPos front) {
		for (Hand hand : Hand.values()) {
			if (hand == Hand.OFF_HAND && getOffHandStack().isEmpty()) break;
			for (Entity e : targets(world, front, facing)) if (!e.isRemoved() && onEntity(world, e, hand)) return true;
			if (onBlock(world, front, hand)) return true;
			// these look for a fluid by themselves; nothing else is used in the air
			ItemStack stack = getStackInHand(hand);
			if ((stack.getItem() instanceof BucketItem || stack.getItem() instanceof GlassBottleItem) && settle(interactionManager.interactItem(this, world, stack, hand))) return true;
		}
		return false;
	}

	private boolean onEntity(ServerWorld world, Entity e, Hand hand) {
		if (getStackInHand(hand).isOf(Items.LEAD)) return false; // the other end would be in nobody's hand
		NbtCompound before = e.writeNbt(new NbtCompound());
		List<ItemStack> had = holding();
		int caught = Spills.count();
		Box box = e.getBoundingBox();
		Vec3d eye = getEyePos(), at = new Vec3d(MathHelper.clamp(eye.x, box.minX, box.maxX), MathHelper.clamp(eye.y, box.minY, box.maxY), MathHelper.clamp(eye.z, box.minZ, box.maxZ));
		ActionResult result = UseEntityCallback.EVENT.invoker().interact(this, world, hand, e, new EntityHitResult(e, at));
		if (result == ActionResult.PASS) result = e.interactAt(this, at.subtract(e.getPos()), hand);
		if (!result.isAccepted()) {
			result = UseEntityCallback.EVENT.invoker().interact(this, world, hand, e, null);
			if (result == ActionResult.PASS) result = interact(e, hand);
		}
		if (e instanceof Merchant m && m.getCustomer() == this) { // or it would wait for this customer forever
			m.setCustomer(null);
			refused = true;
		}
		if (e instanceof Leashable l && l.getLeashHolder() == this) l.detachLeash();
		// plenty of creatures take a click that does nothing
		return settle(result) && (e.isRemoved() || Spills.count() != caught || changed(had) || !e.writeNbt(new NbtCompound()).equals(before));
	}

	private boolean onBlock(ServerWorld world, BlockPos at, Hand hand) {
		BlockState state = world.getBlockState(at);
		VoxelShape shape = state.getOutlineShape(world, at, ShapeContext.of(this));
		if (shape.isEmpty() || !world.canPlayerModifyAt(this, at)) return false;
		NbtCompound before = saved(world, at);
		List<ItemStack> had = holding();
		int caught = Spills.count();
		BlockHitResult seen = shape.raycast(getEyePos(), getEyePos().add(Vec3d.of(facing.getVector()).multiply(REACH)), at);
		Vec3d hit = seen != null ? seen.getPos() : shape.getBoundingBox().getCenter().add(Vec3d.of(at));
		ActionResult result = interactionManager.interactBlock(this, world, getStackInHand(hand), hand, new BlockHitResult(hit, facing.getOpposite(), at, false));
		// so do blocks: a vault with the wrong key, a full pot. Only a bell shows nothing of having rung
		return settle(result) && (state.getBlock() instanceof BellBlock || world.getBlockState(at) != state || Spills.count() != caught || changed(had) || !saved(world, at).equals(before));
	}

	private static NbtCompound saved(ServerWorld world, BlockPos at) {
		BlockEntity be = world.getBlockEntity(at);
		return be == null ? new NbtCompound() : be.createNbt(world.getRegistryManager());
	}

	private List<ItemStack> holding() {
		List<ItemStack> all = new ArrayList<>();
		for (int i = 0; i < getInventory().size(); i++) all.add(getInventory().getStack(i).copy());
		return all;
	}

	private boolean changed(List<ItemStack> had) {
		for (int i = 0; i < had.size(); i++) if (!ItemStack.areEqual(had.get(i), getInventory().getStack(i))) return true;
		return false;
	}

	/** Whether the game took the click, and for something done at once. Vanilla's CONSUME means that it was taken and nothing done. */
	private boolean settle(ActionResult result) {
		boolean did = result.isAccepted() && !result.equals(ActionResult.CONSUME) && !refused && !isUsingItem();
		if (isUsingItem()) clearActiveItem();
		refused = false;
		return did;
	}

	// ---- what it can't do ------------------------------------------------------------------------------------------------

	@Override public OptionalInt openHandledScreen(@Nullable NamedScreenHandlerFactory factory) { refused = true; return OptionalInt.empty(); }
	@Override public void openHorseInventory(AbstractHorseEntity horse, Inventory inventory) { refused = true; }
	@Override public void openEditSignScreen(SignBlockEntity sign, boolean front) { refused = true; }
	@Override public boolean startRiding(Entity entity, boolean force) { refused = true; return false; }
	@Override public Either<SleepFailureReason, Unit> trySleep(BlockPos pos) { refused = true; return Either.left(SleepFailureReason.OTHER_PROBLEM); }
	@Override public void setSpawnPoint(RegistryKey<World> dimension, @Nullable BlockPos pos, float angle, boolean forced, boolean sendMessage) { refused = true; }

	@Override public double getBlockInteractionRange() { return REACH; }
	/** So that bees and the like don't go for somebody who isn't there. */
	@Override public boolean canTakeDamage() { return false; }
	/** Not the owner's, which goes by the same UUID. */
	@Override public PlayerAdvancementTracker getAdvancementTracker() { return FakePlayer.get(getServerWorld()).getAdvancementTracker(); }
}
