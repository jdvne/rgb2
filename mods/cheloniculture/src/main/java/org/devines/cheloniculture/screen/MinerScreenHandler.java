package org.devines.cheloniculture.screen;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerState;
import org.devines.cheloniculture.behavior.MinerTask;
import org.jetbrains.annotations.Nullable;

/** The mining turtle's controls: pickaxe, chest and fuel slots, cargo, and buttons (sent as screen button clicks). */
public class MinerScreenHandler extends ScreenHandler {
	public static final int TOOL_Y = 84, CARGO_Y = 104, CHEST_ROWS_Y = 122, PLAYER_Y = 188, FUEL_X = 52;
	/** Numbers synced to the screen. */
	public static final int SIZE_0 = 0, RUNNING = 3, STATUS = 4, HEADING = 5, TASK = 6, ON = 7, RELATIVE = 8, FUEL = 9, LEFT = 10, FUEL_MAX = 11, COUNT = 12;

	@Nullable private final TurtleEntity turtle;
	/** The turtle's entity id (client side: to read where it stands). */
	public final int turtleId;
	private final PropertyDelegate numbers;

	/** Client side: contents and numbers arrive by sync. */
	public MinerScreenHandler(int syncId, PlayerInventory player, int turtleId) {
		this(syncId, player, null, turtleId, new SimpleInventory(MinerState.SLOTS), new ArrayPropertyDelegate(COUNT));
	}

	public MinerScreenHandler(int syncId, PlayerInventory player, TurtleEntity turtle) {
		this(syncId, player, turtle, turtle.getId(), live(Miner.state(turtle)), numbers(turtle, Miner.state(turtle)));
	}

	private MinerScreenHandler(int syncId, PlayerInventory player, @Nullable TurtleEntity turtle, int turtleId, Inventory cargo, PropertyDelegate numbers) {
		super(ModScreens.MINER, syncId);
		this.turtle = turtle;
		this.turtleId = turtleId;
		this.numbers = numbers;
		// slots are added in inventory order so a slot's index matches its inventory index
		addSlot(new Slot(cargo, 0, 8, TOOL_Y) {
			@Override public boolean canInsert(ItemStack stack) { return stack.isIn(ItemTags.PICKAXES); }
			@Override public int getMaxItemCount() { return 1; }
			@Override public Identifier getBackgroundSprite() { return Identifier.ofVanilla("container/slot/pickaxe"); }
		});
		for (int i = 1; i < MinerState.CHEST_SLOT; i++) addSlot(new Slot(cargo, i, 8 + (i - 1) * 18, CARGO_Y));
		addSlot(new Slot(cargo, MinerState.CHEST_SLOT, 30, TOOL_Y) {
			@Override public boolean canInsert(ItemStack stack) { return stack.isOf(Items.CHEST); }
			@Override public Identifier getBackgroundSprite() { return Identifier.of("cheloniculture", "container/slot/chest"); }
			@Override public int getMaxItemCount() { return 1; }
			@Override public boolean canTakeItems(PlayerEntity p) {
				for (int i = MinerState.BASE_SLOTS; i < MinerState.FUEL_SLOT; i++) if (!cargo.getStack(i).isEmpty()) return false; // empty the chest first
				return true;
			}
		});
		for (int i = MinerState.BASE_SLOTS; i < MinerState.FUEL_SLOT; i++) {
			int k = i - MinerState.BASE_SLOTS;
			addSlot(new Slot(cargo, i, 8 + k % 9 * 18, CHEST_ROWS_Y + k / 9 * 18) {
				@Override public boolean isEnabled() { return chested(); }
				@Override public boolean canInsert(ItemStack stack) { return chested(); }
			});
		}
		addSlot(new Slot(cargo, MinerState.FUEL_SLOT, FUEL_X, TOOL_Y) {
			@Override public boolean canInsert(ItemStack stack) { return Miner.fuelValue(stack) > 0; }
		});
		addPlayerSlots(player, 8, PLAYER_Y);
		addProperties(numbers);
	}

	/** A view straight onto the turtle's items, so the screen follows the quarry as it fills up. */
	private static Inventory live(MinerState s) {
		return new SimpleInventory(MinerState.SLOTS) {
			@Override public ItemStack getStack(int i) { return s.items.get(i); }
			@Override public void setStack(int i, ItemStack stack) { s.items.set(i, stack); }
			@Override public ItemStack removeStack(int i, int n) { return s.items.get(i).split(n); }
			@Override public ItemStack removeStack(int i) { return s.items.set(i, ItemStack.EMPTY); }
			@Override public boolean isEmpty() { return s.items.stream().allMatch(ItemStack::isEmpty); }
		};
	}

	private static PropertyDelegate numbers(TurtleEntity t, MinerState s) {
		return new PropertyDelegate() {
			@Override public int get(int i) {
				boolean tunnel = s.task() == MinerTask.TUNNEL;
				return switch (i) {
					case 0 -> tunnel ? s.tunnelWidth : s.width;
					case 1 -> tunnel ? s.tunnelHeight : s.length;
					case 2 -> tunnel ? s.tunnelLength : s.depth;
					case RUNNING -> s.phase != MinerState.IDLE ? 1 : 0;
					case STATUS -> s.status;
					case HEADING -> s.heading;
					case TASK -> s.task;
					case ON -> s.on ? 1 : 0;
					case RELATIVE -> s.relative ? 1 : 0;
					case FUEL -> Math.min(Short.MAX_VALUE, s.fuel);
					case FUEL_MAX -> Math.min(Short.MAX_VALUE, Math.max(s.burnMax, s.fuel));
					default -> Miner.distanceLeft(t, s);
				};
			}
			@Override public void set(int i, int value) {}
			@Override public int size() { return COUNT; }
		};
	}

	public boolean chested() { return slots.get(MinerState.CHEST_SLOT).hasStack(); }

	public int number(int i) { return numbers.get(i); }

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (turtle != null) Miner.press(turtle, id);
		return true;
	}

	@Override
	public boolean canUse(PlayerEntity player) {
		// generous range: the turtle drives away while the screen is open
		return turtle == null || turtle.isAlive() && player.squaredDistanceTo(turtle) < 48 * 48;
	}

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack(), copy = stack.copy();
		if (index < MinerState.SLOTS) {
			if (!insertItem(stack, MinerState.SLOTS, slots.size(), true)) return ItemStack.EMPTY;
		} else if (Miner.fuelValue(stack) > 0) { // kelp goes in the fuel slot, not the cargo
			if (!insertItem(stack, MinerState.FUEL_SLOT, MinerState.FUEL_SLOT + 1, false)) return ItemStack.EMPTY;
		} else if (!insertItem(stack, 0, MinerState.FUEL_SLOT, false)) {
			return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
		else slot.markDirty();
		return copy;
	}

	/** The screen's Go button for the move task: where to (world coordinates, or offsets from the turtle). */
	public record Go(int syncId, int x, int y, int z, boolean relative) implements CustomPayload {
		public static final Id<Go> ID = new Id<>(Identifier.of(Cheloniculture.MOD_ID, "miner_go"));
		public static final PacketCodec<RegistryByteBuf, Go> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, Go::syncId, PacketCodecs.VAR_INT, Go::x, PacketCodecs.VAR_INT, Go::y, PacketCodecs.VAR_INT, Go::z,
			PacketCodecs.BOOLEAN, Go::relative, Go::new);

		@Override public Id<? extends CustomPayload> getId() { return ID; }

		public static void register() {
			PayloadTypeRegistry.playC2S().register(ID, CODEC);
			ServerPlayNetworking.registerGlobalReceiver(ID, (go, context) -> {
				if (context.player().currentScreenHandler instanceof MinerScreenHandler h && h.syncId == go.syncId() && h.turtle != null && h.canUse(context.player())) {
					Miner.go(h.turtle, go.x(), go.y(), go.z(), go.relative());
				}
			});
		}
	}
}
