package org.devines.rubies.machine;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.ServerRecipeManager;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.Spu;
import org.devines.rubies.power.CopperEnergySink;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.rubies.recipe.ModRecipes;
import org.devines.rubies.screen.MachiningTableScreenHandler;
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

	/** What a grid makes, empty if it is no recipe. */
	static ItemStack make(ServerWorld world, List<ItemStack> grid) {
		if (grid.stream().allMatch(ItemStack::isEmpty)) return ItemStack.EMPTY;
		MachiningInput input = new MachiningInput(grid);
		return world.getRecipeManager().getFirstMatch(ModRecipes.MACHINING, input, world).map(r -> r.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	/** Craft once: returns the result (empty if nothing to craft) after taking the ingredients and the SPU. */
	public ItemStack craft() {
		ItemStack result = preview();
		if (result.isEmpty()) return result;
		for (int i = 0; i < GRID; i++) {
			ItemStack s = items.get(i), back = s.getRecipeRemainder();
			s.decrement(1);
			if (back.isEmpty()) continue;
			if (s.isEmpty()) items.set(i, back);
			else ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, back);
		}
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

	@Override public int receiveCopperEnergy(int amount) { return receive(amount); }
	@Override protected int guiValues() { return 1; }

	@Nullable
	@Override
	public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) {
		return new MachiningTableScreenHandler(syncId, inv, this, gui);
	}
}
