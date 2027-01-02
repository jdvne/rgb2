package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.recipe.RecipePropertySet;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.recipe.SmeltingRecipe;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.WorkScreenHandler;
import org.jetbrains.annotations.Nullable;

/**
 * A furnace on {@link Rf#FURNACE_PER_TICK} RF a tick: the same smelting recipes in the same time. Experience builds up as in a
 * furnace, for whoever next takes from the output by hand, or breaks the machine.
 */
public class FurnaceMachineBlockEntity extends WorkBlockEntity {
	private final ServerRecipeManager.MatchGetter<SingleStackRecipeInput, SmeltingRecipe> recipes = ServerRecipeManager.createCachedMatchGetter(RecipeType.SMELTING);
	private float experience;
	/** Of the item being smelted. */
	private float next;

	public FurnaceMachineBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.FURNACE_MACHINE_BE, pos, state, SLOTS, Rf.FURNACE_PER_TICK, Rf.FURNACE_MAX); }

	public static boolean smelts(@Nullable World world, ItemStack stack) { return world != null && world.getRecipeManager().getPropertySet(RecipePropertySet.FURNACE_INPUT).canUse(stack); }

	@Nullable
	@Override
	protected Job job(ServerWorld world, ItemStack input) {
		SingleStackRecipeInput in = new SingleStackRecipeInput(input);
		SmeltingRecipe recipe = recipes.getFirstMatch(in, world).map(r -> r.value()).orElse(null);
		if (recipe == null) return null;
		next = recipe.getExperience();
		return new Job(recipe.craft(in, world.getRegistryManager()), recipe.getCookingTime());
	}

	@Override
	protected void finished(ItemStack input) {
		input.decrement(1);
		experience += next;
	}

	public float experience() { return experience; }

	/** Let out what has built up; a fraction of a point is a chance of one, as in a furnace. */
	public void dropExperience(ServerWorld world, Vec3d at) {
		int whole = (int) experience;
		if (world.random.nextFloat() < experience - whole) whole++;
		experience = 0;
		markDirty();
		if (whole > 0) ExperienceOrbEntity.spawn(world, at, whole);
	}

	@Override public boolean isValid(int slot, ItemStack stack) { return slot == SLOT_INPUT && smelts(world, stack); }
	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new WorkScreenHandler(syncId, inv, this, gui); }

	@Override
	protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.writeNbt(nbt, registries);
		nbt.putFloat("Experience", experience);
	}

	@Override
	protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		super.readNbt(nbt, registries);
		experience = nbt.getFloat("Experience");
	}
}
