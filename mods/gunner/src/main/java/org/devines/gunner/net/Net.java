package org.devines.gunner.net;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gunner;
import org.devines.gunner.item.SatchelItem;
import org.devines.gunner.move.Moves;
import org.devines.gunner.move.Posture;
import org.devines.gunner.shoot.Trigger;

import java.util.List;
import java.util.Optional;

/** What clients and the server tell each other. A client only says which keys are down, and when it goes down to crawl or slide: the aim is where the server knows the player to look. */
public final class Net {
	public enum Key {
		FIRE, RELOAD, SCOPE, UNSCOPE;
		static final PacketCodec<RegistryByteBuf, Key> CODEC = PacketCodecs.BYTE.xmap(b -> values()[Math.floorMod(b, values().length)], k -> (byte) k.ordinal()).cast();
	}

	public record Press(Key key) implements CustomPayload {
		public static final Id<Press> ID = new Id<>(Gunner.id("press"));
		static final PacketCodec<RegistryByteBuf, Press> CODEC = Key.CODEC.xmap(Press::new, Press::key);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** Where a bullet stopped. */
	public record End(Vec3d at, boolean block) {
		static final PacketCodec<RegistryByteBuf, End> CODEC = PacketCodec.tuple(Vec3d.PACKET_CODEC, End::at, PacketCodecs.BOOLEAN, End::block, End::new);
	}

	/** Somebody fired, for whoever is near enough to see it, the shooter too. */
	public record Shot(int shooter, boolean leftHand, boolean silenced, Vec3d from, List<End> ends) implements CustomPayload {
		public static final Id<Shot> ID = new Id<>(Gunner.id("shot"));
		static final PacketCodec<RegistryByteBuf, Shot> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, Shot::shooter, PacketCodecs.BOOLEAN, Shot::leftHand, PacketCodecs.BOOLEAN, Shot::silenced,
			Vec3d.PACKET_CODEC, Shot::from, End.CODEC.collect(PacketCodecs.toList(64)), Shot::ends, Shot::new);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** To the shooter: what the shot did. */
	public record Hit(float damage, boolean headshot, boolean killed) implements CustomPayload {
		public static final Id<Hit> ID = new Id<>(Gunner.id("hit"));
		static final PacketCodec<RegistryByteBuf, Hit> CODEC = PacketCodec.tuple(PacketCodecs.FLOAT, Hit::damage, PacketCodecs.BOOLEAN, Hit::headshot, PacketCodecs.BOOLEAN, Hit::killed, Hit::new);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** To the shooter: Heavy Recoil's push, which their own game has to carry out. */
	public record Push(Vec3d by) implements CustomPayload {
		public static final Id<Push> ID = new Id<>(Gunner.id("push"));
		static final PacketCodec<RegistryByteBuf, Push> CODEC = Vec3d.PACKET_CODEC.xmap(Push::new, Push::by).cast();
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** To the one reloading: how many ticks it takes from now; 0 if it is over. */
	public record Reload(int ticks) implements CustomPayload {
		public static final Id<Reload> ID = new Id<>(Gunner.id("reload"));
		static final PacketCodec<RegistryByteBuf, Reload> CODEC = PacketCodecs.VAR_INT.xmap(Reload::new, Reload::ticks).cast();
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** Opens the Ammunition Satchel in this slot of the player's own inventory. */
	public record OpenSatchel(int slot) implements CustomPayload {
		public static final Id<OpenSatchel> ID = new Id<>(Gunner.id("open_satchel"));
		static final PacketCodec<RegistryByteBuf, OpenSatchel> CODEC = PacketCodecs.VAR_INT.xmap(OpenSatchel::new, OpenSatchel::slot).cast();
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** The player has gone down to crawl or slide, or has got up again. */
	public record Low(Optional<Posture> posture) implements CustomPayload {
		public static final Id<Low> ID = new Id<>(Gunner.id("low"));
		static final PacketCodec<RegistryByteBuf, Low> CODEC = PacketCodecs.BYTE.xmap(
			b -> new Low(b < 0 || b >= Posture.values().length ? Optional.empty() : Optional.of(Posture.values()[b])), l -> (byte) (int) l.posture.map(Posture::ordinal).orElse(-1)).cast();
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	public static void register() {
		PayloadTypeRegistry.playC2S().register(Low.ID, Low.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Low.ID, (low, context) -> Moves.request(context.player(), low.posture().orElse(null)));
		PayloadTypeRegistry.playC2S().register(Press.ID, Press.CODEC);
		PayloadTypeRegistry.playC2S().register(OpenSatchel.ID, OpenSatchel.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(OpenSatchel.ID, (open, context) -> SatchelItem.open(context.player(), open.slot()));
		PayloadTypeRegistry.playS2C().register(Shot.ID, Shot.CODEC);
		PayloadTypeRegistry.playS2C().register(Hit.ID, Hit.CODEC);
		PayloadTypeRegistry.playS2C().register(Push.ID, Push.CODEC);
		PayloadTypeRegistry.playS2C().register(Reload.ID, Reload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Press.ID, (press, context) -> {
			switch (press.key()) {
				case FIRE -> Trigger.pull(context.player());
				case RELOAD -> Trigger.reload(context.player());
				case SCOPE -> Trigger.scope(context.player(), true);
				case UNSCOPE -> Trigger.scope(context.player(), false);
			}
		});
	}

	public static void send(ServerPlayerEntity to, CustomPayload what) { if (ServerPlayNetworking.canSend(to, what.getId())) ServerPlayNetworking.send(to, what); }

	private Net() {}
}
