package org.devines.playtest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;

/** Client-side auto-checks for the current list's pending items (signals are handled in {@link Playtest#onSignal}). */
public final class AutoChecks {
	public static void tick(MinecraftClient client) {
		Checklist list = Playtest.current();
		if (list == null || client.player == null || client.world == null) return;
		boolean changed = false;
		for (Checklist.Item it : list.items()) {
			if (it.auto() == null || Playtest.RESULTS.state(list.id(), it.id()) != Results.State.PENDING) continue;
			if (check(client, it.auto())) { Playtest.autoPass(list, it); changed = true; }
		}
		if (changed) { Playtest.advanceToPending(false); Playtest.RESULTS.save(); }
	}

	private static boolean check(MinecraftClient client, Checklist.Auto a) {
		switch (a.type()) {
			case "inventory_has": {
				int total = 0;
				var inv = client.player.getInventory();
				for (int i = 0; i < inv.size(); i++) {
					ItemStack s = inv.getStack(i);
					if (!s.isEmpty() && Registries.ITEM.getId(s.getItem()).toString().equals(a.value())) total += s.getCount();
				}
				return total >= a.count();
			}
			case "block_near": {
				BlockPos c = client.player.getBlockPos();
				int r = a.radius();
				for (BlockPos p : BlockPos.iterate(c.add(-r, -r, -r), c.add(r, r, r))) {
					if (Registries.BLOCK.getId(client.world.getBlockState(p).getBlock()).toString().equals(a.value())) return true;
				}
				return false;
			}
			default:
				return false;
		}
	}

	private AutoChecks() {}
}
