package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.move.Lean;
import org.devines.gunner.move.Motion;
import org.devines.gunner.move.Moves;
import org.devines.gunner.move.Posture;
import org.devines.gunner.net.Net;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Optional;

/** The player's own keys for crawling, sliding, dashing and leaning, read with the movement keys ({@code mixin/client/MoveKeysMixin}); and what is seen of others doing it. */
public final class MoveControl {
	private static KeyBinding crawl;
	private static Motion motion = new Motion();
	/** Whose motion it is: another after a death or a portal. */
	@Nullable private static ClientPlayerEntity whose;
	@Nullable private static Posture told;
	private static boolean sprinted;

	static void register() {
		// nothing in the pack, vanilla included, is on this key
		crawl = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gunner.crawl", GLFW.GLFW_KEY_GRAVE_ACCENT, "key.categories.gunner"));
		ClientTickEvents.END_WORLD_TICK.register(world -> {
			for (PlayerEntity p : world.getPlayers()) {
				Moves.tick(p);
				if (Moves.posture(p) == Posture.SLIDING) dust(p);
			}
		});
		WorldRenderEvents.AFTER_ENTITIES.register(MoveControl::boxes);
	}

	/** The keys of this tick, after every other mod has had its say about them. */
	public static void step(Input input) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (crawl == null || player == null || player.input != input) return;
		if (player != whose) {
			whose = player;
			motion = new Motion();
			tell(null);
		}
		PlayerInput p = input.playerInput;
		boolean crawls = false, sprintToggles = client.options.getSprintToggled().getValue();
		while (crawl.wasPressed()) crawls = true;
		// where sprinting is toggled, every press counts, the one that turns it off too
		boolean sprintPress = p.sprint() != sprinted && (p.sprint() || sprintToggles);
		sprinted = p.sprint();
		motion.step(player, new Motion.Keys(p.left(), p.right(), p.jump(), p.sneak(), sprintPress, crawls, crawl.isPressed(), !MoveOptions.CRAWL_TOGGLES.getValue(), Scope.isUp() || Scope.isAimed(), MoveOptions.DASHES.getValue()));
		if (motion.noForward) input.movementForward = 0;
		if (motion.noSideways) input.movementSideways = 0;
		if (motion.noJump && p.jump()) input.playerInput = new PlayerInput(p.forward(), p.backward(), p.left(), p.right(), false, p.sneak(), p.sprint());
		Posture now = Moves.posture(player);
		if (now == told) return;
		if (now == Posture.SLIDING) player.playSound(player.getSteppingBlockState().getSoundGroup().getFallSound(), 0.7f, 0.8f);
		tell(now);
	}

	private static void tell(@Nullable Posture posture) {
		told = posture;
		if (ClientPlayNetworking.canSend(Net.Low.ID)) ClientPlayNetworking.send(new Net.Low(Optional.ofNullable(posture)));
	}

	private static void dust(PlayerEntity p) {
		BlockState state = p.getSteppingBlockState();
		if (!p.isOnGround() || state.getRenderType() == BlockRenderType.INVISIBLE) return;
		for (int i = 0; i < 2; i++) p.getWorld().addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, state), p.getParticleX(0.6), p.getY() + 0.1, p.getParticleZ(0.6), 0, 1, 0);
	}

	/** With hitboxes shown (F3 and B), where somebody who leans can be hit besides. */
	private static void boxes(WorldRenderContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!client.getEntityRenderDispatcher().shouldRenderHitboxes() || client.hasReducedDebugInfo() || context.matrixStack() == null || context.consumers() == null) return;
		Vec3d eye = context.camera().getPos();
		float delta = context.tickCounter().getTickDelta(false);
		for (PlayerEntity p : context.world().getPlayers()) {
			Vec3d lean = Lean.offset(p, delta);
			if (lean == Vec3d.ZERO || p == context.camera().getFocusedEntity() && !context.camera().isThirdPerson()) continue;
			Box box = p.getBoundingBox().offset(p.getLerpedPos(delta).subtract(p.getPos())).offset(lean).offset(eye.negate());
			VertexRendering.drawBox(context.matrixStack(), context.consumers().getBuffer(RenderLayer.getLines()), box, 1, 0.6f, 0.1f, 1);
		}
	}

	private MoveControl() {}
}
