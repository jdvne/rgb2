package org.devines.cheloniculture.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.behavior.Barrel;
import org.devines.cheloniculture.behavior.Storage;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.BarrelScreenHandler;

import java.util.List;
import java.util.function.BiConsumer;

/** The barrel turtle: 64 stacks of one item (issue #14), and nothing lost from the ones that used to be chests. */
final class BarrelSelftest {
	static void run(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		var player = FakePlayer.get(world);
		player.getInventory().clear();
		Vec3d here = Vec3d.ofBottomCenter(at);
		player.refreshPositionAndAngles(here.x + 1, here.y, here.z, 0, 0);
		Box area = new Box(at).expand(4);
		sweep(world, area);

		TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, here, TurtleTypes.BARREL, false, false);
		player.setSneaking(true);
		check.accept(player.interact(t, Hand.MAIN_HAND).isAccepted(), "sneak + empty hand opens the barrel turtle");
		player.setSneaking(false);
		check.accept(TurtleHooks.isReleasable(t) && Barrel.item(t).isEmpty() && Barrel.count(t) == 0, "a new barrel turtle is empty");

		// one item, 64 stacks of it
		ItemStack stone = new ItemStack(Items.COBBLESTONE, 64);
		int in = 0;
		for (int i = 0; i < 70; i++) in += Barrel.insert(t, stone, 64);
		check.accept(in == 64 * 64 && Barrel.count(t) == 4096 && Barrel.capacity(t) == 4096, "a barrel turtle holds 64 stacks of cobblestone, took " + in);
		check.accept(stone.getCount() == 64, "filling it leaves the caller's stack to the caller");
		check.accept(Barrel.insert(t, new ItemStack(Items.DIRT, 64), 64) == 0, "...and nothing else beside it");
		check.accept(!TurtleHooks.isReleasable(t), "a barrel turtle with items never swims off");
		ItemStack out = Barrel.take(t, 1000);
		check.accept(out.isOf(Items.COBBLESTONE) && out.getCount() == 64 && Barrel.count(t) == 4032, "it gives at most a stack at a time");
		while (!Barrel.take(t, 64).isEmpty()) {}
		check.accept(Barrel.count(t) == 0 && !Storage.hasItems(t) && Barrel.insert(t, new ItemStack(Items.DIRT, 5), 5) == 5, "emptied, it takes a new item");
		Barrel.take(t, 64);

		// things that stack to fewer, and the same item with different data
		int pearls = 0;
		for (int i = 0; i < 70; i++) pearls += Barrel.insert(t, new ItemStack(Items.ENDER_PEARL, 16), 16);
		check.accept(pearls == 64 * 16, "64 stacks of ender pearls are 16 each, took " + pearls);
		ItemStack named = new ItemStack(Items.ENDER_PEARL);
		named.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Special"));
		while (!Barrel.take(t, 64).isEmpty()) {}
		Barrel.insert(t, new ItemStack(Items.ENDER_PEARL), 1);
		check.accept(Barrel.insert(t, named, 1) == 0, "a renamed pearl is a different item");
		Barrel.take(t, 1);

		// its screen
		var screen = new BarrelScreenHandler(1, player.getInventory(), t);
		check.accept(Boolean.TRUE.equals(t.getAttached(ModAttachments.STORAGE_OPEN)), "the barrel turtle's lid opens");
		screen.setCursorStack(new ItemStack(Items.COBBLESTONE, 64));
		screen.onSlotClick(0, 1, SlotActionType.PICKUP, player);
		check.accept(screen.count() == 1 && screen.getCursorStack().getCount() == 63, "right-click puts one in");
		screen.onSlotClick(0, 0, SlotActionType.PICKUP, player);
		check.accept(screen.count() == 64 && screen.getCursorStack().isEmpty(), "left-click puts the stack in");
		screen.setCursorStack(new ItemStack(Items.DIRT, 3));
		screen.onSlotClick(0, 0, SlotActionType.PICKUP, player);
		check.accept(screen.count() == 64 && screen.getCursorStack().getCount() == 3, "a second item stays in hand");
		screen.setCursorStack(ItemStack.EMPTY);
		screen.onSlotClick(0, 1, SlotActionType.PICKUP, player);
		check.accept(screen.count() == 32 && screen.getCursorStack().getCount() == 32, "right-click takes half a stack");
		screen.onSlotClick(0, 0, SlotActionType.PICKUP, player);
		player.getInventory().setStack(9, new ItemStack(Items.COBBLESTONE, 10));
		player.getInventory().setStack(10, new ItemStack(Items.DIRT, 10));
		screen.onSlotClick(1, 0, SlotActionType.QUICK_MOVE, player); // the player's first two inventory slots
		screen.onSlotClick(2, 0, SlotActionType.QUICK_MOVE, player);
		check.accept(screen.count() == 74 && player.getInventory().getStack(9).isEmpty() && player.getInventory().getStack(10).getCount() == 10, "shift-click stores the barrel's item only");
		screen.onSlotClick(0, 0, SlotActionType.QUICK_MOVE, player);
		check.accept(screen.count() == 10 && player.getInventory().count(Items.COBBLESTONE) == 64, "shift-click takes a stack out");
		for (int i = 0; i < 36; i++) player.getInventory().setStack(i, new ItemStack(Items.DIRT, 64));
		screen.onSlotClick(0, 0, SlotActionType.QUICK_MOVE, player);
		check.accept(screen.count() == 10, "nothing is lost when the player has no room");
		player.getInventory().clear();
		screen.onClosed(player);
		check.accept(t.getAttached(ModAttachments.STORAGE_OPEN) == null, "the barrel turtle's lid shuts");

		// saving, then death
		while (Barrel.insert(t, stone, 64) > 0) {}
		t = reload(world, t);
		check.accept(Barrel.count(t) == 4096, "a full barrel turtle survives saving: " + Barrel.count(t));
		var late = new BarrelScreenHandler(1, player.getInventory(), t);
		t.damage(world, world.getDamageSources().lightningBolt(), 1000f);
		check.accept(dropped(world, area, Items.COBBLESTONE) == 4096, "a killed barrel turtle spills all of it: " + dropped(world, area, Items.COBBLESTONE));
		late.onSlotClick(0, 0, SlotActionType.PICKUP, player);
		check.accept(late.getCursorStack().isEmpty() && !late.canUse(player), "...and an open screen can't take it a second time");
		t.discard();
		sweep(world, area);

		// from an older world: a chest's worth of different things in 54 slots
		t = reload(world, TurtleRigs.oldBarrel(world, here));
		check.accept(Barrel.item(t).isOf(Items.OAK_LOG) && Barrel.count(t) == 94, "an old mixed barrel turtle is set to what it has most of");
		check.accept(dropped(world, area, Items.DIAMOND) == 0 && Storage.items(t).get(0).getCount() == 7, "...and keeps the rest until someone opens it");
		player.setSneaking(true);
		player.interact(t, Hand.MAIN_HAND);
		player.setSneaking(false);
		check.accept(Barrel.count(t) == 94 && dropped(world, area, Items.DIAMOND) == 7 && dropped(world, area, Items.DIAMOND_PICKAXE) == 1 && dropped(world, area, Items.OAK_LOG) == 0
			&& Storage.items(t).stream().filter(s -> !s.isEmpty()).allMatch(s -> s.isOf(Items.OAK_LOG)), "opening it drops the rest, once");
		sweep(world, area);

		// into a carrier, never opened: everything comes out
		Storage.items(t).set(40, new ItemStack(Items.EMERALD, 3));
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.TURTLE_CARRIER));
		player.interact(t, Hand.MAIN_HAND);
		check.accept(t.isRemoved() && dropped(world, area, Items.OAK_LOG) == 94 && dropped(world, area, Items.EMERALD) == 3, "packing a barrel turtle into a carrier spills all it holds");
		sweep(world, area);
		player.getInventory().clear();
	}

	private static TurtleEntity reload(ServerWorld world, TurtleEntity t) {
		NbtCompound nbt = new NbtCompound();
		t.saveSelfNbt(nbt);
		t.discard();
		TurtleEntity back = (TurtleEntity) EntityType.loadEntityWithPassengers(nbt, world, SpawnReason.LOAD, e -> e);
		world.spawnEntity(back);
		return back;
	}

	private static List<ItemEntity> items(ServerWorld world, Box area) { return world.getEntitiesByClass(ItemEntity.class, area, e -> true); }

	private static void sweep(ServerWorld world, Box area) { items(world, area).forEach(Entity::discard); }

	private static int dropped(ServerWorld world, Box area, Item item) {
		return items(world, area).stream().map(ItemEntity::getStack).filter(s -> s.isOf(item)).mapToInt(ItemStack::getCount).sum();
	}

	private BarrelSelftest() {}
}
