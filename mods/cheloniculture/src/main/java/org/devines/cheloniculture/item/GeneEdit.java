package org.devines.cheloniculture.item;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;

import java.util.LinkedHashMap;
import java.util.Map;

/** The Gene Editor's one packet: "give this turtle these gene values and slot genes". Only creative ops get it applied. */
public final class GeneEdit {
	public record Payload(int entityId, Genome genome) implements CustomPayload {
		public static final Id<Payload> ID = new Id<>(Identifier.of(Cheloniculture.MOD_ID, "gene_edit"));
		public static final PacketCodec<io.netty.buffer.ByteBuf, Payload> CODEC = PacketCodec.tuple(
			PacketCodecs.VAR_INT, Payload::entityId, PacketCodecs.codec(Genome.CODEC), Payload::genome, Payload::new);

		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** How far away the edited turtle may be (the screen closes long before this). */
	static final double REACH = 32;

	public static void register() {
		PayloadTypeRegistry.playC2S().register(Payload.ID, Payload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Payload.ID, (payload, context) -> {
			ServerPlayerEntity player = context.player();
			if (!allowed(player)) return;
			if (player.getServerWorld().getEntityById(payload.entityId()) instanceof TurtleEntity t && t.isAlive()
					&& player.squaredDistanceTo(t) <= REACH * REACH) set(t, payload.genome());
		});
	}

	/** Creative mode and op (permission level 2, i.e. cheats on in single player). */
	public static boolean allowed(ServerPlayerEntity player) { return player.isInCreativeMode() && player.hasPermissionLevel(2); }

	/**
	 * Apply an edit: gene values (kept within 0..10; the type's limits still apply on top, as for any turtle) and slot genes
	 * (unknown ones dropped, at most five). The type and the bred flag stay as they were.
	 */
	public static Genome set(TurtleEntity t, Genome edited) {
		Genome now = TurtleHooks.ensureGenome(t);
		Map<String, Float> values = new LinkedHashMap<>();
		for (Gene g : Gene.values()) {
			float v = edited.base(g);
			values.put(g.id(), Float.isFinite(v) ? Genome.clamp(v, 0, Gene.MAX_LEVEL) : now.base(g));
		}
		Genome out = new Genome(now.type(), edited.traits(), Map.copyOf(values), now.bred());
		TurtleHooks.setGenome(t, out);
		return out;
	}

	private GeneEdit() {}
}
