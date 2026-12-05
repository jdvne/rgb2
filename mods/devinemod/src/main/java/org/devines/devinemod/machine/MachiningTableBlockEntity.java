package org.devines.devinemod.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.Spu;
import org.devines.devinemod.power.CopperEnergySink;
import org.devines.devinemod.recipe.MachiningInput;
import org.devines.devinemod.recipe.MachiningRecipe;
import org.devines.devinemod.recipe.ModRecipes;
import org.devines.devinemod.screen.MachiningTableScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A 4x2 crafting grid that keeps its items like a chest and spends {@link Spu#TABLE_PER_CRAFT} per craft. A recipe
 * fills the whole grid (everything outside its pattern must be empty), so a craft takes one item from every
 * occupied slot.
 */
public class MachiningTableBlockEntity extends MachineBlockEntity implements CopperEnergySink {
	public static final int GRID = MachiningInput.WIDTH * MachiningInput.HEIGHT;
	private final ServerRecipeManager.MatchGetter<MachiningInput, MachiningRecipe> recipes = ServerRecipeManager.createCachedMatchGetter(ModRecipes.MACHINING);
	private final List<Runnable> listeners = new ArrayList<>();

	public MachiningTableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlocks.MACHINING_TABLE_BE, pos, state, GRID, Spu.TABLE_MAX);
	}

	@Override
	protected void serverTick(World world, BlockPos pos, BlockState state) {}

	/** What the output slot shows: the recipe's result, or nothing if no recipe matches or there isn't enough SPU. */
	public ItemStack preview() {
		if (!(world instanceof ServerWorld sw) || energy < Spu.TABLE_PER_CRAFT) return ItemStack.EMPTY;
		MachiningInput input = new MachiningInput(items);
		return recipes.getFirstMatch(input, sw).map(r -> r.value().craft(input, sw.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	/** Craft once: returns the result (empty if nothing to craft) after taking the ingredients and the SPU. */
	public ItemStack craft() {
		ItemStack result = preview();
		if (result.isEmpty()) return result;
		for (ItemStack s : items) if (!s.isEmpty()) s.decrement(1);
		energy -= Spu.TABLE_PER_CRAFT;
		markDirty();
		return result;
	}

	public void addListener(Runnable r) { listeners.add(r); }

	public void removeListener(Runnable r) { listeners.remove(r); }

	@Override
	public void markDirty() {
		super.markDirty();
		for (Runnable r : List.copyOf(listeners)) r.run();
	}

	@Override public boolean canReceiveCopperEnergy() { return energy < getMaxEnergy(); }
	@Override public void receiveCopperEnergy(int amount) { setEnergy(energy + amount); }
	@Override protected int guiValues() { return 1; }

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachiningTableScreenHandler(syncId, inv, this, gui);
	}
}
