package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.ModScreens;
import org.devines.paratech.bridge.BridgeBlockEntity;
import org.devines.paratech.bridge.BridgeKind;
import org.devines.paratech.bridge.ItemBridgeBlockEntity;

/** Both bridges; the power one has no slots. Numbers: 0 energy, 1 the {@link BridgeBlockEntity.Status}, 2 to 4 where the other end is, 5 how far. */
public class BridgeScreenHandler extends ParaScreenHandler {
	/** The item bridge's two grids: what it sends, and what has come. */
	public static final int IN_X = 32, OUT_X = 112, GRID_Y = 29;
	public final BridgeKind kind;

	public BridgeScreenHandler(int syncId, PlayerInventory player, BridgeKind kind) {
		this(syncId, player, kind, new SimpleInventory(kind == BridgeKind.ITEM ? ItemBridgeBlockEntity.SLOTS : 0) {
			@Override public boolean isValid(int slot, ItemStack stack) { return slot < ItemBridgeBlockEntity.INPUTS; }
		}, numbers(6));
	}

	public BridgeScreenHandler(int syncId, PlayerInventory player, BridgeBlockEntity bridge) { this(syncId, player, bridge.kind, bridge, bridge.gui); }

	private BridgeScreenHandler(int syncId, PlayerInventory player, BridgeKind kind, Inventory machine, PropertyDelegate data) {
		super(kind == BridgeKind.ITEM ? ModScreens.ITEM_BRIDGE : ModScreens.POWER_BRIDGE, syncId, player, machine, data, 176, kind == BridgeKind.ITEM ? 214 : 166);
		this.kind = kind;
		if (kind == BridgeKind.ITEM) for (int i = 0; i < ItemBridgeBlockEntity.INPUTS; i++) machineSlot(i, IN_X + i % 3 * 18, GRID_Y + i / 3 * 18);
		if (kind == BridgeKind.ITEM) for (int i = 0; i < ItemBridgeBlockEntity.INPUTS; i++) outputSlot(ItemBridgeBlockEntity.INPUTS + i, OUT_X + i % 3 * 18, GRID_Y + i / 3 * 18);
		playerSlots(player);
	}

	public BridgeBlockEntity.Status status() { return BridgeBlockEntity.Status.values()[Math.floorMod(get(1), BridgeBlockEntity.Status.values().length)]; }
	public BlockPos linkedTo() { return new BlockPos(get(2), get(3), get(4)); }
	public int distance() { return get(5); }
}
