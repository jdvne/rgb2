package org.devines.cheloniculture.block;

import org.devines.cheloniculture.automation.NurseryRealm;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.inventory.Inventory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.climate.Conditions;
import org.devines.cheloniculture.climate.Habitat;
import org.jetbrains.annotations.Nullable;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LockableContainerBlockEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtOps;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.automation.Cargo;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.automation.TubePort;
import org.devines.cheloniculture.automation.Tubes;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.IncubatorScreenHandler;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;

import java.util.ArrayList;
import java.util.List;

/**
 * The incubator. Eggs laid within {@link #ABSORB_RADIUS} blocks are absorbed (keeping their parents' genetics) and hatch
 * here after {@link #BASE_HATCH_TICKS} (half that while fuel is burning). Slots: 0 name tag (every hatchling gets tagged and named after it; never used up),
 * 2 fuel; climate tier only: 3 biome sample, 4 lamp dye. Slot 1 held a modifier potion until those moved to the Turtle Tank:
 * it takes nothing now, but its number stays, so saved items keep their slots.
 */
public class IncubatorBlockEntity extends LockableContainerBlockEntity implements TubePort, ExtendedScreenHandlerFactory<Boolean>, net.minecraft.inventory.SidedInventory {
	public static final int SLOT_TAGS = 0, SLOT_OLD_MODIFIER = 1, SLOT_FUEL = 2;
	public static final int SLOT_BIOME = 3, SLOT_LAMP = 4, SIZE = 5;
	/** The slots in use, in the order the GUI shows them. */
	private static final int[] BASIC_SLOTS = {SLOT_TAGS, SLOT_FUEL}, CLIMATE_SLOTS = {SLOT_TAGS, SLOT_FUEL, SLOT_BIOME, SLOT_LAMP};

	public static int[] slots(boolean climate) { return climate ? CLIMATE_SLOTS : BASIC_SLOTS; }

	public static final int MAX_CLUTCHES = 3, ABSORB_RADIUS = 4;
	/**
	 * Synced numbers for the GUI: [0] burn ticks left, [1] burn total, then per clutch: eggs, progress, mother type index,
	 * father type index; then from {@link #DATA_HATCH_TICKS} the progress each clutch needs, and from {@link #DATA_INHERITANCE}
	 * the {@link Genetics.Inheritance} each was bred with.
	 */
	public static final int DATA_HATCH_TICKS = 2 + 4 * MAX_CLUTCHES, DATA_INHERITANCE = DATA_HATCH_TICKS + MAX_CLUTCHES,
		DATA_COUNT = DATA_INHERITANCE + MAX_CLUTCHES;
	public static final int BASE_HATCH_TICKS = 2400;
	/** Synced in place of a parent's type index when the clutch came from a nest or ruin (parents unknown). */
	public static final int MYSTERY = -2;

	private DefaultedList<ItemStack> items = DefaultedList.ofSize(SIZE, ItemStack.EMPTY);
	private List<IncubatorClutch> clutches = new ArrayList<>();
	/** Hatchlings waiting for a small tube (only used when one is attached). */
	public static final int MAX_WAITING = 8;
	private List<StoredTurtle> waiting = new ArrayList<>();
	private int sendTimer;
	private int burnTime;
	private int burnTotal;
	private final PropertyDelegate delegate = new PropertyDelegate() {
		@Override public int get(int i) {
			if (i == 0) return burnTime;
			if (i == 1) return burnTotal;
			if (i >= DATA_INHERITANCE) return i - DATA_INHERITANCE < clutches.size() ? clutches.get(i - DATA_INHERITANCE).inheritance().ordinal() : 0;
			if (i >= DATA_HATCH_TICKS) return i - DATA_HATCH_TICKS < clutches.size() ? clutches.get(i - DATA_HATCH_TICKS).hatchTicks() : BASE_HATCH_TICKS;
			int c = (i - 2) / 4, f = (i - 2) % 4;
			if (c >= clutches.size()) return f >= 2 ? -1 : 0;
			IncubatorClutch k = clutches.get(c);
			return switch (f) { case 0 -> k.eggs(); case 1 -> k.progress(); case 2 -> k.mystery() ? MYSTERY : TurtleTypes.ids().indexOf(k.mother().type()); default -> k.mystery() ? MYSTERY : TurtleTypes.ids().indexOf(k.father().type()); };
		}
		@Override public void set(int i, int v) {}
		@Override public int size() { return DATA_COUNT; }
	};

	public IncubatorBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.INCUBATOR_BE, pos, state); }

	// ---- eggs ------------------------------------------------------------------------------------------------------

	/** Called when a turtle lays eggs near an incubator (see TurtleHooks.onEggLaid). True if a machine took them. */
	public static boolean tryAbsorb(ServerWorld world, BlockPos eggPos, Genome mother, Genome father, int eggs) {
		for (BlockPos p : BlockPos.iterate(eggPos.add(-ABSORB_RADIUS, -3, -ABSORB_RADIUS), eggPos.add(ABSORB_RADIUS, 3, ABSORB_RADIUS))) {
			if (world.getBlockEntity(p) instanceof IncubatorBlockEntity be && be.clutches.size() < MAX_CLUTCHES) {
				be.clutches.add(new IncubatorClutch(mother, father, eggs, 0));
				be.markDirty();
				be.syncEggVisual();
				world.playSound(null, p, SoundEvents.ENTITY_TURTLE_LAY_EGG, SoundCategory.BLOCKS, 0.5f, 1.1f);
				return true;
			}
		}
		return false;
	}

	/**
	 * Turtle egg items put in by hand: up to four become a clutch. Plain eggs hatch as wild green turtles; nest eggs
	 * ({@code parents} set) hatch as a real clutch of those parents. Returns how many were taken.
	 */
	public int addEggs(int offered, @org.jetbrains.annotations.Nullable org.devines.cheloniculture.Clutch.Parents parents, net.minecraft.util.math.random.Random random) {
		return addEggs(offered, parents, true, random);
	}

	/** As above; {@code mystery}: wild eggs, whose parents the GUI shows as "???". */
	public int addEggs(int offered, @org.jetbrains.annotations.Nullable org.devines.cheloniculture.Clutch.Parents parents, boolean mystery, net.minecraft.util.math.random.Random random) {
		if (clutches.size() >= MAX_CLUTCHES || offered <= 0) return 0;
		int eggs = Math.min(offered, 4);
		if (parents != null) {
			clutches.add(new IncubatorClutch(parents.mother(), parents.father(), eggs, 0, false, mystery, parents.inheritance()));
		} else {
			Genome parent = Genetics.wild(TurtleTypes.GREEN, random);
			clutches.add(new IncubatorClutch(parent, parent, eggs, 0, true));
		}
		markDirty();
		syncEggVisual();
		return eggs;
	}

	/** Shows 0-3 egg clusters inside the glass dome (blockstate property drives the model). */
	private void syncEggVisual() {
		if (world == null || world.isClient) return;
		BlockState st = getCachedState();
		if (st.contains(IncubatorBlock.EGGS) && st.get(IncubatorBlock.EGGS) != clutches.size()) world.setBlockState(pos, st.with(IncubatorBlock.EGGS, clutches.size()), net.minecraft.block.Block.NOTIFY_ALL);
	}

	/** Clutches arriving through a small tube. */
	@Override
	public boolean suits(Cargo cargo) { return cargo.clutch().isPresent(); }

	@Override
	public int priority(Cargo cargo) { return cargo.clutch().isPresent() && clutches.size() < MAX_CLUTCHES ? 2 : 0; }

	@Override
	public void receive(Cargo cargo) {
		clutches.add(cargo.clutch().orElseThrow());
		markDirty();
		syncEggVisual();
	}

	public int waitingCount() { return waiting.size(); }

	/** Turtles that must reappear if the block is broken. */
	public List<StoredTurtle> waiting() { return waiting; }

	public PropertyDelegate propertyDelegate() { return delegate; }

	public int clutchCount() { return clutches.size(); }

	/** The clutches waiting to hatch, oldest first (read-only). */
	public List<IncubatorClutch> clutches() { return java.util.Collections.unmodifiableList(clutches); }

	public int eggCount() { return clutches.stream().mapToInt(IncubatorClutch::eggs).sum(); }

	public boolean isHeated() { return burnTime > 0; }

	// ---- climate ---------------------------------------------------------------------------------------------------

	public boolean isClimate() { return getCachedState().get(Climate.CLIMATE); }

	/** The sampled biome, or null (basic machine or no sample). */
	public @Nullable Identifier biome() { return isClimate() ? Climate.biomeOf(items.get(SLOT_BIOME)) : null; }

	/** The climate the eggs sit in: the sample's biome (or the real one with no sample or a basic incubator) and the lamp. */
	public Conditions conditions() {
		if (world == null) return Conditions.of(null, null);
		return Conditions.machine(world, pos, biome(), isClimate() ? items.get(SLOT_LAMP) : ItemStack.EMPTY);
	}

	/**
	 * How fast a clutch hatches here: the average of both parents' climate factors (ideal x1.5, disliked x0.5), times the
	 * dimension rule the nursery uses ({@link NurseryRealm}): the incubator's realm comes from its climate (Nether or End
	 * sample, or biome where it stands), and a clutch from the Nether or End never hatches outside its own.
	 */
	public static double hatchFactor(IncubatorClutch c, Conditions here) {
		return (here.factor(c.mother().turtleType()) + here.factor(c.father().turtleType())) / 2 * realmFactor(c, here);
	}

	/** The dimension part of {@link #hatchFactor}: 1 at home, stunted for Overworld eggs away, 0 for Nether/End eggs away. */
	public static double realmFactor(IncubatorClutch c, Conditions here) {
		return NurseryRealm.of(here.family()).growth(NurseryRealm.home(c.mother().turtleType(), c.father().turtleType()));
	}

	/** Brings the block's lamp color and substrate in line with the two climate slots. */
	public void syncLook() {
		if (world == null || world.isClient || !isClimate()) return;
		BlockState now = getCachedState(), next = Climate.dress(world, now, items.get(SLOT_BIOME), items.get(SLOT_LAMP));
		if (next != now) world.setBlockState(pos, next, net.minecraft.block.Block.NOTIFY_ALL);
	}

	// ---- ticking ---------------------------------------------------------------------------------------------------

	public static void tick(World world, BlockPos pos, BlockState state, IncubatorBlockEntity be) {
		if (!(world instanceof ServerWorld sw)) return;
		be.syncLook();
		if (!be.waiting.isEmpty() && be.sendTimer++ % 10 == 0) {
			if (Tubes.send(sw, pos, Cargo.of(be.waiting.get(0)))) { be.waiting.remove(0); be.markDirty(); }
			else if (!Tubes.wayOut(sw, pos, Cargo.of(be.waiting.get(0)))) { // tube removed, or it only brings eggs: let them out
				be.waiting.forEach(t -> t.spawn(sw, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5));
				be.waiting.clear();
				be.markDirty();
			}
		}
		if (be.clutches.isEmpty() || be.waiting.size() >= MAX_WAITING) return;
		if (be.burnTime > 0) be.burnTime--;
		if (be.burnTime <= 0) {
			int fuel = fuelTicks(be.items.get(SLOT_FUEL));
			if (fuel > 0) { be.items.get(SLOT_FUEL).decrement(1); be.burnTime = fuel; be.burnTotal = fuel; be.markDirty(); }
		}
		int speed = be.burnTime > 0 ? 2 : 1;
		if (be.burnTime > 0 && world instanceof ServerWorld hot && hot.getTime() % 6 == 0) {
			// the vents sit low on all four sides of the base
			for (var side : net.minecraft.util.math.Direction.Type.HORIZONTAL) {
				boolean alongX = side.getAxis() == net.minecraft.util.math.Direction.Axis.Z;
				hot.spawnParticles(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5 + side.getOffsetX() * 0.52, pos.getY() + 0.27,
					pos.getZ() + 0.5 + side.getOffsetZ() * 0.52, 1, alongX ? 0.15 : 0, 0.01, alongX ? 0 : 0.15, 0);
			}
			hot.spawnParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 1, 0.2, 0.02, 0.2, 0.005);
		}
		List<IncubatorClutch> next = new ArrayList<>();
		Conditions here = be.conditions();
		for (IncubatorClutch c : be.clutches) {
			boolean allowed = Climate.allows(c.mother(), be.biome()) && Climate.allows(c.father(), be.biome());
			int step = allowed ? Habitat.scale(speed, hatchFactor(c, here), sw.getRandom()) : 0;
			IncubatorClutch ticked = c.withProgress(c.progress() + step);
			if (ticked.progress() >= ticked.hatchTicks()) be.hatch(sw, pos, ticked); else next.add(ticked);
		}
		if (next.size() != be.clutches.size() || sw.getTime() % 100 == 0) be.markDirty();
		be.clutches = next;
		be.syncEggVisual();
	}

	private void hatch(ServerWorld world, BlockPos pos, IncubatorClutch clutch) {
		for (int i = 0; i < clutch.eggs(); i++) {
			TurtleEntity baby = EntityType.TURTLE.create(world, SpawnReason.BREEDING);
			if (baby == null) continue;
			Genome g = clutch.plain() ? Genetics.wild(TurtleTypes.GREEN, world.getRandom())
				: Genetics.breed(clutch.mother(), clutch.father(), world.getRandom(), 1.0, clutch.inheritance()); // the tank's potion: inheritance only, never mutation odds
			TurtleHooks.setGenome(baby, g);
			baby.setBreedingAge(-g.growTicks());
			baby.setHomePos(pos);
			baby.refreshPositionAndAngles(pos.getX() + 0.5 + (world.getRandom().nextDouble() - 0.5) * 0.5, pos.getY() + 1.0,
				pos.getZ() + 0.5 + (world.getRandom().nextDouble() - 0.5) * 0.5, world.getRandom().nextFloat() * 360f, 0f);
			ItemStack tag = items.get(SLOT_TAGS);
			if (tag.isOf(Items.NAME_TAG)) {   // auto-tag the hatchling on a random flipper; the tag stays as a pattern for the next one
				TurtleHooks.applyTag(baby, world.getRandom().nextBoolean() ? "left" : "right", tag);
			}
			StoredTurtle stored = StoredTurtle.from(baby);
			if (Tubes.wayOut(world, pos, Cargo.of(stored))) waiting.add(stored); else world.spawnEntity(baby);
		}
		world.playSound(null, pos, SoundEvents.ENTITY_TURTLE_EGG_HATCH, SoundCategory.BLOCKS, 0.8f, 1.0f);
		world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.3, 0.2, 0.3, 0.02);
		markDirty();
	}

	/** A modifier potion left from before those moved to the Turtle Tank goes to whoever next uses the incubator. */
	public void returnOldModifier(net.minecraft.entity.player.PlayerEntity player) {
		ItemStack potion = items.get(SLOT_OLD_MODIFIER);
		if (potion.isEmpty()) return;
		items.set(SLOT_OLD_MODIFIER, ItemStack.EMPTY);
		markDirty();
		player.sendMessage(Text.translatable("message.cheloniculture.incubator_old_modifier", potion.getName()), false);
		player.getInventory().offerOrDrop(potion);
	}

	public static int fuelTicks(ItemStack stack) {
		if (stack.isOf(Items.COAL) || stack.isOf(Items.CHARCOAL)) return 1600;
		if (stack.isOf(Items.BLAZE_ROD)) return 2400;
		return 0;
	}

	/** Human-readable status for the Genome Scanner. */
	public Text statusText() {
		if (clutches.isEmpty()) return Text.translatable("message.cheloniculture.incubator_empty");
		int soonest = clutches.stream().mapToInt(c -> c.hatchTicks() - c.progress()).min().orElse(0);
		int ticksLeft = soonest / (isHeated() ? 2 : 1);
		String time = String.format("%d:%02d", ticksLeft / 1200, (ticksLeft / 20) % 60);
		return Text.translatable("message.cheloniculture.incubator_status", clutches.size(), eggCount(), time)
			.append(isHeated() ? Text.translatable("message.cheloniculture.incubator_heated") : Text.empty());
	}

	// ---- inventory / screen ------------------------------------------------------------------------------------------

	@Override protected Text getContainerName() { return Text.translatable(isClimate() ? "block.cheloniculture.climate_incubator" : "block.cheloniculture.incubator"); }

	@Override protected DefaultedList<ItemStack> getHeldStacks() { return items; }

	@Override protected void setHeldStacks(DefaultedList<ItemStack> inventory) { this.items = inventory; }

	@Override protected ScreenHandler createScreenHandler(int syncId, PlayerInventory playerInventory) {
		return new IncubatorScreenHandler(syncId, playerInventory, this, delegate, isClimate());
	}

	@Override public Boolean getScreenOpeningData(ServerPlayerEntity player) { return isClimate(); }

	private static final int[] TOP = {SLOT_TAGS}, TOP_CLIMATE = {SLOT_TAGS, SLOT_BIOME, SLOT_LAMP},
		SIDES = {SLOT_FUEL}, NONE = {};

	/**
	 * Hoppers, like a furnace: name tags (and a climate incubator's sample and dye) in from the top,
	 * fuel in from the sides. Everything in it gets used up, so nothing comes out.
	 */
	@Override
	public int[] getAvailableSlots(net.minecraft.util.math.Direction side) {
		return switch (side) {
			case UP -> isClimate() ? TOP_CLIMATE : TOP;
			case DOWN -> NONE;
			default -> SIDES;
		};
	}

	/** The sample and the dye are one of each, like a hand puts them in. */
	@Override
	public boolean canInsert(int slot, ItemStack stack, @Nullable net.minecraft.util.math.Direction dir) {
		return isValid(slot, stack) && (slot < SLOT_BIOME || items.get(slot).isEmpty());
	}

	@Override public boolean canExtract(int slot, ItemStack stack, net.minecraft.util.math.Direction dir) { return false; }

	@Override public int size() { return SIZE; }

	@Override
	public boolean isValid(int slot, ItemStack stack) { return (slot < SLOT_BIOME || isClimate()) && accepts(slot, stack); }

	/** What each slot takes: name tags, coal/charcoal/blaze rod, recorded biome sample, dye. */
	public static boolean accepts(int slot, ItemStack stack) {
		return switch (slot) {
			case SLOT_TAGS -> stack.isOf(Items.NAME_TAG);
			case SLOT_FUEL -> fuelTicks(stack) > 0;
			case SLOT_BIOME -> Climate.isSample(stack);
			case SLOT_LAMP -> Climate.isDye(stack);
			default -> false;
		};
	}

	// ---- persistence -------------------------------------------------------------------------------------------------

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		items = DefaultedList.ofSize(SIZE, ItemStack.EMPTY);
		Inventories.readNbt(nbt, items, registries);
		burnTime = nbt.getInt("BurnTime");
		burnTotal = nbt.getInt("BurnTotal");
		waiting = new ArrayList<>(StoredTurtle.CODEC.listOf().parse(registries.getOps(NbtOps.INSTANCE), nbt.get("Waiting")).result().orElse(List.of()));
		clutches = new ArrayList<>(IncubatorClutch.CODEC.listOf().parse(registries.getOps(NbtOps.INSTANCE), nbt.get("Clutches")).result().orElse(List.of()));
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		Inventories.writeNbt(nbt, items, registries);
		nbt.putInt("BurnTime", burnTime);
		nbt.putInt("BurnTotal", burnTotal);
		nbt.put("Waiting", StoredTurtle.CODEC.listOf().encodeStart(registries.getOps(NbtOps.INSTANCE), waiting).getOrThrow());
		nbt.put("Clutches", IncubatorClutch.CODEC.listOf().encodeStart(registries.getOps(NbtOps.INSTANCE), clutches).getOrThrow());
	}
}
