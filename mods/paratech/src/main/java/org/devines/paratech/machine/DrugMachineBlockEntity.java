package org.devines.paratech.machine;

import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.recipe.Recipe;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.recipe.DrugRecipe;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;
import org.devines.paratech.screen.DrugMachineScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** Up to three items, a fluid, a bottle and perhaps data into a drug ({@link DrugRecipe}), on {@link Rf#DRUG_PER_TICK} RF a tick. The data tool stays. */
public class DrugMachineBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen: {@code gui.paratech.drug.<name>}. */
	public enum Status { NOTHING, TOO_FEW, FLUID, BOTTLE, FULL, POWER, WORKING }

	/** Three inputs first. */
	public static final int INPUTS = DrugRecipe.PARTS, SLOT_FLUID = 3, SLOT_BOTTLE = 4, SLOT_DATA = 5, SLOT_OUTPUT = 6, SLOTS = 7;

	/** Holds only fluids that some recipe needs. */
	public final SingleFluidStorage tank = new SingleFluidStorage() {
		@Override protected long getCapacity(FluidVariant variant) { return Rf.DRUG_TANK; }
		@Override protected boolean canInsert(FluidVariant variant) { return recipes().stream().anyMatch(r -> variant.isOf(r.value().fluid())); }
		@Override protected void onFinalCommit() { markDirty(); }
	};
	private int progress, total;
	private Status status = Status.NOTHING;
	/** The recipe in progress; another in its place starts over. */
	@Nullable private RegistryKey<Recipe<?>> working;
	/** Ticks since it last had power. */
	private int dark;
	/** While a bucket is being swapped for an empty one. */
	private boolean emptying;

	public DrugMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.DRUG_MACHINE_BE, pos, state, SLOTS, Role.SINK, Rf.DRUG_MAX); }

	public Status status() { return status; }

	private Collection<RecipeEntry<DrugRecipe>> recipes() { return world instanceof ServerWorld sw ? sw.getRecipeManager().getAllOfType(ModRecipes.DRUG) : List.of(); }

	/** A full bucket, a water bottle and the like. */
	public static boolean holdsFluid(ItemStack stack) { return !stack.isEmpty() && fluid(stack) != null && StorageUtil.findStoredResource(fluid(stack)) != null; }
	@Nullable private static Storage<FluidVariant> fluid(ItemStack stack) { return FluidStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack)); }

	private GridInput input() { return new GridInput(List.copyOf(items.subList(0, INPUTS)), DataToolItem.data(items.get(SLOT_DATA))); }

	/** What the inputs are for. A recipe that uses the data in the machine goes before one that doesn't, so a data tool picks between them. */
	@Nullable
	private RecipeEntry<DrugRecipe> choose(GridInput input) {
		return recipes().stream().filter(r -> r.value().matches(input, world))
			.max(Comparator.comparing((RecipeEntry<DrugRecipe> r) -> r.value().data().isPresent()).thenComparing(r -> r.id().getValue())).orElse(null);
	}

	@Override
	public void serverTick(ServerWorld world) {
		fill();
		status = run();
		// power comes once a second: too little of it shouldn't make the light flicker
		boolean lit = status == Status.WORKING || status == Status.POWER && getCachedState().get(AlloyFurnaceBlock.LIT) && ++dark <= Rf.PULSE;
		if (status == Status.WORKING) dark = 0;
		if (getCachedState().get(AlloyFurnaceBlock.LIT) != lit) world.setBlockState(pos, getCachedState().with(AlloyFurnaceBlock.LIT, lit));
	}

	/** Empties a bucket in the fluid slot into the tank, if all of it fits; the bucket stays. */
	private void fill() {
		if (!canFill(items.get(SLOT_FLUID))) return;
		emptying = true;
		try {
			var from = ContainerItemContext.ofSingleSlot(InventoryStorage.of(this, null).getSlot(SLOT_FLUID)).find(FluidStorage.ITEM);
			if (from != null) StorageUtil.move(from, tank, v -> true, FluidConstants.BUCKET, null);
		} finally { emptying = false; }
	}

	private boolean canFill(ItemStack stack) {
		Storage<FluidVariant> in = stack.isEmpty() ? null : fluid(stack);
		FluidVariant variant = in == null ? null : StorageUtil.findStoredResource(in);
		return variant != null && (!(world instanceof ServerWorld) || recipes().stream().anyMatch(r -> variant.isOf(r.value().fluid())));
	}

	/** One tick of work. Without power it keeps its progress and waits. */
	private Status run() {
		if (items.subList(0, INPUTS).stream().allMatch(ItemStack::isEmpty)) return stop(Status.NOTHING);
		GridInput input = input();
		RecipeEntry<DrugRecipe> entry = choose(input);
		if (entry == null) return stop(Status.NOTHING);
		DrugRecipe recipe = entry.value();
		if (working != null && !entry.id().equals(working)) stop(Status.NOTHING);
		working = entry.id();
		if (!recipe.enough(input)) return stop(Status.TOO_FEW);
		if (!tank.variant.isOf(recipe.fluid()) || tank.amount < recipe.droplets()) return stop(Status.FLUID);
		if (items.get(SLOT_BOTTLE).isEmpty()) return stop(Status.BOTTLE);
		ItemStack out = items.get(SLOT_OUTPUT), result = recipe.result();
		if (!out.isEmpty() && !(ItemStack.areItemsAndComponentsEqual(out, result) && out.getCount() + result.getCount() <= out.getMaxCount())) return stop(Status.FULL);
		if (energy < Rf.DRUG_PER_TICK) return Status.POWER;
		setEnergy(energy - Rf.DRUG_PER_TICK);
		total = recipe.time();
		if (++progress >= total) {
			progress = 0;
			for (DrugRecipe.Part part : recipe.parts()) {
				int left = part.count();
				for (int s = 0; s < INPUTS && left > 0; s++) if (part.ingredient().test(items.get(s))) {
					int n = Math.min(left, items.get(s).getCount());
					items.get(s).decrement(n);
					left -= n;
				}
			}
			items.get(SLOT_BOTTLE).decrement(1);
			tank.amount -= recipe.droplets();
			if (tank.amount == 0) tank.variant = FluidVariant.blank();
			if (out.isEmpty()) items.set(SLOT_OUTPUT, result.copy()); else out.increment(result.getCount());
		}
		markDirty();
		return Status.WORKING;
	}

	private Status stop(Status why) {
		if (progress != 0) { progress = 0; markDirty(); }
		return why;
	}

	// ---- items ---------------------------------------------------------------------------------------------------

	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return switch (slot) {
			case SLOT_FLUID -> emptying || canFill(stack);
			case SLOT_BOTTLE -> stack.isOf(Items.GLASS_BOTTLE);
			case SLOT_DATA -> stack.getItem() instanceof DataToolItem;
			case SLOT_OUTPUT -> false;
			default -> !(world instanceof ServerWorld) || recipes().stream().anyMatch(r -> r.value().parts().stream().anyMatch(p -> p.ingredient().test(stack)));
		};
	}

	/** Tubes and hoppers keep each item to one input slot, so that one of them can't take all three. */
	@Override
	public boolean canInsert(int slot, ItemStack stack, @Nullable Direction dir) {
		if (slot < INPUTS) for (int s = 0; s < INPUTS; s++) if (s != slot && ItemStack.areItemsEqual(items.get(s), stack)) return false;
		return super.canInsert(slot, stack, dir);
	}

	/** The product, and empty buckets. */
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == SLOT_OUTPUT || slot == SLOT_FLUID && !canFill(stack); }

	@Override protected int guiValues() { return 6; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> progress; case 2 -> total; case 3 -> status.ordinal(); case 4 -> (int) tank.amount; default -> Registries.FLUID.getRawId(tank.variant.getFluid()); }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new DrugMachineScreenHandler(syncId, inv, this, gui); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Progress", progress); nbt.putInt("Total", total);
		NbtCompound fluid = new NbtCompound();
		tank.writeNbt(fluid, registries);
		nbt.put("Tank", fluid);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		progress = nbt.getInt("Progress"); total = nbt.getInt("Total");
		if (nbt.contains("Tank")) tank.readNbt(nbt.getCompound("Tank"), registries);
	}
}
