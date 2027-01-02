package org.devines.paratech.command;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.BreakingMachineBlockEntity;
import org.devines.paratech.machine.BreakingMachineBlockEntity.Status;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.Spills;
import org.devines.paratech.screen.BreakingMachineScreenHandler;
import org.devines.paratech.tube.TubeFilterItem;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import static org.devines.paratech.machine.BreakingMachineBlockEntity.SLOTS;
import static org.devines.paratech.machine.BreakingMachineBlockEntity.SLOT_FILTER;

/** The part of {@link Selftest} for a breaking machine with a tube filter in it. */
final class FilterChecks {
	static ItemStack filter(Item... items) {
		ItemStack stack = new ItemStack(ModItems.TUBE_FILTER);
		if (items.length > 0) stack.set(ModComponents.FILTER, List.of(items));
		return stack;
	}

	private static int power(Rig r) { return r.be(4, 0, 0, MachineBlockEntity.class).getEnergy() + r.be(5, 0, 0, MachineBlockEntity.class).getEnergy(); }

	/** Put this in front, give the machine time for it, and say whether it broke. What it cost must fit. */
	private static boolean broke(Rig r, BlockState state, BiConsumer<Boolean, String> check) {
		BreakingMachineBlockEntity machine = r.be(4, 0, 0, BreakingMachineBlockEntity.class);
		for (int i = 0; i < SLOTS; i++) machine.setStack(i, ItemStack.EMPTY);
		r.world.setBlockState(r.at(4, 1, 0), state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		int before = power(r);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 60);
		boolean gone = r.get(4, 1, 0).isAir();
		check.accept(before - power(r) == (gone ? Rf.BREAK_COST : 0) && machine.status() == (gone ? Status.NOTHING : Status.FILTERED) && machine.gui.get(2) == 0,
			state + (gone ? " costs 500 RF to break" : " is left alone for nothing, and not even cracked") + ", used " + (before - power(r)) + ", " + machine.status());
		return gone;
	}

	static void run(Rig r, BiConsumer<Boolean, String> check) {
		BreakingMachineBlockEntity machine = r.be(4, 0, 0, BreakingMachineBlockEntity.class);
		BlockState stone = Blocks.STONE.getDefaultState(), dirt = Blocks.DIRT.getDefaultState(), wheat = Blocks.WHEAT.getDefaultState().with(CropBlock.AGE, 7);
		check.accept(r.get(4, 1, 0).isOf(Blocks.STONE) && machine.status() == Status.FILTERED, "stone isn't on the list, so it stays");
		r.set(4, -1, 0, Blocks.AIR);
		check.accept(broke(r, dirt, check) && broke(r, Blocks.COBBLESTONE.getDefaultState(), check) && !broke(r, stone, check), "a whitelist lets it break what is on it and nothing else");
		machine.setBlacklist(true);
		check.accept(!broke(r, dirt, check) && broke(r, stone, check), "a blacklist is the other way round");

		// blocks that go by another item, and one that has none
		machine.setBlacklist(false);
		machine.setStack(SLOT_FILTER, filter(Items.WHEAT_SEEDS, Items.TORCH, Items.CARROT, Items.REDSTONE, Items.OAK_SIGN));
		for (BlockState s : new BlockState[]{wheat, Blocks.WALL_TORCH.getDefaultState(), Blocks.CARROTS.getDefaultState(), Blocks.REDSTONE_WIRE.getDefaultState(), Blocks.OAK_WALL_SIGN.getDefaultState()}) check.accept(broke(r, s, check), s + " goes by its item");
		check.accept(!broke(r, Blocks.FROSTED_ICE.getDefaultState(), check), "what has no item can't be on a list");
		machine.setStack(SLOT_FILTER, filter(Items.WHEAT));
		check.accept(!broke(r, wheat, check), "the crop isn't what it yields");

		for (boolean blacklist : new boolean[]{false, true}) {
			machine.setBlacklist(blacklist);
			machine.setStack(SLOT_FILTER, filter());
			check.accept(broke(r, stone, check) && broke(r, dirt, check), "an empty list keeps nothing out, blacklist " + blacklist);
		}

		// turned round halfway, it starts over
		machine.setBlacklist(false);
		machine.setStack(SLOT_FILTER, filter(Items.OBSIDIAN));
		r.set(4, 1, 0, Blocks.OBSIDIAN);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 20);
		check.accept(machine.gui.get(2) == 20, "obsidian takes longer, at " + machine.gui.get(2));
		machine.setBlacklist(true);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 1);
		check.accept(machine.gui.get(2) == 0 && machine.status() == Status.FILTERED, "and a list turned round stops it at once");

		pipes(r, machine, check);
		saved(r, machine, check);
		screen(r, machine, check);

		machine.setStack(SLOT_FILTER, filter(Items.DIRT, Items.STONE));
		List<ItemStack> spilled = Spills.breakBlock(r.world, r.at(4, 0, 0));
		check.accept(spilled.stream().filter(s -> ItemStack.areEqual(s, filter(Items.DIRT, Items.STONE))).count() == 1, "broken, it gives the filter back with its list, got " + spilled);
	}

	/** The filter is no drop: it neither keeps the machine from being empty nor leaves it through a tube, and no drop takes its place. */
	private static void pipes(Rig r, BreakingMachineBlockEntity machine, BiConsumer<Boolean, String> check) {
		for (int i = 0; i < SLOTS; i++) machine.setStack(i, ItemStack.EMPTY);
		machine.setBlacklist(false);
		machine.setStack(SLOT_FILTER, filter(Items.CHEST));
		r.set(4, 1, 0, Blocks.CHEST);
		for (int i = 0; i < 27; i++) r.be(4, 1, 0, ChestBlockEntity.class).setStack(i, new ItemStack(Items.COBBLESTONE, 64));
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 80);
		check.accept(r.get(4, 1, 0).isAir() && IntStream.range(0, SLOTS).noneMatch(i -> machine.getStack(i).isEmpty()) && ItemStack.areEqual(machine.getStack(SLOT_FILTER), filter(Items.CHEST)), "with nothing but a filter in it, it is empty enough to break a full chest");
		r.world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, new net.minecraft.util.math.Box(r.at(4, 1, 0)).expand(4), e -> true).forEach(net.minecraft.entity.Entity::discard);

		machine.setStack(SLOT_FILTER, ItemStack.EMPTY);
		r.set(4, 1, 0, Blocks.STONE);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 60);
		check.accept(r.get(4, 1, 0).isOf(Blocks.STONE) && machine.status() == Status.FULL && machine.getStack(SLOT_FILTER).isEmpty(), "full, it puts no drops where the filter goes");

		for (int i = 0; i < SLOTS; i++) machine.setStack(i, ItemStack.EMPTY);
		machine.setStack(SLOT_FILTER, filter(Items.CHEST));
		for (Direction d : Direction.values()) {
			int seen = 0;
			for (var view : ItemStorage.SIDED.find(r.world, r.at(4, 0, 0), d)) if (!view.isResourceBlank()) seen++;
			check.accept(seen == 0 && IntStream.of(machine.getAvailableSlots(d)).noneMatch(i -> i == SLOT_FILTER) && !machine.canExtract(SLOT_FILTER, machine.getStack(SLOT_FILTER), d), "no tube or hopper sees the filter from " + d);
		}
		machine.setStack(SLOT_FILTER, ItemStack.EMPTY);
		check.accept(HopperBlockEntity.transfer(null, machine, filter(), Direction.UP).getCount() == 1, "or puts one in");
	}

	private static void saved(Rig r, BreakingMachineBlockEntity machine, BiConsumer<Boolean, String> check) {
		var registries = r.world.getRegistryManager();
		for (int i = 0; i < SLOTS; i++) machine.setStack(i, new ItemStack(Items.DIRT, i + 1));
		machine.setBlacklist(true);
		machine.setStack(SLOT_FILTER, filter(Items.STONE));
		NbtCompound nbt = machine.createNbtWithIdentifyingData(registries);
		BreakingMachineBlockEntity again = (BreakingMachineBlockEntity) BlockEntity.createFromNbt(machine.getPos(), machine.getCachedState(), nbt, registries);
		check.accept(again != null && again.blacklist() && ItemStack.areEqual(again.getStack(SLOT_FILTER), filter(Items.STONE)), "the filter and what its list means are saved");
		nbt.remove("Blacklist");
		nbt.getList("Items", NbtElement.COMPOUND_TYPE).removeIf(e -> ((NbtCompound) e).getByte("Slot") == SLOT_FILTER);
		BreakingMachineBlockEntity old = (BreakingMachineBlockEntity) BlockEntity.createFromNbt(machine.getPos(), machine.getCachedState(), nbt, registries);
		check.accept(old != null && !old.blacklist() && old.getStack(SLOT_FILTER).isEmpty() && IntStream.range(0, SLOTS).allMatch(i -> old.getStack(i).getCount() == i + 1), "a machine from before there were filters still has its items");
		for (int i = 0; i < SLOTS; i++) machine.setStack(i, ItemStack.EMPTY);
	}

	private static void screen(Rig r, BreakingMachineBlockEntity machine, BiConsumer<Boolean, String> check) {
		PlayerEntity player = new MemeticSelftest.Patient(r.world);
		machine.setBlacklist(false);
		machine.setStack(SLOT_FILTER, ItemStack.EMPTY);
		BreakingMachineScreenHandler screen = new BreakingMachineScreenHandler(0, player.getInventory(), machine, machine.gui);
		int ghosts = SLOT_FILTER + 1, hotbar = screen.slots.size() - 9;
		check.accept(!screen.slots.get(ghosts).isEnabled() && !screen.onButtonClick(player, BreakingMachineScreenHandler.SWITCH_LIST) && !machine.blacklist(), "without a filter there is no list and no button");
		player.getInventory().setStack(0, filter(Items.DIRT).copyWithCount(2));
		player.getInventory().setStack(1, new ItemStack(Items.STONE, 5));
		screen.quickMove(player, hotbar);
		check.accept(machine.getStack(SLOT_FILTER).getCount() == 1 && player.getInventory().getStack(0).getCount() == 1 && screen.slots.get(ghosts).isEnabled() && screen.slots.get(ghosts).getStack().isOf(Items.DIRT), "one filter goes in, and its list shows");
		screen.quickMove(player, hotbar + 1);
		screen.setCursorStack(new ItemStack(Items.SAND, 3));
		screen.onSlotClick(ghosts + 7, 0, SlotActionType.PICKUP, player);
		screen.onSlotClick(ghosts + 8, 0, SlotActionType.PICKUP, player);
		check.accept(TubeFilterItem.list(machine.getStack(SLOT_FILTER)).equals(List.of(Items.DIRT, Items.STONE, Items.SAND)) && player.getInventory().getStack(1).getCount() == 5 && screen.getCursorStack().getCount() == 3, "shift-clicks and clicks add to it, each item once, and use nothing up, got " + TubeFilterItem.list(machine.getStack(SLOT_FILTER)));
		screen.setCursorStack(ItemStack.EMPTY);
		screen.onSlotClick(ghosts, 0, SlotActionType.PICKUP, player);
		check.accept(screen.onButtonClick(player, BreakingMachineScreenHandler.SWITCH_LIST) && machine.blacklist() && screen.blacklist(), "the button turns the list round");
		screen.onSlotClick(SLOT_FILTER, 0, SlotActionType.PICKUP, player);
		check.accept(ItemStack.areEqual(screen.getCursorStack(), filter(Items.STONE, Items.SAND)) && machine.getStack(SLOT_FILTER).isEmpty(), "an empty click takes one off the list, and the filter comes out with what is left, got " + TubeFilterItem.list(screen.getCursorStack()));
		screen.setCursorStack(ItemStack.EMPTY);
		player.getInventory().clear();
	}

	private FilterChecks() {}
}
