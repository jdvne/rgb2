package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.recipe.ConversionRecipe;
import org.devines.paratech.screen.ConverterScreenHandler;

/** One material in, one item out, on {@link Rf#CONVERTER_PER_TICK} RF a tick: the Hyper-Compression Machine, which also needs water beside it, and the Material Encoding Machine. */
public class ConverterBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen: {@code gui.paratech.converter.<name>}. */
	public enum Status { NOTHING, TOO_FEW, FULL, WATER, POWER, WORKING }

	public static final int SLOT_INPUT = 0, SLOT_OUTPUT = 1, SLOTS = 2;
	public final ConversionRecipe.Kind kind;
	private final ServerRecipeManager.MatchGetter<SingleStackRecipeInput, ConversionRecipe> recipes;
	private int progress, total, needed;
	private Status status = Status.NOTHING;
	/** The material in progress; another in its place starts over. */
	private Item working = Items.AIR;
	/** Ticks since it last had power. */
	private int dark;

	private ConverterBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, ConversionRecipe.Kind kind) {
		super(type, pos, state, SLOTS, Role.SINK, Rf.CONVERTER_MAX);
		this.kind = kind;
		recipes = ServerRecipeManager.createCachedMatchGetter(kind.type());
	}

	public static ConverterBlockEntity compression(BlockPos pos, BlockState state) { return new ConverterBlockEntity(ModBlocks.HYPER_COMPRESSION_MACHINE_BE, pos, state, ConversionRecipe.Kind.COMPRESSION); }
	public static ConverterBlockEntity encoding(BlockPos pos, BlockState state) { return new ConverterBlockEntity(ModBlocks.MATERIAL_ENCODING_MACHINE_BE, pos, state, ConversionRecipe.Kind.ENCODING); }

	public Status status() { return status; }

	/** Water on any of the six sides: a source, flowing, or in a waterlogged block. It is never used up. */
	private boolean cooled(ServerWorld world) {
		if (kind != ConversionRecipe.Kind.COMPRESSION) return true;
		for (Direction d : Direction.values()) if (world.isPosLoaded(pos.offset(d)) && world.getFluidState(pos.offset(d)).isIn(FluidTags.WATER)) return true;
		return false;
	}

	@Override
	public void serverTick(ServerWorld world) {
		status = run(world);
		// power comes once a second: too little of it shouldn't make the light flicker
		boolean lit = status == Status.WORKING || status == Status.POWER && getCachedState().get(AlloyFurnaceBlock.LIT) && ++dark <= Rf.PULSE;
		if (status == Status.WORKING) dark = 0;
		if (getCachedState().get(AlloyFurnaceBlock.LIT) != lit) world.setBlockState(pos, getCachedState().with(AlloyFurnaceBlock.LIT, lit));
	}

	/** One tick of work. Without water or power it keeps its progress and waits. */
	private Status run(ServerWorld world) {
		ItemStack in = items.get(SLOT_INPUT);
		ConversionRecipe recipe = in.isEmpty() ? null : recipes.getFirstMatch(new SingleStackRecipeInput(in), world).map(r -> r.value()).orElse(null);
		if (recipe == null) return stop(Status.NOTHING);
		needed = recipe.count();
		if (!in.isOf(working)) stop(Status.NOTHING);
		if (in.getCount() < needed) return stop(Status.TOO_FEW);
		if (!fits(recipe.result())) return stop(Status.FULL);
		if (!cooled(world)) return Status.WATER;
		if (energy < Rf.CONVERTER_PER_TICK) return Status.POWER;
		setEnergy(energy - Rf.CONVERTER_PER_TICK);
		working = in.getItem();
		total = recipe.time();
		if (++progress >= total) {
			progress = 0;
			in.decrement(needed);
			ItemStack out = items.get(SLOT_OUTPUT);
			if (out.isEmpty()) items.set(SLOT_OUTPUT, recipe.result().copy()); else out.increment(recipe.result().getCount());
		}
		markDirty();
		return Status.WORKING;
	}

	private Status stop(Status why) {
		if (progress != 0) { progress = 0; markDirty(); }
		return why;
	}

	private boolean fits(ItemStack result) {
		ItemStack out = items.get(SLOT_OUTPUT);
		return out.isEmpty() || ItemStack.areItemsAndComponentsEqual(out, result) && out.getCount() + result.getCount() <= out.getMaxCount();
	}

	/** Only what it can convert, so tubes and hoppers can't clog it. */
	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return slot == SLOT_INPUT && (!(world instanceof ServerWorld sw) || recipes.getFirstMatch(new SingleStackRecipeInput(stack), sw).isPresent());
	}

	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == SLOT_OUTPUT; }
	@Override protected int guiValues() { return 5; }
	@Override protected int guiValue(int i) { return switch (i) { case 0 -> energy; case 1 -> progress; case 2 -> total; case 3 -> status.ordinal(); default -> needed; }; }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new ConverterScreenHandler(syncId, inv, kind, this, gui); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Progress", progress); nbt.putInt("Total", total);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		progress = nbt.getInt("Progress"); total = nbt.getInt("Total");
		working = items.get(SLOT_INPUT).getItem();
	}
}
