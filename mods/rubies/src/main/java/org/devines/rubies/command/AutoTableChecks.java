package org.devines.rubies.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.ModComponents;
import org.devines.rubies.ModItems;
import org.devines.rubies.Spu;
import org.devines.rubies.machine.AutoMachiningTableBlock;
import org.devines.rubies.machine.AutoMachiningTableBlockEntity;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.rubies.screen.AutoMachiningTableScreenHandler;

import java.util.List;
import java.util.function.BiConsumer;

/** The self-test's part for the auto machining table. */
final class AutoTableChecks {
	private static final int OUT = AutoMachiningTableBlockEntity.SLOT_OUTPUT, LEFT = AutoMachiningTableBlockEntity.SLOT_LEFTOVER, GRID = AutoMachiningTableBlockEntity.GRID;

	static void run(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 12, -3, 3, 6);
		for (MachiningRecipe recipe : RubiesCommand.machining(r.world)) everyRecipe(r, recipe, check);
		waiting(r, check);
		pattern(r, check);
		leftovers(r, check);
		screen(r, check);
		broken(r, check);
	}

	private static AutoMachiningTableBlockEntity table(Rig r, int energy, Item... pattern) {
		r.set(3, 0, 0, Blocks.AIR);
		AutoMachiningTableBlockEntity t = r.machine(3, 0, 0, ModBlocks.AUTO_MACHINING_TABLE, energy);
		for (int i = 0; i < pattern.length; i++) if (pattern[i] != null) t.setPattern(i, new ItemStack(pattern[i]));
		return t;
	}

	private static AutoMachiningTableBlockEntity plates(Rig r, int energy) {
		Item l = ModItems.LITHIUM_INGOT;
		return table(r, energy, l, l, null, null, l, l, null, null);
	}

	private static int count(Inventory inv, Item item) {
		int n = 0;
		for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(item)) n += inv.getStack(i).getCount();
		return n;
	}

	/** Items of {@code item} lying around the table; they are taken away. */
	private static int lying(Rig r, Item item) {
		int n = 0;
		for (ItemEntity e : r.world.getEntitiesByClass(ItemEntity.class, new Box(r.at(3, 0, 0)).expand(3), e -> true)) {
			if (e.getStack().isOf(item)) n += e.getStack().getCount();
			e.discard();
		}
		return n;
	}

	/** Both tables of the rig work off their stock, and the real hoppers feed one and empty it. */
	static void rig(Rig r, BiConsumer<Boolean, String> check) {
		for (int lane : new int[]{-2, 2}) {
			AutoMachiningTableBlockEntity t = r.machine(3, lane, 2);
			ItemStack makes = t.result().copy();
			check.accept(!makes.isEmpty() && r.world.getBlockState(r.at(3, lane, 2)).get(org.devines.rubies.machine.MachineBlock.PORTS.get(lane < 0 ? r.right : r.right.getOpposite())),
				"the rig's table at " + lane + " has a recipe and a wire running into it");
			t.fastForward(4 * Spu.AUTO_TABLE_TICKS);
			check.accept(t.getStack(OUT).isOf(makes.getItem()) && t.getStack(OUT).getCount() == 4 * makes.getCount() && t.getEnergy() == Spu.AUTO_TABLE_MAX - 4 * Spu.AUTO_TABLE_PER_CRAFT,
				"the rig's table at " + lane + " makes 4 of " + makes + " in " + 4 * Spu.AUTO_TABLE_TICKS + " ticks, got " + t.getStack(OUT) + " with " + t.getEnergy() + " RF left");
		}
		AutoMachiningTableBlockEntity t = r.machine(3, -2, 2);
		Inventory chest = (Inventory) r.world.getBlockEntity(r.at(3, -2, 4));
		int iron = count(chest, Items.IRON_INGOT);
		for (int i = 0; i < 200; i++) for (int u : new int[]{3, 1})
			if (r.world.getBlockEntity(r.at(3, -2, u)) instanceof HopperBlockEntity h) HopperBlockEntity.serverTick(r.world, h.getPos(), h.getCachedState(), h);
		int in = count(t, Items.IRON_INGOT), onTheWay = count((Inventory) r.world.getBlockEntity(r.at(3, -2, 3)), Items.IRON_INGOT);
		check.accept(in > 0 && in + onTheWay + count(chest, Items.IRON_INGOT) == iron, "a hopper brings iron in from above, " + in + " of " + iron);
		check.accept(t.getStack(OUT).isEmpty() && count((Inventory) r.world.getBlockEntity(r.at(3, -2, 0)), ModItems.BURR) + count((Inventory) r.world.getBlockEntity(r.at(3, -2, 1)), ModItems.BURR) == 4,
			"the hopper below takes the burrs away, " + t.getStack(OUT) + " left");
	}

	/** Any mod's recipe: brought as a hopper does, one kind after the other, far more than is needed, and it still gets every part. */
	private static void everyRecipe(Rig r, MachiningRecipe recipe, BiConsumer<Boolean, String> check) {
		List<ItemStack> parts = RubiesCommand.parts(recipe);
		AutoMachiningTableBlockEntity t = table(r, Spu.AUTO_TABLE_MAX, parts.stream().map(s -> s.isEmpty() ? null : s.getItem()).toArray(Item[]::new));
		bring(t, parts);
		check.accept(HopperBlockEntity.transfer(null, t, new ItemStack(Items.ROTTEN_FLESH), Direction.UP).getCount() == 1, "an auto table takes nothing its pattern doesn't");
		int spent = 0, used = (int) parts.stream().filter(s -> !s.isEmpty()).count();
		for (int craft = 0; craft < 2; craft++) { // some parts don't stack, so each craft is brought its own
			bring(t, parts);
			spent += stock(t);
			t.fastForward(Spu.AUTO_TABLE_TICKS);
			spent -= stock(t);
		}
		check.accept(t.getStack(OUT).isOf(recipe.result().getItem()) && t.getStack(OUT).getCount() == 2 * recipe.result().getCount() && spent == 2 * used,
			"an auto table makes " + recipe.result() + " twice from " + used + " parts each, got " + t.getStack(OUT) + " for " + spent);
	}

	private static void bring(AutoMachiningTableBlockEntity t, List<ItemStack> parts) {
		for (ItemStack part : parts) if (!part.isEmpty()) for (int i = 0; i <= GRID; i++) HopperBlockEntity.transfer(null, t, part.copyWithCount(part.getMaxCount()), Direction.UP);
	}

	private static int stock(AutoMachiningTableBlockEntity t) {
		int n = 0;
		for (int i = 0; i < GRID; i++) n += t.getStack(i).getCount();
		return n;
	}

	private static void waiting(Rig r, BiConsumer<Boolean, String> check) {
		Item l = ModItems.LITHIUM_INGOT;
		AutoMachiningTableBlockEntity t = plates(r, Spu.AUTO_TABLE_PER_CRAFT - 1);
		t.setStack(0, new ItemStack(l, 9)); // all in one slot: a craft draws from any
		t.fastForward(2 * Spu.AUTO_TABLE_TICKS);
		check.accept(t.getStack(OUT).isEmpty() && count(t, l) == 9 && !r.world.getBlockState(r.at(3, 0, 0)).get(AutoMachiningTableBlock.LIT), "an auto table 1 RF short waits");
		t.receiveCopperEnergy(1);
		t.fastForward(Spu.AUTO_TABLE_TICKS - 1);
		check.accept(t.getStack(OUT).isEmpty() && t.getEnergy() == Spu.AUTO_TABLE_PER_CRAFT && r.world.getBlockState(r.at(3, 0, 0)).get(AutoMachiningTableBlock.LIT), "it works, lit, and pays at the end");
		t.fastForward(1);
		check.accept(t.getStack(OUT).getCount() == 1 && count(t, l) == 5 && t.getEnergy() == 0, "a plate takes 4 lithium and " + Spu.AUTO_TABLE_PER_CRAFT + " RF, left " + count(t, l) + " and " + t.getEnergy());
		t.setEnergy(Spu.AUTO_TABLE_MAX);
		t.setStack(OUT, new ItemStack(ModItems.LITHIUM_PLATE, 64));
		t.fastForward(2 * Spu.AUTO_TABLE_TICKS);
		check.accept(count(t, l) == 5 && t.getEnergy() == Spu.AUTO_TABLE_MAX && t.getStack(OUT).getCount() == 64, "with its output full it uses nothing");
		t.setStack(OUT, new ItemStack(Items.DIRT));
		t.fastForward(2 * Spu.AUTO_TABLE_TICKS);
		check.accept(count(t, l) == 5 && t.getStack(OUT).isOf(Items.DIRT), "nor with something else in the way");
		t.setStack(OUT, ItemStack.EMPTY);
		t.fastForward(2 * Spu.AUTO_TABLE_TICKS);
		check.accept(t.getStack(OUT).getCount() == 1 && count(t, l) == 1, "one lithium is too few for the next, got " + t.getStack(OUT));
	}

	private static void pattern(Rig r, BiConsumer<Boolean, String> check) {
		Item l = ModItems.LITHIUM_INGOT, iron = Items.IRON_INGOT;
		AutoMachiningTableBlockEntity t = plates(r, Spu.AUTO_TABLE_MAX);
		lying(r, l); // what the last table dropped
		for (int i : new int[]{0, 1, 4, 5}) t.setStack(i, new ItemStack(l, 3));
		t.fastForward(Spu.AUTO_TABLE_TICKS / 2);
		t.setPattern(0, new ItemStack(iron));
		check.accept(t.getStack(0).isEmpty() && lying(r, l) == 3 && count(t, l) == 9, "changing a cell throws out its stock and no more, " + count(t, l) + " left");
		check.accept(t.result().isEmpty(), "iron in a plate makes nothing");
		t.setStack(0, new ItemStack(iron, 3));
		t.fastForward(2 * Spu.AUTO_TABLE_TICKS);
		check.accept(count(t, l) == 9 && count(t, iron) == 3 && t.getEnergy() == Spu.AUTO_TABLE_MAX, "a pattern that is no recipe uses nothing, and its stock stays");
		t.setPattern(0, new ItemStack(iron, 64));
		check.accept(count(t, iron) == 3 && t.getPattern(0).getCount() == 1, "setting a cell to what it was keeps its stock");
		var saved = t.createNbt(r.world.getRegistryManager());
		AutoMachiningTableBlockEntity again = table(r, 0);
		again.read(saved, r.world.getRegistryManager());
		check.accept(again.getPattern(0).isOf(iron) && again.getPattern(5).isOf(l) && again.getPattern(2).isEmpty() && count(again, l) == 9 && again.getEnergy() == Spu.AUTO_TABLE_MAX, "pattern, stock and power are saved");
	}

	private static void leftovers(Rig r, BiConsumer<Boolean, String> check) {
		AutoMachiningTableBlockEntity t = table(r, 0);
		lying(r, Items.BUCKET);
		ItemStack bucket = new ItemStack(Items.BUCKET), bottle = new ItemStack(Items.GLASS_BOTTLE);
		check.accept(t.giveBack(List.of(bucket, ItemStack.EMPTY, bucket)) && t.getStack(LEFT).getCount() == 2, "two buckets come back together");
		check.accept(!t.giveBack(List.of(bucket, bottle)) && t.getStack(LEFT).getCount() == 2, "a bottle waits for the buckets to go, and the bucket with it");
		t.setStack(LEFT, ItemStack.EMPTY);
		check.accept(t.giveBack(List.of(bucket, bottle)) && t.getStack(LEFT).isOf(Items.BUCKET) && lying(r, Items.GLASS_BOTTLE) == 1, "a second kind pops out on top");
		check.accept(t.canExtract(LEFT, bucket, Direction.DOWN) && t.canExtract(OUT, bucket, Direction.DOWN) && !t.canExtract(0, bucket, Direction.DOWN), "hoppers take what is made and given back, never the stock");
	}

	/** Like a player: pattern by cursor and by the recipe viewer's buttons, then a shift-click of parts. */
	private static void screen(Rig r, BiConsumer<Boolean, String> check) {
		FakePlayer player = FakePlayer.get(r.world);
		player.getInventory().clear();
		Item l = ModItems.LITHIUM_INGOT;
		AutoMachiningTableBlockEntity t = table(r, Spu.AUTO_TABLE_MAX);
		var h = new AutoMachiningTableScreenHandler(0, player.getInventory(), t);
		h.setCursorStack(new ItemStack(l, 5));
		for (int cell : new int[]{0, 1, 4, 5}) h.onSlotClick(cell, 0, SlotActionType.PICKUP, player);
		check.accept(h.getCursorStack().getCount() == 5 && t.isEmpty() && h.getSlot(GRID).getStack().isOf(ModItems.LITHIUM_PLATE), "a pattern costs nothing and shows the plate, got " + h.getSlot(GRID).getStack());
		h.setCursorStack(ItemStack.EMPTY);
		h.onSlotClick(GRID, 0, SlotActionType.PICKUP, player);
		h.onSlotClick(GRID, 0, SlotActionType.QUICK_MOVE, player);
		check.accept(h.getCursorStack().isEmpty() && player.getInventory().isEmpty(), "what the pattern makes can't be taken");
		player.getInventory().setStack(0, new ItemStack(l, 40));
		h.onSlotClick(h.machineSlots() + 27, 0, SlotActionType.QUICK_MOVE, player);
		check.accept(count(t, l) == 40 && player.getInventory().isEmpty(), "shift-click puts parts in stock, got " + count(t, l));
		h.onSlotClick(0, 0, SlotActionType.PICKUP, player);
		check.accept(t.getPattern(0).isEmpty(), "an empty cursor clears a cell");
		lying(r, l);
		List<ItemStack> burr = RubiesCommand.parts(RubiesCommand.machining(r.world).stream().filter(m -> m.result().isOf(ModItems.BURR)).findFirst().orElseThrow());
		for (int i = 0; i < GRID; i++) check.accept(h.onButtonClick(player, AutoMachiningTableScreenHandler.button(i, burr.get(i).getItem())), "button for cell " + i);
		check.accept(t.result().isOf(ModItems.BURR), "the recipe viewer's buttons set a burr, got " + t.result());
		check.accept(!h.onButtonClick(player, -1) && !h.onButtonClick(player, Integer.MAX_VALUE) && t.result().isOf(ModItems.BURR), "a made-up button does nothing");
		h.onClosed(player);
		player.getInventory().clear();
	}

	private static void broken(Rig r, BiConsumer<Boolean, String> check) {
		Item l = ModItems.LITHIUM_INGOT;
		AutoMachiningTableBlockEntity t = plates(r, 420);
		t.setStack(0, new ItemStack(l, 7));
		t.setStack(OUT, new ItemStack(ModItems.LITHIUM_PLATE, 2));
		lying(r, l);
		var drops = net.minecraft.block.Block.getDroppedStacks(r.world.getBlockState(r.at(3, 0, 0)), r.world, r.at(3, 0, 0), t, null, new ItemStack(Items.IRON_PICKAXE));
		check.accept(drops.size() == 1 && drops.getFirst().isOf(ModBlocks.AUTO_MACHINING_TABLE.asItem()) && drops.getFirst().getOrDefault(ModComponents.ENERGY, 0) == 420, "a broken auto table keeps its power: " + drops);
		r.world.setBlockState(r.at(3, 0, 0), Blocks.AIR.getDefaultState());
		int plates = 0, lithium = 0;
		for (ItemEntity e : r.world.getEntitiesByClass(ItemEntity.class, new Box(r.at(3, 0, 0)).expand(3), e -> true)) {
			if (e.getStack().isOf(l)) lithium += e.getStack().getCount();
			if (e.getStack().isOf(ModItems.LITHIUM_PLATE)) plates += e.getStack().getCount();
			e.discard();
		}
		check.accept(plates == 2 && lithium == 7, "it drops its stock and products, and not its pattern: " + lithium + " lithium, " + plates + " plates");
	}

	private AutoTableChecks() {}
}
