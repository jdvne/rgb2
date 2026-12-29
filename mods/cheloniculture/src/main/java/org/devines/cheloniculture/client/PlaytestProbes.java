package org.devines.cheloniculture.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.passive.TurtleEntity;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.automation.MachineScreenHandler;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.packcore.PackCore;

/**
 * Dev-only observers: announce what the player can currently see (via PackCore.signal) so the playtest checklist can tick
 * items automatically. Costs nothing unless the playtest mod is installed (nobody listening).
 */
public final class PlaytestProbes {
	public static void register() {
		int[] n = {0};
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (!PackCore.hasSignalListeners() || mc.world == null || mc.player == null || ++n[0] % 20 != 0) return;
			for (TurtleEntity t : mc.world.getEntitiesByClass(TurtleEntity.class, mc.player.getBoundingBox().expand(32), e -> true)) {
				Genome g = TurtleHooks.genomeOf(t);
				if (g == null) continue;
				PackCore.signal("cheloniculture:type_seen:" + g.type());
				if (!g.type().equals("mining") && !g.type().equals("farmer") && Boolean.TRUE.equals(t.getAttached(ModAttachments.CHESTED))) PackCore.signal("cheloniculture:turtle_pack_seen");
				String side = t.getAttached(ModAttachments.TAG_SIDE);
				if (side != null) PackCore.signal("cheloniculture:tag_" + side);
				if (t.hasCustomName()) PackCore.signal("cheloniculture:turtle_named");
				if (g.bred() && t.isBaby()) {
					PackCore.signal("cheloniculture:bred_baby_seen");
					if (TurtleHooks.isTagged(t)) PackCore.signal("cheloniculture:tagged_baby_seen");
				}
			}
			if (mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.GenericContainerScreen chest && chest.getScreenHandler().getRows() == 6
				&& !mc.world.getEntitiesByClass(TurtleEntity.class, mc.player.getBoundingBox().expand(8),
					e -> TurtleHooks.genomeOf(e) != null && org.devines.cheloniculture.behavior.Storage.is(e)).isEmpty()) {
				PackCore.signal("cheloniculture:storage_turtle_opened");
			}
			if (mc.currentScreen instanceof IncubatorScreen incubator) {
				PackCore.signal("cheloniculture:incubator_screen");
				for (int i = 0; i < org.devines.cheloniculture.block.IncubatorBlockEntity.MAX_CLUTCHES; i++) {
					if (incubator.getScreenHandler().data.get(4 + i * 4) == org.devines.cheloniculture.block.IncubatorBlockEntity.MYSTERY) PackCore.signal("cheloniculture:mystery_clutch_screen");
				}
				if (incubator.getScreenHandler().climate) PackCore.signal("cheloniculture:climate_incubator_screen");
			}
			if (mc.currentScreen instanceof TankScreen tank && tank.getScreenHandler().slots.get(org.devines.cheloniculture.automation.TankBlockEntity.SLOT_MODIFIER).hasStack())
				PackCore.signal("cheloniculture:tank_modifier_screen");
			if (mc.currentScreen instanceof NurseryScreen nursery && nursery.getScreenHandler().layout == MachineScreenHandler.CLIMATE_NURSERY) {
				PackCore.signal("cheloniculture:climate_nursery_screen");
			}
		});
	}

	private PlaytestProbes() {}
}
