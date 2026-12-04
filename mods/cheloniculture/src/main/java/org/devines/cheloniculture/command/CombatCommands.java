package org.devines.cheloniculture.command;

import com.mojang.brigadier.context.CommandContext;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * {@code /cheloniculture spawn <type> plain|tamed}: an adult with middling genes and no slot genes (so no Passive or
 * Safe gene spoils a combat test), optionally already tamed by whoever ran it.
 */
final class CombatCommands {
	static int spawnPlain(CommandContext<ServerCommandSource> c, String typeId, boolean tamed) {
		ServerCommandSource src = c.getSource();
		if (!TurtleTypes.exists(typeId)) { src.sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		ServerPlayerEntity player = src.getPlayer();
		if (tamed && player == null) { src.sendError(Text.literal("Only a player can own a turtle")); return 0; }
		TurtleEntity t = ChelonicultureCommand.spawnTurtle(src.getWorld(), src.getPosition(), TurtleTypes.byId(typeId), false, false);
		if (t == null) return 0;
		Map<Gene, Float> v = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) v.put(g, g == Gene.ARMOR ? 0f : 5f);
		TurtleHooks.setGenome(t, Genome.of(TurtleTypes.byId(typeId), List.of(), v, true));
		t.setPersistent();
		if (tamed) Loyalty.tame(t, player.getUuid());
		src.sendFeedback(() -> Text.literal("Spawned a plain " + (tamed ? "tamed " : "") + typeId + " turtle"), true);
		return 1;
	}

	private CombatCommands() {}
}
