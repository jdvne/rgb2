package org.devines.gunner.screen;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.devines.gunner.Gunner;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.SatchelItem;

/**
 * An open Ammunition Satchel. Every change is written to the stack at once, so there is nothing to lose when the screen goes; and what a reload takes from the stack meanwhile shows here. The
 * satchel can't be moved while it is open, and if it goes some other way (dropped, died with) the screen closes and no click counts any more.
 */
public class SatchelScreenHandler extends ScreenHandler {
	/** The client is told the slot of the inventory that the satchel is in. */
	public static final ExtendedScreenHandlerType<SatchelScreenHandler, Integer> TYPE = Registry.register(Registries.SCREEN_HANDLER, Gunner.id("ammunition_satchel"),
		new ExtendedScreenHandlerType<>((id, inventory, at) -> new SatchelScreenHandler(id, inventory, ItemStack.EMPTY, at), PacketCodecs.VAR_INT.cast()));
	public static final int WIDTH = 176, HEIGHT = 150;
	private static final int COLUMNS = 6, SIZE = Tuning.SATCHEL_SLOTS;

	public record Factory(ItemStack satchel, int at) implements ExtendedScreenHandlerFactory<Integer> {
		@Override public Integer getScreenOpeningData(ServerPlayerEntity player) { return at; }
		@Override public Text getDisplayName() { return satchel.getName(); }
		@Override public ScreenHandler createMenu(int id, PlayerInventory inventory, PlayerEntity player) { return new SatchelScreenHandler(id, inventory, satchel, at); }
	}

	private final PlayerInventory player;
	/** Empty on the client. */
	private final ItemStack satchel;
	private final int at;
	private ContainerComponent known;
	private final SimpleInventory inside = new SimpleInventory(SIZE) {
		@Override public void markDirty() { super.markDirty(); write(); }
	};

	public SatchelScreenHandler(int id, PlayerInventory player, ItemStack satchel, int at) {
		super(TYPE, id);
		this.player = player;
		this.satchel = satchel;
		this.at = at;
		read();
		for (int i = 0; i < SIZE; i++) addSlot(new Slot(inside, i, 35 + i % COLUMNS * 18, 18 + i / COLUMNS * 18) {
			@Override public boolean canInsert(ItemStack stack) { return stack.isIn(SatchelItem.AMMO); }
		});
		for (int i = 0; i < 36; i++) addSlot(new Slot(player, i < 27 ? i + 9 : i - 27, 8 + i % 9 * 18, i < 27 ? 67 + i / 9 * 18 : 125) {
			@Override public boolean canInsert(ItemStack stack) { return getIndex() != at; }
			@Override public boolean canTakeItems(PlayerEntity who) { return getIndex() != at; }
		});
	}

	private void read() {
		if (satchel.isEmpty() || satchel.get(DataComponentTypes.CONTAINER) == known) return;
		known = satchel.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT);
		known.copyTo(inside.getHeldStacks());
	}

	private void write() {
		if (satchel.isEmpty()) return;
		known = ContainerComponent.fromStacks(inside.getHeldStacks());
		satchel.set(DataComponentTypes.CONTAINER, known);
	}

	private boolean isServer() { return !player.player.getWorld().isClient; }

	@Override public boolean canUse(PlayerEntity who) { return !isServer() || !satchel.isEmpty() && player.getStack(at) == satchel; }

	@Override
	public void onSlotClick(int slot, int button, SlotActionType type, PlayerEntity who) {
		if (!canUse(who) || type == SlotActionType.SWAP && button == at) return; // a number key, or F, that would take the satchel
		read();
		super.onSlotClick(slot, button, type, who);
	}

	@Override
	public void sendContentUpdates() {
		read();
		super.sendContentUpdates();
	}

	@Override
	public ItemStack quickMove(PlayerEntity who, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack() || !slot.canTakeItems(who)) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), before = stack.copy();
		if (index < SIZE ? !insertItem(stack, SIZE, slots.size(), true) : !stack.isIn(SatchelItem.AMMO) || !insertItem(stack, 0, SIZE, false)) return ItemStack.EMPTY;
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
		else slot.markDirty();
		return before;
	}

	public static void register() {}
}
