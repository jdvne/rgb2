package org.devines.tryitout;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Try It Out: interactive tutorials that other mods provide through the {@code "tryitout"} entrypoint
 * ({@link TutorialProvider}).
 *
 * <pre>
 * Tutorial.builder(Identifier.of("mymod", "widgets"))
 *     .icon(() -> MyItems.WIDGET)
 *     .scene("build", s -> { s.set(0, 0, 0, MyBlocks.WIDGET); s.give(MyItems.WRENCH, 1); })
 *     .action("skip", s -> s.blockEntity(0, 0, 0, WidgetBlockEntity.class).finish())
 *     .text("why")
 *     .register();
 * </pre>
 * That goes in your {@link TutorialProvider#registerTutorials()}, which runs on both sides (the client lists tutorials,
 * the server runs them). Text lives in your lang file; see {@link Tutorial}. Players open the menu with H (rebindable) or {@code /tryitout}; J runs the next step.
 */
public class TryItOut implements ModInitializer {
	public static final String MOD_ID = "tryitout";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static final Map<Identifier, Tutorial> TUTORIALS = new LinkedHashMap<>();

	/** Return point + stored inventory + active tutorial while a player is using the sandbox. */
	public static final AttachmentType<NbtCompound> SESSION = AttachmentRegistry.create(id("session"), b -> b
		.persistent(NbtCompound.CODEC)
		.copyOnDeath());

	public static Identifier id(String path) { return Identifier.of(MOD_ID, path); }

	// ---- registry ----------------------------------------------------------------------------------------------------

	public static synchronized Tutorial register(Tutorial t) {
		if (TUTORIALS.putIfAbsent(t.id(), t) != null) throw new IllegalArgumentException("Tutorial registered twice: " + t.id());
		return t;
	}

	private static boolean providersLoaded;

	/**
	 * Calls every enabled mod's {@code "tryitout"} entrypoint, once. Done on first use rather than in {@link #onInitialize}
	 * so the providers run after every mod's own initializer, whatever order Fabric runs those in.
	 */
	private static synchronized void loadProviders() {
		if (providersLoaded || !PackCore.isEnabled(MOD_ID)) return;
		providersLoaded = true;
		for (EntrypointContainer<TutorialProvider> c : FabricLoader.getInstance().getEntrypointContainers(MOD_ID, TutorialProvider.class)) {
			String mod = c.getProvider().getMetadata().getId();
			if (!PackCore.isEnabled(mod)) continue;
			c.getEntrypoint().registerTutorials();
		}
		LOGGER.info("Try It Out: {} tutorials", TUTORIALS.size());
	}

	public static synchronized Tutorial get(Identifier id) {
		loadProviders();
		Tutorial t = TUTORIALS.get(id);
		return t != null && t.available() ? t : null;
	}

	/** Every available tutorial, grouped by the mods it covers, then by order and id. */
	public static synchronized List<Tutorial> all() {
		loadProviders();
		List<Tutorial> list = new ArrayList<>(TUTORIALS.values().stream().filter(Tutorial::available).toList());
		list.sort(Comparator.<Tutorial, String>comparing(t -> String.join("+", t.mods())).thenComparingInt(Tutorial::order).thenComparing(t -> t.id().toString()));
		return list;
	}

	public static Collection<Identifier> ids() { return all().stream().map(Tutorial::id).toList(); }

	// ---- network -----------------------------------------------------------------------------------------------------

	/** Client asks to run a step. */
	public record RunPayload(Identifier tutorial, int step) implements CustomPayload {
		public static final Id<RunPayload> ID = new Id<>(id("run"));
		public static final PacketCodec<RegistryByteBuf, RunPayload> CODEC = PacketCodec.tuple(
			Identifier.PACKET_CODEC, RunPayload::tutorial, PacketCodecs.VAR_INT, RunPayload::step, RunPayload::new);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** Client asks to leave the sandbox. */
	public record LeavePayload() implements CustomPayload {
		public static final Id<LeavePayload> ID = new Id<>(id("leave"));
		public static final PacketCodec<RegistryByteBuf, LeavePayload> CODEC = PacketCodec.unit(new LeavePayload());
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** Server tells the client which step just ran (step -1: no tutorial active), for the on-screen guide. */
	public record ProgressPayload(Identifier tutorial, int step) implements CustomPayload {
		public static final Id<ProgressPayload> ID = new Id<>(id("progress"));
		public static final PacketCodec<RegistryByteBuf, ProgressPayload> CODEC = PacketCodec.tuple(
			Identifier.PACKET_CODEC, ProgressPayload::tutorial, PacketCodecs.VAR_INT, ProgressPayload::step, ProgressPayload::new);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	// ---- running steps -----------------------------------------------------------------------------------------------

	/** Ticks between two builds or actions by one player: a scene wipes and rebuilds a big box, some actions fast-forward minutes. */
	private static final int COOLDOWN = 40;
	private static final Map<java.util.UUID, Long> LAST_RUN = new java.util.concurrent.ConcurrentHashMap<>();

	/** Run one step for a player. Feedback goes to their chat; returns false if it was refused or failed. */
	public static boolean run(ServerPlayerEntity p, Identifier id, int index) {
		Tutorial t = get(id);
		if (t == null || index < 0 || index >= t.steps().size()) { fail(p, Text.translatable("tryitout.msg.unknown", id.toString())); return false; }
		String unsafe = Sandbox.unsafe(p);
		if (unsafe != null) { fail(p, Text.translatable("tryitout.msg.unsafe." + unsafe)); return false; }
		long now = p.getServer().getTicks();
		Long last = LAST_RUN.get(p.getUuid());
		if (t.steps().get(index).kind() != Tutorial.Kind.TEXT && last != null && now - last < COOLDOWN && now >= last) {
			fail(p, Text.translatable("tryitout.msg.cooldown"));
			return false;
		}
		ServerWorld sb = Sandbox.world(p.getServer());
		if (sb == null) { fail(p, Text.translatable("tryitout.msg.no_sandbox")); return false; }
		Tutorial.Step step = t.steps().get(index);
		net.minecraft.util.math.BlockPos origin = Sandbox.plotOrigin(p);

		switch (step.kind()) {
			case TEXT -> { return true; }
			case ACTION -> {
				if (!Sandbox.isIn(p) || !id.equals(Sandbox.activeTutorial(p))) { fail(p, Text.translatable("tryitout.msg.scene_first", t.title())); return false; }
				LAST_RUN.put(p.getUuid(), now);
				Scene s = new Scene(sb, p, origin);
				if (!safely(p, t, step, s)) return false;
			}
			case SCENE -> {
				LAST_RUN.put(p.getUuid(), now);
				Sandbox.enter(p);
				Sandbox.play(p, step.survival());
				p.getInventory().clear();
				Sandbox.clear(sb, origin);
				Scene s = new Scene(sb, p, origin);
				boolean ok = safely(p, t, step, s);
				p.teleport(sb, s.standAt.x, s.standAt.y, s.standAt.z, Set.of(), s.yaw, s.pitch, true);
				p.setVelocity(0, 0, 0);
				p.getAbilities().flying = false;
				p.sendAbilitiesUpdate();
				Sandbox.setActive(p, id);
				if (!ok) return false;
			}
		}
		p.sendMessage(Text.literal("» ").formatted(Formatting.GOLD).append(t.title().copy().formatted(Formatting.GOLD, Formatting.BOLD))
			.append(Text.literal(": ").formatted(Formatting.GOLD)).append(t.stepTitle(index).copy().formatted(Formatting.YELLOW)), false);
		ServerPlayNetworking.send(p, new ProgressPayload(id, index));
		return true;
	}

	private static boolean safely(ServerPlayerEntity p, Tutorial t, Tutorial.Step step, Scene s) {
		try {
			step.run().accept(s);
			return true;
		} catch (RuntimeException e) {
			LOGGER.error("Tutorial {} step {} failed", t.id(), step.id(), e);
			fail(p, Text.translatable("tryitout.msg.crashed", e.toString()));
			return false;
		}
	}

	private static void fail(ServerPlayerEntity p, Text why) { p.sendMessage(why.copy().formatted(Formatting.RED), false); }

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		PayloadTypeRegistry.playC2S().register(RunPayload.ID, RunPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(LeavePayload.ID, LeavePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(ProgressPayload.ID, ProgressPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RunPayload.ID, (payload, ctx) -> run(ctx.player(), payload.tutorial(), payload.step()));
		ServerPlayNetworking.registerGlobalReceiver(LeavePayload.ID, (payload, ctx) -> Sandbox.leave(ctx.player()));

		// Nothing leaves the sandbox: an item, turtle or minecart pushed through a portal is gone on the other side.
		ServerEntityWorldChangeEvents.AFTER_ENTITY_CHANGE_WORLD.register((original, moved, from, to) -> {
			if (from.getRegistryKey() == Sandbox.WORLD && to.getRegistryKey() != Sandbox.WORLD) moved.discard();
		});
		// Any other way out of the sandbox (a portal, /tp, dying) still puts everything back.
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> {
			if (from.getRegistryKey() == Sandbox.WORLD && to.getRegistryKey() != Sandbox.WORLD) Sandbox.restore(player);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((old, now, alive) -> {
			if (!Sandbox.isIn(now)) Sandbox.restore(now);
		});
		CommandRegistrationCallback.EVENT.register((d, access, env) -> TryItOutCommand.register(d));
		ServerLifecycleEvents.SERVER_STARTING.register(server -> loadProviders());
		LOGGER.info("Try It Out loaded");
	}
}
