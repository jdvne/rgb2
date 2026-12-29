package org.devines.cheloniculture.automation;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.block.IncubatorClutch;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Tank controller: stores adult turtles as data, breeds pairs on a timer while fed seagrass, and sends the clutches out
 * through small tubes. Slot 0 is the seagrass, slot 1 a modifier potion (Gene Catalyst or Genetic Stabilizer): the next pair
 * to breed uses it up, and its clutch carries the effect to wherever the eggs hatch.
 */
public class TankBlockEntity extends MachineBlockEntity {
	/** Each matched pair breeds once per this long, on its own timer. */
	public static final int BREED_TICKS = 6000;
	public static final int SLOT_FOOD = 0, SLOT_MODIFIER = 1, SIZE = 2;
	public static final int FOOD_PER_BREED = 2, MAX_PENDING = 4;

	private List<StoredTurtle> turtles = new ArrayList<>();
	private List<IncubatorClutch> pending = new ArrayList<>();
	private List<TankPair> pairs = new ArrayList<>();
	private TankShape shape;
	private String problem = "tank.cheloniculture.no_inside";
	private int age;

	public TankBlockEntity(BlockPos pos, BlockState state) { super(ModAutomation.TANK_BE, pos, state, SIZE); }

	public List<StoredTurtle> turtles() { return turtles; }
	@Nullable public TankShape shape() { return shape; }
	public List<TankPair> pairs() { return pairs; }

	@Nullable
	public TankPair pairOf(int turtle) {
		for (TankPair p : pairs) if (p.has(turtle)) return p;
		return null;
	}

	/** Match two unmatched turtles; naming the same turtle twice breaks up its pair. */
	public void match(int a, int b) {
		if (a < 0 || b < 0 || a >= turtles.size() || b >= turtles.size()) return;
		if (a == b) pairs.removeIf(p -> p.has(a));
		else if (pairOf(a) == null && pairOf(b) == null) pairs.add(new TankPair(a, b, 0));
		else return;
		sync();
	}

	public int pendingClutches() { return pending.size(); }
	/** Test helper. */
	public void clearPending() { pending.clear(); }

	/** Re-scan the walls. */
	public void validate() {
		if (world == null) return;
		TankShape.Result r = TankShape.find(world, pos);
		problem = r.problem();
		if (!java.util.Objects.equals(shape, r.shape())) {
			if (shape != null) shape.setFormed(world, false);
			shape = r.shape();
			sync();
		}
		if (shape != null) shape.setFormed(world, true);
	}

	@Override
	public void serverTick(ServerWorld world) {
		if (age++ % 20 == 0) validate();
		if (shape == null) return;
		if (age % 10 == 0 && !pending.isEmpty() && send(world, Cargo.of(pending.get(0)))) {
			pending.remove(0);
			markDirty();
		}
		boolean progressed = false;
		for (int i = 0; i < pairs.size(); i++) {
			TankPair p = pairs.get(i);
			if (!canBreed(p)) continue;
			progressed = true;
			if (p.progress() + 1 < breedTicks(p)) pairs.set(i, p.withProgress(p.progress() + 1));
			else { breed(p, world.getRandom()); pairs.set(i, p.withProgress(0)); }
		}
		if (progressed && age % 20 == 0) sync(); // the GUI's pair bars
	}

	/** BREED_TICKS is the pair's cooldown at average fertility; the two parents' own cooldowns scale it. */
	public int breedTicks(TankPair p) {
		if (Math.max(p.a(), p.b()) >= turtles.size()) return BREED_TICKS;
		double cooldown = (turtles.get(p.a()).genome().breedCooldownTicks() + turtles.get(p.b()).genome().breedCooldownTicks()) / 2.0;
		return (int) Math.round(BREED_TICKS * cooldown / Genome.BREED_COOLDOWN_TICKS);
	}

	/** False if either of the pair has the Infertile gene. */
	private boolean fertile(TankPair p) {
		return Math.max(p.a(), p.b()) < turtles.size() && turtles.get(p.a()).genome().canBreed() && turtles.get(p.b()).genome().canBreed();
	}

	private boolean canBreed(TankPair p) {
		return shape != null && fertile(p) && Math.max(p.a(), p.b()) < Math.min(turtles.size(), shape.capacity())
			&& fits(turtles.get(p.a())) && fits(turtles.get(p.b()))
			&& items.get(0).getCount() >= FOOD_PER_BREED && pending.size() < MAX_PENDING;
	}

	/** Out through a tube touching any part of the tank. */
	private boolean send(ServerWorld world, Cargo cargo) {
		for (BlockPos p : BlockPos.iterate(shape.min().add(-1, -1, -1), shape.min().add(shape.width(), 2, shape.depth()))) {
			if (shape.inShell(p) && Tubes.send(world, p.toImmutable(), cargo)) return true;
		}
		return false;
	}

	/** The pair makes a clutch, eats, and uses the modifier potion if there is one. */
	public boolean breed(TankPair p, Random random) {
		if (!fertile(p) || items.get(0).getCount() < FOOD_PER_BREED) return false;
		items.get(0).decrement(FOOD_PER_BREED);
		boolean swap = random.nextBoolean();
		var mother = turtles.get(swap ? p.b() : p.a()).genome();
		pending.add(new IncubatorClutch(mother, turtles.get(swap ? p.a() : p.b()).genome(), TurtleHooks.clutchSize(mother.level(Gene.FERTILITY), random), 0)
			.withInheritance(ModPotions.inheritance(items.get(SLOT_MODIFIER))));
		items.set(SLOT_MODIFIER, ItemStack.EMPTY);
		markDirty();
		return true;
	}

	/** Nether and End turtles only live in a tank whose bed recreates their dimension (see {@link TankShape}). */
	private boolean fits(StoredTurtle t) { return shape != null && shape.fits(t.genome().turtleType()); }

	@Override public boolean suits(Cargo cargo) { return !cargo.small() && cargo.turtle().isPresent() && (shape == null || fits(cargo.turtle().get())); }

	@Override
	public int priority(Cargo cargo) {
		if (cargo.small() || cargo.turtle().isEmpty()) return 0;
		validate();
		return shape != null && turtles.size() < shape.capacity() && fits(cargo.turtle().get()) ? 2 : 0;
	}

	@Override
	public void receive(Cargo cargo) {
		turtles.add(cargo.turtle().orElseThrow());
		sync();
	}

	@Override
	@Nullable
	public StoredTurtle takeTurtle() {
		if (turtles.isEmpty()) return null;
		StoredTurtle t = turtles.remove(turtles.size() - 1);
		pairs.removeIf(p -> p.has(turtles.size()));
		sync();
		return t;
	}

	/** What each slot takes. Both have their own, so neither seagrass nor potions can crowd the other out. */
	public static boolean accepts(int slot, ItemStack stack) { return slot == SLOT_FOOD ? stack.isOf(Items.SEAGRASS) : slot == SLOT_MODIFIER && ModPotions.isModifier(stack); }

	/** Items that go into a tank when used on any of its blocks. */
	public static boolean feeds(ItemStack stack) { return accepts(SLOT_FOOD, stack) || accepts(SLOT_MODIFIER, stack); }

	@Override public boolean handles(ItemStack stack) { return super.handles(stack) || feeds(stack); }

	@Override
	public void useItem(PlayerEntity player, ItemStack stack) {
		validate();
		StoredTurtle held = org.devines.cheloniculture.item.TurtleCarrierItem.turtle(stack);
		if (held != null && shape != null && !fits(held)) {
			NurseryRealm home = NurseryRealm.home(held.genome().turtleType());
			player.sendMessage(Text.translatable("tank.cheloniculture.wrong_realm", Text.translatable(home.langKey()), Text.translatable(home.langKey() + ".bed")), true);
			return;
		}
		if (!feeds(stack)) { super.useItem(player, stack); return; }
		int slot = accepts(SLOT_FOOD, stack) ? SLOT_FOOD : SLOT_MODIFIER;
		ItemStack in = items.get(slot);
		int n = !in.isEmpty() && !ItemStack.areItemsAndComponentsEqual(in, stack) ? 0 : Math.min(stack.getCount(), stack.getMaxCount() - in.getCount());
		if (n > 0) {
			setStack(slot, stack.copyWithCount(in.getCount() + n));
			stack.decrementUnlessCreative(n, player);
		}
		player.sendMessage(status(), true);
	}

	@Override
	public Text status() {
		if (shape == null) return Text.translatable(problem);
		Text base = Text.translatable("tank.cheloniculture.status", Text.translatable(shape.realm().langKey()), shape.width(), shape.depth(), turtles.size(), shape.capacity(), items.get(0).getCount(), pending.size());
		ItemStack potion = items.get(SLOT_MODIFIER);
		return potion.isEmpty() ? base : Text.translatable("tank.cheloniculture.status_modifier", base, potion.getName());
	}

	@Override
	public void use(PlayerEntity player) {
		validate();
		if (shape == null) super.use(player); // says what is wrong with the walls
		else MachineScreenHandler.open(player, this, ModScreens.TANK, data, Text.translatable("block.cheloniculture.tank_controller"));
	}

	/** Why the tank is or is not breeding: 0 breeding, 1 no matched pair, 2 no seagrass, 3 clutches backed up, 4 only infertile pairs. */
	private int breedState() {
		if (pairs.isEmpty()) return 1;
		if (pairs.stream().noneMatch(this::fertile)) return 4;
		if (items.get(0).getCount() < FOOD_PER_BREED) return 2;
		return pending.size() >= MAX_PENDING ? 3 : 0;
	}

	/** GUI numbers: state, clutches waiting, capacity. */
	private final PropertyDelegate data = MachineScreenHandler.properties(3, i -> switch (i) {
		case 0 -> breedState();
		case 1 -> pending.size();
		default -> shape == null ? 0 : shape.capacity();
	});

	@Override public boolean isValid(int slot, ItemStack stack) { return accepts(slot, stack); }

	/** Hoppers on any face of the controller, or on any frame or glass block of the formed tank ({@link TankParts}), feed it seagrass and modifier potions; nothing comes out. */
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return false; }

	@Override
	public void onBroken(ServerWorld world) {
		if (shape != null) shape.setFormed(world, false);
		for (StoredTurtle t : turtles) spill(world, pos, Cargo.of(t));
		for (IncubatorClutch c : pending) spill(world, pos, Cargo.of(c));
		turtles.clear();
		pairs.clear();
		pending.clear();
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		putList(nbt, "Turtles", StoredTurtle.CODEC, turtles, registries);
		putList(nbt, "Pending", IncubatorClutch.CODEC, pending, registries);
		putList(nbt, "Pairs", TankPair.CODEC, pairs, registries);
		if (shape != null) nbt.putIntArray("Shape", new int[] {shape.min().getX(), shape.min().getY(), shape.min().getZ(), shape.width(), shape.depth(), shape.realm().ordinal()});
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		turtles = getList(nbt, "Turtles", StoredTurtle.CODEC, registries);
		pending = getList(nbt, "Pending", IncubatorClutch.CODEC, registries);
		pairs = getList(nbt, "Pairs", TankPair.CODEC, registries);
		int[] s = nbt.getIntArray("Shape");
		// a 6th number is the realm; older tanks were all Overworld
		shape = s.length >= 5 ? new TankShape(new BlockPos(s[0], s[1], s[2]), s[3], s[4], s.length > 5 ? NurseryRealm.values()[Math.min(s[5], 2)] : NurseryRealm.OVERWORLD) : null;
	}
}
