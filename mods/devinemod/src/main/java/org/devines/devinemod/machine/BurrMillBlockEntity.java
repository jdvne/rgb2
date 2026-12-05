package org.devines.devinemod.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.Spu;
import org.devines.devinemod.power.CopperEnergySink;
import org.devines.devinemod.recipe.GrindingRecipe;
import org.devines.devinemod.recipe.ModRecipes;
import org.devines.devinemod.screen.BurrMillScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/** Grinds one item at a time by {@code devinemod:grinding} recipes; each finished grind costs {@link Spu#MILL_PER_GRIND}. */
public class BurrMillBlockEntity extends MachineBlockEntity implements CopperEnergySink {
	public static final int SLOT_INPUT = 0, SLOT_OUTPUT = 1;
	private final ServerRecipeManager.MatchGetter<SingleStackRecipeInput, GrindingRecipe> recipes = ServerRecipeManager.createCachedMatchGetter(ModRecipes.GRINDING);
	private int progress, grindTime;

	public BurrMillBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.BURR_MILL_BE, pos, state, 2, Spu.MILL_MAX);
	}

	private Optional<RecipeEntry<GrindingRecipe>> recipeFor(ItemStack stack) {
		return stack.isEmpty() || !(world instanceof ServerWorld sw) ? Optional.empty() : recipes.getFirstMatch(new SingleStackRecipeInput(stack), sw);
	}

	@Override
	protected void serverTick(World world, BlockPos pos, BlockState state) {
		ItemStack input = items.get(SLOT_INPUT);
		Optional<RecipeEntry<GrindingRecipe>> recipe = energy >= Spu.MILL_PER_GRIND ? recipeFor(input) : Optional.empty();
		ItemStack result = recipe.map(r -> r.value().craft(new SingleStackRecipeInput(input), world.getRegistryManager())).orElse(ItemStack.EMPTY);
		boolean working = !result.isEmpty() && fits(items.get(SLOT_OUTPUT), result);

		if (!working) {
			if (progress != 0) { progress = 0; grindTime = 0; markDirty(); }
		} else {
			grindTime = recipe.get().value().grindTime();
			if (++progress >= grindTime) {
				input.decrement(1);
				energy -= Spu.MILL_PER_GRIND;
				ItemStack out = items.get(SLOT_OUTPUT);
				if (out.isEmpty()) items.set(SLOT_OUTPUT, result);
				else out.increment(result.getCount());
				progress = 0;
			}
			markDirty();
		}
		if (state.get(BurrMillBlock.LIT) != working) world.setBlockState(pos, state.with(BurrMillBlock.LIT, working), Block.NOTIFY_LISTENERS);
	}

	private static boolean fits(ItemStack existing, ItemStack add) {
		return existing.isEmpty() || ItemStack.areItemsAndComponentsEqual(existing, add) && existing.getCount() + add.getCount() <= existing.getMaxCount();
	}

	@Override public boolean canReceiveCopperEnergy() { return energy < getMaxEnergy(); }
	@Override public void receiveCopperEnergy(int amount) { setEnergy(energy + amount); }

	@Override
	protected int guiValue(int index) {
		return switch (index) {
			case 1 -> progress;
			case 2 -> grindTime;
			default -> super.guiValue(index);
		};
	}

	@Override protected int guiValues() { return 3; }

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new BurrMillScreenHandler(syncId, inv, this, gui);
	}

	// hoppers: grindables in from the top and sides, dust out the bottom
	@Override
	public boolean isValid(int slot, ItemStack stack) {
		return slot == SLOT_INPUT && (!(world instanceof ServerWorld) || recipeFor(stack).isPresent());
	}

	@Override
	public int[] getAvailableSlots(Direction side) { return side == Direction.DOWN ? new int[]{SLOT_OUTPUT} : new int[]{SLOT_INPUT}; }

	@Override
	public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot == SLOT_OUTPUT; }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putInt("Progress", progress);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		progress = nbt.getInt("Progress");
	}
}
