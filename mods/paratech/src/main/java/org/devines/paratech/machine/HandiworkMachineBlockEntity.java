package org.devines.paratech.machine;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.BlockState;
import net.minecraft.block.BrushableBlock;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BrushItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.GuideItem;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.HandiworkScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Does by machine what a player does by hand. Internal, that is holding a button down on what is in it, for now one thing: reading Guide to Hide
 * Tanning Vol. 3. External, it clicks what is in front of it with what is in its two hand slots ({@link Clicker}), for {@link Rf#CLICK_COST} RF a click
 * that does something: over and over until a redstone signal stops it, or once for each signal.
 */
public class HandiworkMachineBlockEntity extends WorkBlockEntity {
	/** What it is doing when external, for the screen: {@code gui.paratech.handiwork.<name>}. */
	public enum Click { WORKING, NOTHING, REFUSED, POWER, FULL, REDSTONE, WAITING }

	/** After the input (the main hand) and the output come eight more for what clicks give, then the off hand. */
	public static final int OUTPUTS = 9, SLOT_OFF_HAND = SLOT_OUTPUT + OUTPUTS, SIZE = SLOT_OFF_HAND + 1;
	/** Vanilla's brush sweeps every ten ticks, first after five, and ten sweeps do it. */
	private static final int SWEEP = 10, BRUSH_TICKS = 95;
	/** One at a time: a click that somehow brings on another machine's stops there. */
	private static boolean clicking;

	private boolean external, onSignal, powered;
	private int progress, wait, brushed;
	private long brushedFrom;
	private Click click = Click.NOTHING;
	@Nullable private UUID owner;
	/** Kept here because nobody else does. */
	@Nullable private Clicker clicker;

	public HandiworkMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.HANDIWORK_MACHINE_BE, pos, state, SIZE, Rf.HANDIWORK_PER_TICK, Rf.HANDIWORK_MAX); }

	/** A new manual task goes here and in {@link #isValid}. */
	@Nullable
	@Override
	protected Job job(ServerWorld world, ItemStack input) { return input.isOf(ModItems.GUIDE_TO_HIDE_TANNING) ? new Job(GuideItem.nugget(), Rf.GUIDE_TICKS) : null; }

	/** The book is only read. */
	@Override protected void finished(ItemStack input) {}

	// ---- clicking ----------------------------------------------------------------------------------------------------------

	private Direction facing() { return getCachedState().get(BreakingMachineBlock.FACING); }
	public BlockPos front() { return pos.offset(facing()); }
	public boolean external() { return external; }
	public boolean onSignal() { return onSignal; }
	public Click click() { return click; }
	@Nullable public UUID owner() { return owner; }

	/** Whoever this is clicks by this machine from now on, unless somebody does already. */
	public void claim(PlayerEntity player) {
		if (owner != null || player instanceof FakePlayer) return;
		owner = player.getUuid();
		clicker = null;
		markDirty();
	}

	public void setExternal(boolean on) {
		external = on;
		restart();
	}

	public void setOnSignal(boolean on) {
		onSignal = on;
		restart();
	}

	private void restart() {
		progress = wait = brushed = 0;
		click = onSignal ? Click.WAITING : Click.NOTHING;
		powered = world != null && world.isReceivingRedstonePower(pos); // a signal that is there already isn't a new one
		markDirty();
	}

	@Override
	public void serverTick(ServerWorld world) {
		if (!external) { super.serverTick(world); return; }
		if (clicking) return;
		boolean signal = world.isReceivingRedstonePower(pos), rises = signal && !powered;
		if (signal != powered) { powered = signal; markDirty(); }
		work(world, signal, rises);
		if (isRemoved()) return;
		BlockState state = getCachedState();
		boolean lit = click == Click.WORKING;
		if (state.get(AlloyFurnaceBlock.LIT) != lit) world.setBlockState(pos, state.with(AlloyFurnaceBlock.LIT, lit));
	}

	private void work(ServerWorld world, boolean signal, boolean rises) {
		if (!onSignal && signal) { stop(Click.REDSTONE, 0); return; }
		if (brushed > 0) { brush(world); return; }
		if (onSignal && !rises) { if (click == Click.WORKING) click = Click.WAITING; return; }
		if (!onSignal && wait > 0) { wait--; return; }
		BlockPos front = front();
		if (!loaded(world, front) || nothing(world, front)) { stop(Click.NOTHING, Rf.CLICK_RETRY_TICKS / 2); return; }
		if (IntStream.range(SLOT_OUTPUT, SLOT_OFF_HAND).noneMatch(i -> items.get(i).isEmpty())) { stop(Click.FULL, 0); return; }
		if (energy < Rf.CLICK_COST) { click = Click.POWER; return; }
		if (!onSignal && ++progress < Rf.CLICK_TICKS) {
			if (click != Click.REFUSED) click = Click.WORKING;
			return;
		}
		progress = 0;
		if (items.get(SLOT_INPUT).getItem() instanceof BrushItem && world.getBlockEntity(front) instanceof BrushableBlockEntity) {
			brushed = 1;
			brushedFrom = world.getTime();
			click = Click.WORKING;
		} else if (act(world, c -> c.click(world, front))) click = Click.WORKING;
		else stop(Click.REFUSED, Rf.CLICK_RETRY_TICKS);
	}

	private void stop(Click why, int ticks) {
		click = why;
		progress = brushed = 0;
		wait = ticks;
	}

	/** What is in front, and beside that, for what a click changes there. */
	private static boolean loaded(ServerWorld world, BlockPos front) {
		return world.isPosLoaded(front) && Direction.Type.HORIZONTAL.stream().allMatch(d -> world.isPosLoaded(front.offset(d)));
	}

	private boolean nothing(ServerWorld world, BlockPos front) {
		BlockState state = world.getBlockState(front);
		return state.getOutlineShape(world, front).isEmpty() && state.getFluidState().isEmpty() && Clicker.targets(world, front, facing()).isEmpty();
	}

	/** The one thing that takes more than a click: the button held until the block is brushed out, all for the price of one. */
	private void brush(ServerWorld world) {
		BlockPos front = front();
		ItemStack brush = items.get(SLOT_INPUT);
		if (!loaded(world, front) || !(brush.getItem() instanceof BrushItem) || !(world.getBlockEntity(front) instanceof BrushableBlockEntity hidden) || energy < Rf.CLICK_COST || brushed > 2 * BRUSH_TICKS) {
			stop(onSignal ? Click.WAITING : Click.NOTHING, 0);
			return;
		}
		if (brushed++ % SWEEP != SWEEP / 2) return;
		BlockState state = world.getBlockState(front);
		Direction side = facing().getOpposite();
		if (state.getBlock() instanceof BrushableBlock b) world.playSound(null, front, b.getBrushingSound(), SoundCategory.BLOCKS, 1, 1);
		Vec3d at = front.toCenterPos().add(Vec3d.of(side.getVector()).multiply(0.55));
		world.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, state), at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0);
		if (act(world, c -> {
			if (!hidden.brush(brushedFrom + brushed, world, c, side, brush)) return false;
			brush.damage(1, c, EquipmentSlot.MAINHAND);
			return true;
		})) brushed = 0;
	}

	/** Have a player with what is in the hand slots do something, pay if it did, and take back all it then has and all that fell out. */
	private boolean act(ServerWorld world, Predicate<Clicker> deed) {
		if (clicker == null) clicker = Clicker.of(world, owner);
		Clicker player = clicker;
		ItemStack main = items.get(SLOT_INPUT), off = items.get(SLOT_OFF_HAND);
		Item mainItem = main.getItem(), offItem = off.getItem();
		int mainCount = main.getCount(), offCount = off.getCount();
		// not in both places at once: what it clicks may blow it up, and then it spills
		items.set(SLOT_INPUT, ItemStack.EMPTY);
		items.set(SLOT_OFF_HAND, ItemStack.EMPTY);
		player.prepare(pos, facing(), main, off);
		boolean[] did = {false};
		List<ItemStack> got = new ArrayList<>();
		Spills.Left left;
		clicking = true;
		try { left = Spills.during(() -> did[0] = deed.test(player)); }
		finally {
			clicking = false;
			main = keep(player, Hand.MAIN_HAND, mainItem, mainCount, got);
			off = keep(player, Hand.OFF_HAND, offItem, offCount, got);
			if (isRemoved()) { got.add(main); got.add(off); }
			else { items.set(SLOT_INPUT, main); items.set(SLOT_OFF_HAND, off); }
			for (int i = 0; i < player.getInventory().size(); i++) got.add(player.getInventory().removeStack(i));
		}
		got.addAll(left.items());
		got.removeIf(ItemStack::isEmpty);
		Vec3d at = isRemoved() ? pos.toCenterPos() : front().toCenterPos();
		for (ItemStack rest : isRemoved() ? got : store(got, false)) world.spawnEntity(new ItemEntity(world, at.x, at.y, at.z, rest));
		if (left.experience() > 0) ExperienceOrbEntity.spawn(world, at, left.experience());
		if (did[0] && !isRemoved()) setEnergy(energy - Rf.CLICK_COST);
		markDirty();
		return did[0];
	}

	/** What goes back in the hand slot: the same thing, more worn or fewer of it. Anything else the hand has now is what the click gave. */
	private static ItemStack keep(Clicker player, Hand hand, Item was, int count, List<ItemStack> got) {
		ItemStack now = player.getStackInHand(hand);
		player.setStackInHand(hand, ItemStack.EMPTY);
		if (count == 0 || !now.isOf(was)) { got.add(now); return ItemStack.EMPTY; }
		if (now.getCount() > count) got.add(now.split(now.getCount() - count));
		return now;
	}

	// ---- slots, numbers, saving ----------------------------------------------------------------------------------------------

	@Override protected boolean stores(int slot) { return slot >= SLOT_OUTPUT && slot < SLOT_OFF_HAND; }

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return switch (slot) { case SLOT_INPUT -> external || stack.isOf(ModItems.GUIDE_TO_HIDE_TANNING); case SLOT_OFF_HAND -> external; default -> false; };
	}

	/** Hoppers and tubes fill the main hand, and only top up the off hand. */
	@Override public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) { return isValid(slot, stack) && (slot != SLOT_OFF_HAND || ItemStack.areItemsAndComponentsEqual(items.get(slot), stack)); }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return stores(slot); }
	@Override protected int guiValues() { return 5; }

	@Override
	protected int guiValue(int i) {
		if (i == 4) return (external ? 1 : 0) | (onSignal ? 2 : 0);
		if (!external) return super.guiValue(i);
		return switch (i) { case 0 -> energy; case 1 -> brushed > 0 ? brushed : progress; case 2 -> brushed > 0 ? BRUSH_TICKS : Rf.CLICK_TICKS; default -> click.ordinal(); };
	}

	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		claim(player); // one from before it clicked, or placed by a machine
		return new HandiworkScreenHandler(syncId, inv, this, gui);
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putBoolean("External", external); nbt.putBoolean("OnSignal", onSignal); nbt.putBoolean("Powered", powered);
		if (owner != null) nbt.putUuid("Owner", owner);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		external = nbt.getBoolean("External"); onSignal = nbt.getBoolean("OnSignal"); powered = nbt.getBoolean("Powered");
		owner = nbt.containsUuid("Owner") ? nbt.getUuid("Owner") : null;
		clicker = null;
		if (onSignal) click = Click.WAITING;
	}
}
