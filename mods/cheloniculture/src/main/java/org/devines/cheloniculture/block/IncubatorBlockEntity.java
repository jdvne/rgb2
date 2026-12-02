package org.devines.cheloniculture.block;

import net.minecraft.block.BlockState;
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
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.IncubatorScreenHandler;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;

import java.util.ArrayList;
import java.util.List;

/**
 * The incubator. Eggs laid within {@link #ABSORB_RADIUS} blocks are absorbed (keeping their parents' genetics) and hatch
 * here after {@link #BASE_HATCH_TICKS} (half that while fuel is burning). Slots: 0 name tags (hatchlings get tagged),
 * 1 mutation modifier (catalyst / stabilizer potion; one is used per hatching clutch), 2 fuel.
 */
public class IncubatorBlockEntity extends LockableContainerBlockEntity {
	public static final int SLOT_TAGS = 0, SLOT_MODIFIER = 1, SLOT_FUEL = 2, SIZE = 3;
	public static final int MAX_CLUTCHES = 3, ABSORB_RADIUS = 4;
	/** Synced numbers for the GUI: [0] burn ticks left, [1] burn total, then per clutch: eggs, progress, mother type index, father type index. */
	public static final int DATA_COUNT = 2 + 4 * MAX_CLUTCHES;
	public static final int BASE_HATCH_TICKS = 2400;

	private DefaultedList<ItemStack> items = DefaultedList.ofSize(SIZE, ItemStack.EMPTY);
	private List<IncubatorClutch> clutches = new ArrayList<>();
	private int burnTime;
	private int burnTotal;
	private final PropertyDelegate delegate = new PropertyDelegate() {
		@Override public int get(int i) {
			if (i == 0) return burnTime;
			if (i == 1) return burnTotal;
			int c = (i - 2) / 4, f = (i - 2) % 4;
			if (c >= clutches.size()) return f >= 2 ? -1 : 0;
			IncubatorClutch k = clutches.get(c);
			return switch (f) { case 0 -> k.eggs(); case 1 -> k.progress(); case 2 -> TurtleTypes.ids().indexOf(k.mother().type()); default -> TurtleTypes.ids().indexOf(k.father().type()); };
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

	/** Shows 0-3 egg clusters inside the glass dome (blockstate property drives the model). */
	private void syncEggVisual() {
		if (world == null || world.isClient) return;
		BlockState st = getCachedState();
		if (st.contains(IncubatorBlock.EGGS) && st.get(IncubatorBlock.EGGS) != clutches.size()) world.setBlockState(pos, st.with(IncubatorBlock.EGGS, clutches.size()), net.minecraft.block.Block.NOTIFY_ALL);
	}

	public PropertyDelegate propertyDelegate() { return delegate; }

	public int clutchCount() { return clutches.size(); }

	public int eggCount() { return clutches.stream().mapToInt(IncubatorClutch::eggs).sum(); }

	public boolean isHeated() { return burnTime > 0; }

	// ---- ticking ---------------------------------------------------------------------------------------------------

	public static void tick(World world, BlockPos pos, BlockState state, IncubatorBlockEntity be) {
		if (!(world instanceof ServerWorld sw) || be.clutches.isEmpty()) return;
		if (be.burnTime > 0) be.burnTime--;
		if (be.burnTime <= 0) {
			int fuel = fuelTicks(be.items.get(SLOT_FUEL));
			if (fuel > 0) { be.items.get(SLOT_FUEL).decrement(1); be.burnTime = fuel; be.burnTotal = fuel; be.markDirty(); }
		}
		int speed = be.burnTime > 0 ? 2 : 1;
		List<IncubatorClutch> next = new ArrayList<>();
		for (IncubatorClutch c : be.clutches) {
			IncubatorClutch ticked = c.withProgress(c.progress() + speed);
			if (ticked.progress() >= BASE_HATCH_TICKS) be.hatch(sw, pos, ticked); else next.add(ticked);
		}
		if (next.size() != be.clutches.size() || sw.getTime() % 100 == 0) be.markDirty();
		be.clutches = next;
		be.syncEggVisual();
	}

	private void hatch(ServerWorld world, BlockPos pos, IncubatorClutch clutch) {
		Genetics.Inheritance inheritance = Genetics.Inheritance.NORMAL; // potions change gene inheritance only, never mutation odds
		ItemStack mod = items.get(SLOT_MODIFIER);
		if (ModPotions.is(mod, ModPotions.GENE_CATALYST)) { inheritance = Genetics.Inheritance.CATALYZED; items.set(SLOT_MODIFIER, ItemStack.EMPTY); }
		else if (ModPotions.is(mod, ModPotions.GENETIC_STABILIZER)) { inheritance = Genetics.Inheritance.STABILIZED; items.set(SLOT_MODIFIER, ItemStack.EMPTY); }

		for (int i = 0; i < clutch.eggs(); i++) {
			TurtleEntity baby = EntityType.TURTLE.create(world, SpawnReason.BREEDING);
			if (baby == null) continue;
			Genome g = Genetics.breed(clutch.mother(), clutch.father(), world.getRandom(), 1.0, inheritance);
			TurtleHooks.setGenome(baby, g);
			baby.setBreedingAge(-(int) (24000 / Gene.multiplier(g.level(Gene.GROWTH))));
			baby.setHomePos(pos);
			baby.refreshPositionAndAngles(pos.getX() + 0.5 + (world.getRandom().nextDouble() - 0.5) * 0.5, pos.getY() + 1.0,
				pos.getZ() + 0.5 + (world.getRandom().nextDouble() - 0.5) * 0.5, world.getRandom().nextFloat() * 360f, 0f);
			ItemStack tag = items.get(SLOT_TAGS);
			if (tag.isOf(Items.NAME_TAG)) {   // auto-tag the hatchling on a random flipper, like the pliers would
				TurtleHooks.applyTag(baby, world.getRandom().nextBoolean() ? "left" : "right", tag);
				tag.decrement(1);
			}
			world.spawnEntity(baby);
		}
		world.playSound(null, pos, SoundEvents.ENTITY_TURTLE_EGG_HATCH, SoundCategory.BLOCKS, 0.8f, 1.0f);
		world.spawnParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 10, 0.3, 0.2, 0.3, 0.02);
		markDirty();
	}

	public static int fuelTicks(ItemStack stack) {
		if (stack.isOf(Items.COAL) || stack.isOf(Items.CHARCOAL)) return 1600;
		if (stack.isOf(Items.BLAZE_ROD)) return 2400;
		return 0;
	}

	/** Human-readable status for the Genome Scanner. */
	public Text statusText() {
		if (clutches.isEmpty()) return Text.translatable("message.cheloniculture.incubator_empty");
		int best = clutches.stream().mapToInt(IncubatorClutch::progress).max().orElse(0);
		int ticksLeft = (BASE_HATCH_TICKS - best) / (isHeated() ? 2 : 1);
		String time = String.format("%d:%02d", ticksLeft / 1200, (ticksLeft / 20) % 60);
		return Text.translatable("message.cheloniculture.incubator_status", clutches.size(), eggCount(), time)
			.append(isHeated() ? Text.translatable("message.cheloniculture.incubator_heated") : Text.empty());
	}

	// ---- inventory / screen ------------------------------------------------------------------------------------------

	@Override protected Text getContainerName() { return Text.translatable("block.cheloniculture.incubator"); }

	@Override protected DefaultedList<ItemStack> getHeldStacks() { return items; }

	@Override protected void setHeldStacks(DefaultedList<ItemStack> inventory) { this.items = inventory; }

	@Override protected ScreenHandler createScreenHandler(int syncId, PlayerInventory playerInventory) {
		return new IncubatorScreenHandler(syncId, playerInventory, this, delegate);
	}

	@Override public int size() { return SIZE; }

	@Override
	public boolean isValid(int slot, ItemStack stack) { return accepts(slot, stack); }

	/** What each slot takes: tags -> name tags, modifier -> catalyst/stabilizer potion, fuel -> coal/charcoal/blaze rod. */
	public static boolean accepts(int slot, ItemStack stack) {
		return switch (slot) {
			case SLOT_TAGS -> stack.isOf(Items.NAME_TAG);
			case SLOT_MODIFIER -> ModPotions.is(stack, ModPotions.GENE_CATALYST) || ModPotions.is(stack, ModPotions.GENETIC_STABILIZER);
			case SLOT_FUEL -> fuelTicks(stack) > 0;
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
		clutches = new ArrayList<>(IncubatorClutch.CODEC.listOf().parse(registries.getOps(NbtOps.INSTANCE), nbt.get("Clutches")).result().orElse(List.of()));
	}

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		Inventories.writeNbt(nbt, items, registries);
		nbt.putInt("BurnTime", burnTime);
		nbt.putInt("BurnTotal", burnTotal);
		nbt.put("Clutches", IncubatorClutch.CODEC.listOf().encodeStart(registries.getOps(NbtOps.INSTANCE), clutches).getOrThrow());
	}
}
