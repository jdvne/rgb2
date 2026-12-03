package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.collection.DefaultedList;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A chest on a tamed turtle: 27 slots only its owner can use. Having the {@code PACK} attachment is what "wearing a
 * chest" means. The chest and its contents drop whenever the turtle stops being a live, kept turtle (death, carrier,
 * shears), so they never travel through machines. Mining turtles have their own chest.
 */
public final class Pack {
	public static final int SIZE = 27;

	public static boolean has(TurtleEntity t) { return t.hasAttached(ModAttachments.PACK); }

	/** Tamed adults, except missile turtles (they die by blowing up, which would take the cargo with them). */
	public static boolean canEquip(TurtleEntity t) {
		TurtleType type = Roles.of(t);
		return t.isAlive() && !t.isBaby() && Loyalty.owner(t) != null && type != TurtleTypes.MISSILE && type != TurtleTypes.MINING;
	}

	/** Chest in hand equips it, sneak with an empty hand opens it, sneak with shears takes it off. Null = not for us. */
	@Nullable
	public static ActionResult interact(TurtleEntity t, PlayerEntity player, Hand hand) {
		if (hand != Hand.MAIN_HAND || !player.getUuid().equals(Loyalty.owner(t))) return null;
		ItemStack stack = player.getStackInHand(hand);
		// the synced flag is all a client knows about
		boolean chested = Boolean.TRUE.equals(t.getAttached(ModAttachments.CHESTED));
		if (stack.isOf(Items.CHEST) && !chested && canEquip(t)) {
			if (!t.getWorld().isClient) {
				equip(t);
				if (!player.getAbilities().creativeMode) stack.decrement(1);
				t.playSound(SoundEvents.ENTITY_DONKEY_CHEST, 0.8f, 1f);
			}
			return ActionResult.SUCCESS;
		}
		if (!chested || !player.shouldCancelInteraction()) return null;
		if (stack.isEmpty()) {
			if (!t.getWorld().isClient) open(t, player);
			return ActionResult.SUCCESS;
		}
		if (stack.isOf(Items.SHEARS)) {
			if (t.getWorld() instanceof ServerWorld world) {
				drop(world, t);
				t.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, 1f, 1f);
			}
			return ActionResult.SUCCESS;
		}
		return null;
	}

	public static void equip(TurtleEntity t) {
		t.setAttached(ModAttachments.PACK, DefaultedList.ofSize(SIZE, ItemStack.EMPTY));
		t.setAttached(ModAttachments.CHESTED, true);
		t.setPersistent();
	}

	/** The synced flag is not saved, so restore it when a turtle loads. */
	public static void onLoad(TurtleEntity t) {
		if (has(t)) t.setAttached(ModAttachments.CHESTED, true);
	}

	/** Spill the chest and everything in it. Safe to call on any turtle, any number of times. */
	public static void drop(ServerWorld world, TurtleEntity t) {
		List<ItemStack> items = t.removeAttached(ModAttachments.PACK);
		if (items == null) return;
		t.removeAttached(ModAttachments.CHESTED);
		t.dropStack(world, new ItemStack(Items.CHEST));
		for (int i = 0; i < items.size(); i++) {
			ItemStack stack = items.set(i, ItemStack.EMPTY); // an open screen must not keep a copy
			if (!stack.isEmpty()) t.dropStack(world, stack);
		}
	}

	/** A live view of a chested turtle's items, unusable the moment the turtle or its chest is gone. */
	public static SimpleInventory view(TurtleEntity t) {
		DefaultedList<ItemStack> items = t.getAttached(ModAttachments.PACK);
		return new SimpleInventory(SIZE) {
			@Override public ItemStack getStack(int i) { return items.get(i); }
			@Override public void setStack(int i, ItemStack stack) { items.set(i, stack); }
			@Override public ItemStack removeStack(int i, int n) { return items.get(i).split(n); }
			@Override public ItemStack removeStack(int i) { return items.set(i, ItemStack.EMPTY); }
			@Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
			@Override public boolean canPlayerUse(PlayerEntity p) {
				return t.isAlive() && t.getAttached(ModAttachments.PACK) == items && p.getUuid().equals(Loyalty.owner(t)) && p.squaredDistanceTo(t) < 64;
			}
		};
	}

	private static void open(TurtleEntity t, PlayerEntity player) {
		if (!has(t)) return;
		player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
			(id, inventory, p) -> GenericContainerScreenHandler.createGeneric9x3(id, inventory, view(t)), t.getDisplayName()));
	}

	private Pack() {}
}
