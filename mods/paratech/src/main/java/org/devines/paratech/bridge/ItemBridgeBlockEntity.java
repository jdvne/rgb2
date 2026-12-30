package org.devines.paratech.bridge;

import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Rf;

/**
 * Sends what is in its input slots to the output slots of the bridge it is linked to, and pays for it. Both ends can send.
 *
 * <p>Power goes in and never comes out: it is a sink, so nothing takes from it but its partner. The sender pays from its own bank
 * first, and what that lacks comes straight out of the partner's, for items that were really sent. No power ever moves from one
 * bank to the other, so none can be made, lost or passed back and forth.
 */
public class ItemBridgeBlockEntity extends BridgeBlockEntity {
	/** Input slots first, then as many output slots. */
	public static final int INPUTS = 9, SLOTS = 18;
	private int age;
	private Status status = Status.READY;

	public ItemBridgeBlockEntity(BlockPos pos, BlockState state) { super(ModBlocks.ITEM_BRIDGE_BE, pos, state, SLOTS, Rf.ITEM_BRIDGE_MAX, BridgeKind.ITEM); }

	@Override
	public void serverTick(ServerWorld world) {
		if (++age % Rf.ITEM_BRIDGE_INTERVAL != 0) return;
		Bridges.of(world).known(pos, kind);
		if (!(partner(world) instanceof ItemBridgeBlockEntity to)) { status = Status.READY; return; }
		int cost = BridgeKind.itemCost(BridgeKind.distance(pos, to.pos)), left = Rf.ITEM_BRIDGE_ITEMS;
		boolean any = false;
		for (int i = 0; i < INPUTS && left > 0; i++) {
			ItemStack stack = items.get(i);
			if (stack.isEmpty()) continue;
			any = true;
			int sent = to.take(stack, Math.min(Math.min(left, stack.getCount()), (energy + to.energy) / cost));
			if (sent == 0) continue;
			left -= sent;
			stack.decrement(sent);
			int price = sent * cost, own = Math.min(energy, price);
			setEnergy(energy - own);
			to.setEnergy(to.energy - (price - own));
			markDirty();
		}
		status = left < Rf.ITEM_BRIDGE_ITEMS ? Status.WORKING : !any ? Status.READY : energy + to.energy < cost ? Status.POWER : Status.FULL;
	}

	/** Put up to {@code most} of these in the output slots; returns how many fit. The stack itself is left alone. */
	private int take(ItemStack stack, int most) {
		int taken = 0;
		for (boolean empty : new boolean[]{false, true}) for (int i = INPUTS; i < SLOTS && taken < most; i++) {
			ItemStack there = items.get(i);
			if (there.isEmpty() != empty || !empty && !ItemStack.areItemsAndComponentsEqual(there, stack)) continue;
			int n = Math.min(most - taken, getMaxCount(stack) - there.getCount());
			if (n <= 0) continue;
			if (empty) items.set(i, stack.copyWithCount(n)); else there.increment(n);
			taken += n;
		}
		if (taken > 0) markDirty();
		return taken;
	}

	@Override protected Status working() { return status; }
	@Override public boolean isValid(int slot, ItemStack stack) { return slot < INPUTS; }
	@Override public boolean canExtract(int slot, ItemStack stack, Direction dir) { return slot >= INPUTS; }
}
