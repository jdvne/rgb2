package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.climate.Conditions;
import org.devines.cheloniculture.climate.Production;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.inventory.Inventories;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.TurtleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A 2x2x2 multiblock that raises babies to adults at {@link #SPEED}x vanilla speed. What a turtle would drop on growing up goes into the
 * inventory (never on the ground); grown turtles leave through large tubes.
 */
public class NurseryBlockEntity extends MachineBlockEntity {
	public static final int CAPACITY = 8, SPEED = 2;
	/** While stocked, one seagrass every this many ticks goes to the youngest hatchling, a tenth of its whole growth. */
	public static final int FEED_INTERVAL = 100, FEEDS_TO_GROW = 10;
	public static final int SLOT_FOOD = 9;
	/** Climate tier only. */
	public static final int SLOT_BIOME = 10, SLOT_LAMP = 11, SIZE = 12;

	private List<StoredTurtle> babies = new ArrayList<>();
	private List<StoredTurtle> grown = new ArrayList<>();
	private int age;
	/** Ticks left on the seagrass being eaten. */
	private int eating;

	public NurseryBlockEntity(BlockPos pos, BlockState state) { super(ModAutomation.NURSERY_BE, pos, state, SIZE); }

	public int babyCount() { return master().babies.size(); }
	public int grownCount() { return master().grown.size(); }

	/** No turtles and no items inside: nothing would fall out if it came apart (a climate kit does come back). */
	public boolean vacant() { return babyCount() == 0 && grownCount() == 0 && isEmpty(); }

	/**
	 * Read from the world, not {@link #getCachedState()}: the cube forms while its last block is still being placed, and
	 * that block's entity is then created with the old, loose state.
	 */
	private BlockState state() {
		if (world != null) {
			BlockState s = world.getBlockState(pos);
			if (s.getBlock() instanceof NurseryBlock) return s;
		}
		return getCachedState();
	}

	public boolean formed() { return state().get(NurseryBlock.FORMED); }
	public boolean isMaster() { return formed() && state().get(NurseryBlock.CORNER) == 0; }

	/** The block entity that holds the contents: corner 0 of the formed cube (this one when loose). */
	public NurseryBlockEntity master() {
		if (world == null || !formed()) return this;
		return world.getBlockEntity(NurseryBlock.origin(pos, state())) instanceof NurseryBlockEntity m ? m : this;
	}

	public boolean isClimate() { return formed() && state().get(Climate.CLIMATE); }

	/** The sampled biome shared by the cube, or null (basic nursery or no sample). */
	public @Nullable Identifier biome() { return isClimate() ? Climate.biomeOf(getStack(SLOT_BIOME)) : null; }

	/** Turns a formed nursery into a climate nursery, contents untouched. False if it is loose or already one. */
	public boolean upgrade() {
		if (world == null || !formed() || isClimate()) return false;
		for (BlockPos p : NurseryBlock.cube(NurseryBlock.origin(pos, state()))) {
			world.setBlockState(p, world.getBlockState(p).with(Climate.CLIMATE, true), Block.NOTIFY_ALL);
		}
		return true;
	}

	/** What the babies grow up in: the sample's biome (or the real one with no sample or a basic nursery) and the lamp's color. */
	public Conditions conditions() {
		if (world == null) return Conditions.of(null, null);
		return Conditions.machine(world, pos, master().biome(), isClimate() ? master().getStack(SLOT_LAMP) : ItemStack.EMPTY);
	}

	/** Brings all eight blocks' lamp color and substrate in line with the two climate slots. */
	public void syncLook() {
		if (world == null || world.isClient || !isClimate()) return;
		ItemStack sample = getStack(SLOT_BIOME), dye = getStack(SLOT_LAMP);
		for (BlockPos p : NurseryBlock.cube(NurseryBlock.origin(pos, state()))) {
			BlockState now = world.getBlockState(p);
			if (!(now.getBlock() instanceof NurseryBlock)) continue;
			BlockState next = Climate.dress(world, now, sample, dye);
			if (next != now) world.setBlockState(p, next, Block.NOTIFY_ALL);
		}
	}

	/** The dimension its floors recreate (never the ground under it): Overworld for a loose block. */
	public NurseryRealm realm() {
		if (world == null || !formed()) return NurseryRealm.OVERWORLD;
		NurseryRealm r = NurseryRealm.of(world.getBlockState(NurseryBlock.origin(pos, state())).getBlock()); // corner 0 is a floor
		return r == null ? NurseryRealm.OVERWORLD : r;
	}

	/** What the pool holds, from the floors: water, lava (Nether), or none (End). */
	public net.minecraft.fluid.Fluid fluid() { return realm().fluid; }

	/** Growth speed of a hatchling here: the climate's factor, times how well it does in this realm. */
	public double growth(org.devines.cheloniculture.genetics.TurtleType type, Conditions here) { return here.factor(type) * realm().growth(type); }

	/** Clears the retired lava state that older versions set on water floors in Nether biomes. */
	public void syncFluid() {
		if (world == null || world.isClient || !formed()) return;
		for (BlockPos p : NurseryBlock.cube(NurseryBlock.origin(pos, state()))) {
			BlockState now = world.getBlockState(p);
			if (now.getBlock() instanceof NurseryBlock && now.get(NurseryBlock.LAVA)) world.setBlockState(p, now.with(NurseryBlock.LAVA, false), Block.NOTIFY_ALL);
		}
	}

	/** Turtles in slot order for the GUI and renderer: still growing first, then grown ones waiting to leave. */
	public List<StoredTurtle> occupants() {
		List<StoredTurtle> all = new ArrayList<>(babies);
		all.addAll(grown);
		return all;
	}

	/** GUI numbers: how grown each of the eight places is, in permille. */
	private final PropertyDelegate data = MachineScreenHandler.properties(9, i -> {
		if (i == 8) return eating * 1000 / FEED_INTERVAL;
		if (i >= babies.size()) return i < babies.size() + grown.size() ? 1000 : 0;
		StoredTurtle t = babies.get(i);
		return Math.max(0, 1000 - (int) (-t.age() * 1000L / StoredTurtle.growTicks(t.genome())));
	});

	@Override
	public void serverTick(ServerWorld world) {
		if (!isMaster()) return;
		syncLook();
		if (age % 20 == 0) syncFluid();
		Conditions here = conditions();
		boolean changed = false;
		if (eating > 0) eating--;
		else if (feed(world, here)) { eating = FEED_INTERVAL; changed = true; }
		for (int i = 0; i < babies.size(); i++) {
			if (!Climate.allows(babies.get(i).genome(), master().biome())) continue;
			// fractions are rolled (like the incubator), so a stunted baby in a climate it dislikes still grows, just slowly
			int step = org.devines.cheloniculture.climate.Habitat.scale(SPEED, growth(babies.get(i).genome().turtleType(), here), world.getRandom());
			StoredTurtle t = babies.get(i).withAge(Math.min(0, babies.get(i).age() + step));
			babies.set(i, t);
			if (!t.baby() && collect(t, here)) { babies.remove(i--); grown.add(t); changed = true; }
		}
		age++;
		changed |= leave(world);
		if (changed) sync();
		else if (age % 100 == 0) markDirty();
	}

	/** Eat one seagrass to push the youngest hatchling along. */
	public boolean feed(ServerWorld world) { return feed(world, conditions()); }

	private boolean feed(ServerWorld world, Conditions here) {
		ItemStack food = items.get(SLOT_FOOD);
		if (food.isEmpty() || babies.isEmpty()) return false;
		int youngest = -1;
		for (int i = 0; i < babies.size(); i++) {
			if (Climate.allows(babies.get(i).genome(), master().biome()) && growth(babies.get(i).genome().turtleType(), here) > 0
				&& (youngest < 0 || babies.get(i).age() < babies.get(youngest).age())) youngest = i; // seagrass never goes to one that cannot grow here
		}
		if (youngest < 0) return false;
		StoredTurtle t = babies.get(youngest);
		// stop just short of grown so the normal tick collects the drops
		int push = (int) Math.round(StoredTurtle.growTicks(t.genome()) / (double) FEEDS_TO_GROW * growth(t.genome().turtleType(), here));
		babies.set(youngest, t.withAge(Math.min(-1, t.age() + push)));
		food.decrement(1);
		world.spawnParticles(net.minecraft.particle.ParticleTypes.HAPPY_VILLAGER, pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0, 8, 0.5, 0.3, 0.5, 0.02);
		return true;
	}

	/**
	 * Grown turtles do not stay: into the best attached tube, or, with no large tube at all, out on top as a live turtle.
	 * They only wait while the tube is occupied.
	 */
	private boolean leave(ServerWorld world) {
		boolean left = false;
		List<BlockPos> cube = NurseryBlock.cube(pos);
		boolean piped = cube.stream().anyMatch(p -> Tubes.hasTube(world, p, false));
		while (!grown.isEmpty()) {
			if (piped) {
				if (!Tubes.send(world, cube, Cargo.of(grown.get(0)))) break;
			} else if (grown.get(0).spawn(world, pos.getX() + 1.0, pos.getY() + 2.05, pos.getZ() + 1.0) == null) {
				break;
			}
			grown.remove(0);
			left = true;
		}
		return left;
	}

	/** Put the grow-up products in the inventory; false (and nothing stored) if they do not fit. */
	private boolean collect(StoredTurtle t, Conditions here) {
		// slots 0-8 only; store() skips the food slot
		List<ItemStack> before = items.stream().map(ItemStack::copy).toList();
		int times = t.genome().dropMultiplier();
		if (times == 0) return true; // Unproductive: nothing, not even the scute
		boolean ok = store(new ItemStack(Items.TURTLE_SCUTE, times));
		ItemStack drop = Production.drop(t.genome(), here, world.getRandom());
		if (ok && !drop.isEmpty()) ok = store(drop);
		if (!ok) for (int i = 0; i < before.size(); i++) items.set(i, before.get(i));
		return ok;
	}

	@Override public boolean suits(Cargo cargo) { return master().formed() && cargo.turtle().map(StoredTurtle::baby).orElse(false); }

	@Override
	public int priority(Cargo cargo) {
		NurseryBlockEntity m = master();
		return m.formed() && cargo.turtle().isPresent() && cargo.turtle().get().baby() && m.babies.size() + m.grown.size() < CAPACITY ? 2 : 0;
	}

	@Override
	public void receive(Cargo cargo) {
		NurseryBlockEntity m = master();
		m.babies.add(cargo.turtle().orElseThrow());
		m.sync();
	}

	@Override
	@Nullable
	public StoredTurtle takeTurtle() {
		NurseryBlockEntity m = master();
		List<StoredTurtle> from = m.grown.isEmpty() ? m.babies : m.grown;
		if (from.isEmpty()) return null;
		StoredTurtle t = from.remove(from.size() - 1);
		m.sync();
		return t;
	}

	@Override
	public void use(PlayerEntity player) {
		if (!formed()) player.sendMessage(status(), true);
		else MachineScreenHandler.open(player, master(), ModScreens.NURSERY, master().data,
			Text.translatable(isClimate() ? "block.cheloniculture.climate_nursery" : "block.cheloniculture.nursery"));
	}

	@Override
	public Text status() {
		if (!formed()) return java.util.Objects.requireNonNullElse(world == null ? null : NurseryBlock.problem(world, pos), NurseryBlock.Problem.SHAPE).text();
		return Text.translatable("message.cheloniculture.nursery_status", babyCount(), grownCount());
	}

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return switch (slot) {
			case SLOT_FOOD -> stack.isOf(Items.SEAGRASS);
			case SLOT_BIOME -> isClimate() && Climate.isSample(stack);
			case SLOT_LAMP -> isClimate() && Climate.isDye(stack);
			default -> false;
		};
	}
	private static final int[] PRODUCTS = {0, 1, 2, 3, 4, 5, 6, 7, 8}, FOOD = {SLOT_FOOD}, TOP = {SLOT_FOOD, SLOT_BIOME, SLOT_LAMP};

	/**
	 * Hoppers, through any of the eight blocks: seagrass in from the top and sides (and, on a climate nursery, a sample
	 * and a dye from the top), the grow-up drops out of the bottom.
	 */
	@Override
	public int[] getAvailableSlots(Direction side) {
		return switch (side) {
			case DOWN -> PRODUCTS;
			case UP -> isClimate() ? TOP : FOOD;
			default -> FOOD;
		};
	}

	/** The sample and the dye are one of each, like a hand puts them in. */
	@Override
	public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) {
		return isValid(slot, stack) && (slot == SLOT_FOOD || getStack(slot).isEmpty());
	}

	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot < SLOT_FOOD; }
	@Override protected int storageSlots() { return SLOT_FOOD; }

	@Override
	public boolean handles(ItemStack stack) {
		return super.handles(stack) || stack.isOf(Items.SEAGRASS) || stack.isOf(ModItems.NURSERY_CLIMATE_KIT)
			|| isClimate() && (Climate.isSample(stack) || Climate.isDye(stack));
	}

	@Override
	public void useItem(PlayerEntity player, ItemStack stack) {
		NurseryBlockEntity m = master();
		if (!m.formed()) { player.sendMessage(status(), true); return; }
		if (stack.isOf(ModItems.NURSERY_CLIMATE_KIT)) {
			if (m.upgrade()) {
				stack.decrementUnlessCreative(1, player);
				player.getWorld().playSound(null, pos, SoundEvents.BLOCK_SMITHING_TABLE_USE, SoundCategory.BLOCKS, 0.8f, 1.1f);
			} else player.sendMessage(Text.translatable("message.cheloniculture.already_upgraded"), true);
			return;
		}
		if (Climate.isSample(stack) || Climate.isDye(stack)) {
			Climate.swapIn(player, stack, m, Climate.isDye(stack) ? SLOT_LAMP : SLOT_BIOME);
			m.syncLook();
			m.syncFluid();
			return;
		}
		if (!stack.isOf(Items.SEAGRASS)) { super.useItem(player, stack); return; }
		ItemStack food = m.items.get(SLOT_FOOD);
		int n = Math.min(stack.getCount(), stack.getMaxCount() - food.getCount());
		if (n > 0) {
			m.setStack(SLOT_FOOD, new ItemStack(Items.SEAGRASS, food.getCount() + n));
			stack.decrementUnlessCreative(n, player);
		}
	}

	// hoppers and the GUI reach the master's inventory through any of the eight blocks
	private DefaultedList<ItemStack> shared() { return master().items; }
	@Override public boolean isEmpty() { return shared().stream().allMatch(ItemStack::isEmpty); }
	@Override public ItemStack getStack(int slot) { return shared().get(slot); }
	@Override public ItemStack removeStack(int slot, int amount) { ItemStack s = Inventories.splitStack(shared(), slot, amount); master().markDirty(); return s; }
	@Override public ItemStack removeStack(int slot) { return Inventories.removeStack(shared(), slot); }
	@Override public void setStack(int slot, ItemStack stack) { shared().set(slot, stack); master().markDirty(); }
	@Override public void clear() { shared().clear(); }

	@Override
	public void onBroken(ServerWorld world) {
		for (StoredTurtle t : babies) spill(world, pos, Cargo.of(t));
		for (StoredTurtle t : grown) spill(world, pos, Cargo.of(t));
		babies.clear();
		grown.clear();
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Eating", eating);
		putList(nbt, "Babies", StoredTurtle.CODEC, babies, registries);
		putList(nbt, "Grown", StoredTurtle.CODEC, grown, registries);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		eating = nbt.getInt("Eating");
		babies = getList(nbt, "Babies", StoredTurtle.CODEC, registries);
		grown = getList(nbt, "Grown", StoredTurtle.CODEC, registries);
	}
}
