package org.devines.cheloniculture.automation;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import org.devines.cheloniculture.climate.Climate;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.item.TurtleCarrierItem;

import java.util.function.IntUnaryOperator;

/**
 * Container behind the tank, nursery and tide gate GUIs. The client gets the machine's position and reads the stored
 * turtles from its synced block entity; changing numbers come through the property delegate.
 */
public class MachineScreenHandler extends ScreenHandler {
	/** Where the machine's slots sit, how big the GUI is, and what each slot takes. */
	public record Layout(int width, int height, int[][] slots, int properties) {
		public int inventoryX() { return (width - 162) / 2 + 1; }
		public int inventoryY() { return height - 82; }
	}

	public static final Layout TANK = new Layout(236, 238, new int[][] {{14, 127}, {34, 127}}, 3);
	public static final Layout NURSERY = new Layout(236, 236, nurserySlots(), 9);
	public static final Layout CLIMATE_NURSERY = new Layout(236, 262, climateNurserySlots(), 9);

	public static Layout nursery(BlockState state) {
		return state.getBlock() instanceof NurseryBlock && state.get(Climate.CLIMATE) ? CLIMATE_NURSERY : NURSERY;
	}

	private static int[][] climateNurserySlots() {
		int[][] out = java.util.Arrays.copyOf(nurserySlots(), NurseryBlockEntity.SIZE);
		out[NurseryBlockEntity.SLOT_BIOME] = new int[] {12, 156};
		out[NurseryBlockEntity.SLOT_LAMP] = new int[] {124, 156};
		return out;
	}

	public static final Layout GATE = new Layout(196, 214, new int[][] {{22, 66}, {138, 66}, {22, 96}}, 3);
	/** Button id: take the tide gate's stored XP. */
	public static final int BUTTON_XP = 0;

	private static int[][] row(int x, int y, int n) {
		int[][] out = new int[n][];
		for (int i = 0; i < n; i++) out[i] = new int[] {x + i * 18, y};
		return out;
	}

	private static int[][] nurserySlots() {
		int[][] out = java.util.Arrays.copyOf(row(38, 122, 9), 10);
		out[9] = new int[] {12, 122}; // seagrass
		return out;
	}

	/** Button ids from {@code PAIR_BASE}: base + first * 64 + second turtle of a tank. */
	public static final int PAIR_BASE = 100;

	public static int pairButton(int a, int b) { return PAIR_BASE + a * 64 + b; }

	public final Layout layout;
	public final BlockPos pos;
	public final Inventory inventory;
	public final PropertyDelegate data;

	/** Client side. */
	public MachineScreenHandler(ScreenHandlerType<?> type, int syncId, PlayerInventory player, Layout layout, BlockPos pos) {
		this(type, syncId, player, layout, pos, new SimpleInventory(layout.slots().length), new ArrayPropertyDelegate(layout.properties()));
	}

	public MachineScreenHandler(ScreenHandlerType<?> type, int syncId, PlayerInventory player, Layout layout, BlockPos pos, Inventory inventory, PropertyDelegate data) {
		super(type, syncId);
		this.layout = layout;
		this.pos = pos;
		this.inventory = inventory;
		this.data = data;
		for (int i = 0; i < layout.slots().length; i++) addSlot(new MachineSlot(i, layout.slots()[i][0], layout.slots()[i][1]));
		addPlayerSlots(player, layout.inventoryX(), layout.inventoryY());
		addProperties(data);
	}

	static PropertyDelegate properties(int size, IntUnaryOperator get) {
		return new PropertyDelegate() {
			@Override public int get(int index) { return get.applyAsInt(index); }
			@Override public void set(int index, int value) {}
			@Override public int size() { return size; }
		};
	}

	static void open(PlayerEntity player, MachineBlockEntity machine, ScreenHandlerType<MachineScreenHandler> type, PropertyDelegate data, Text title) {
		Layout layout = machine instanceof TankBlockEntity ? TANK : machine instanceof NurseryBlockEntity ? nursery(machine.getWorld().getBlockState(machine.getPos())) : GATE;
		machine.sync();
		player.openHandledScreen(new ExtendedScreenHandlerFactory<BlockPos>() {
			@Override public BlockPos getScreenOpeningData(ServerPlayerEntity p) { return machine.getPos(); }
			@Override public Text getDisplayName() { return title; }
			@Override public ScreenHandler createMenu(int id, PlayerInventory inv, PlayerEntity p) {
				return new MachineScreenHandler(type, id, inv, layout, machine.getPos(), machine, data);
			}
		});
	}

	/** Takes what the machine would take (same rule on both sides), and pays out XP like a furnace. */
	private final class MachineSlot extends Slot {
		MachineSlot(int index, int x, int y) { super(MachineScreenHandler.this.inventory, index, x, y); }

		@Override
		public boolean canInsert(ItemStack stack) {
			if (layout == TANK) return TankBlockEntity.accepts(getIndex(), stack);
			if (layout == NURSERY || layout == CLIMATE_NURSERY) return switch (getIndex()) {
				case NurseryBlockEntity.SLOT_FOOD -> stack.isOf(Items.SEAGRASS);
				case NurseryBlockEntity.SLOT_BIOME -> Climate.isSample(stack);
				case NurseryBlockEntity.SLOT_LAMP -> Climate.isDye(stack);
				default -> false;
			};
			if (layout != GATE || getIndex() != TideGateBlockEntity.SLOT_INPUT) return false;
			StoredTurtle t = TurtleCarrierItem.turtle(stack);
			return t != null && !t.baby() && !t.tagged();
		}

		@Override
		public void onTakeItem(PlayerEntity player, ItemStack stack) {
			if (layout == GATE && getIndex() == TideGateBlockEntity.SLOT_PEARLS) payXp(player);
			super.onTakeItem(player, stack);
		}
	}

	private void payXp(PlayerEntity player) {
		if (inventory instanceof TideGateBlockEntity gate && player.getWorld() instanceof ServerWorld w) gate.payXp(w, player.getPos());
	}

	@Override
	public boolean onButtonClick(PlayerEntity player, int id) {
		if (layout == TANK && id >= PAIR_BASE && inventory instanceof TankBlockEntity tank) {
			tank.match((id - PAIR_BASE) / 64, (id - PAIR_BASE) % 64);
			return true;
		}
		if (layout != GATE || id != BUTTON_XP) return false;
		payXp(player);
		return true;
	}

	@Override
	public boolean canUse(PlayerEntity player) { return inventory.canPlayerUse(player); }

	@Override
	public ItemStack quickMove(PlayerEntity player, int index) {
		Slot slot = slots.get(index);
		if (!slot.hasStack()) return ItemStack.EMPTY;
		ItemStack stack = slot.getStack();
		ItemStack before = stack.copy();
		int machine = layout.slots().length, end = slots.size();
		if (index < machine) {
			if (!insertItem(stack, machine, end, true)) return ItemStack.EMPTY;
		} else {
			boolean moved = false;
			for (int i = 0; i < machine && !moved; i++) if (slots.get(i).canInsert(stack)) moved = insertItem(stack, i, i + 1, false);
			if (!moved && !(index < machine + 27 ? insertItem(stack, machine + 27, end, false) : insertItem(stack, machine, machine + 27, false))) return ItemStack.EMPTY;
		}
		if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY); else slot.markDirty();
		if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;
		slot.onTakeItem(player, stack);
		return before;
	}
}
