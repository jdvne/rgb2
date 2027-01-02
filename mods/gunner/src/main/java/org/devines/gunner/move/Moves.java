package org.devines.gunner.move;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.PlayerInput;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModData;
import org.devines.gunner.Tuning;
import org.jetbrains.annotations.Nullable;

/**
 * Crawling, sliding and leaning as both sides know them. A player's own game decides and moves ({@link Motion}); the server hears of a posture, checks that it can be and gives
 * the player its box, and works a lean out itself from the keys it is told of anyway. Others get both by attachments that are never sent back to the player themselves.
 * Nothing here moves the server's copy of a player.
 */
public final class Moves {
	static final AttachmentType<State> STATE = AttachmentRegistry.create(Gunner.id("moves"));
	/** Water deeper than this is swum in, not crawled through. */
	private static final double DEEP = 0.4;

	/** What is smoothed from tick to tick, on each side for itself. */
	static final class State {
		float out, lastOut, slid, lastSlid;
		/** The server's: ticks since the player last sprinted, and since a slide began. */
		int sinceSprint = 1000, sinceSlide = 1000;
	}

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(world -> { for (ServerPlayerEntity p : world.getPlayers()) serverTick(p); });
	}

	@Nullable public static Posture posture(PlayerEntity player) { return player.getAttached(ModData.POSTURE); }

	static void set(PlayerEntity player, @Nullable Posture posture) { if (posture(player) != posture) player.setAttached(ModData.POSTURE, posture); }

	static void setLean(PlayerEntity player, int side) { if (player.getAttachedOrElse(ModData.LEAN, 0) != side) player.setAttached(ModData.LEAN, side == 0 ? null : (Integer) side); }

	/** Whether this player could be lying low at all. */
	public static boolean can(PlayerEntity p) {
		return p.isAlive() && !p.isSpectator() && !p.hasVehicle() && !p.isGliding() && !p.isSleeping() && !p.isSwimming() && !p.isUsingRiptide() && !p.getAbilities().flying
			&& p.getFluidHeight(FluidTags.WATER) <= DEEP && p.getFluidHeight(FluidTags.LAVA) <= DEEP;
	}

	/** Whether there is room for that pose here. */
	public static boolean fits(PlayerEntity p, EntityPose pose) { return p.getWorld().isSpaceEmpty(p, p.getDimensions(pose).getBoxAt(p.getPos()).contract(1.0E-7)); }

	/** On the ground and low, by the key or for want of room, which steadies a gun. */
	public static boolean isProne(PlayerEntity p) { return p.isCrawling() && posture(p) != Posture.SLIDING; }

	/** How far into the look of a slide, 0 to 1. */
	public static float slid(PlayerEntity p, float delta) {
		State s = p.getAttached(STATE);
		return s == null ? 0 : s.lastSlid + (s.slid - s.lastSlid) * delta;
	}

	/** A player's game says it has gone down, or got up. A slide needs a sprint before it and time since the last. */
	public static void request(ServerPlayerEntity player, @Nullable Posture posture) {
		State s = player.getAttachedOrCreate(STATE, State::new);
		if (posture != null && !can(player)) return;
		if (posture == Posture.SLIDING) {
			if (!player.isSprinting() && s.sinceSprint > 5 || s.sinceSlide < Tuning.SLIDE_TICKS) return;
			s.sinceSlide = 0;
			player.getServerWorld().playSound(player, player.getX(), player.getY(), player.getZ(), player.getSteppingBlockState().getSoundGroup().getFallSound(), SoundCategory.PLAYERS, 0.7f, 0.8f);
		}
		set(player, posture);
	}

	/** The server's part, once a tick. */
	public static void serverTick(ServerPlayerEntity player) {
		PlayerInput keys = player.getPlayerInput();
		setLean(player, Lean.side(player, keys.left(), keys.right(), player.hasAttached(ModData.SCOPED)));
		Posture posture = posture(player);
		State s = player.getAttachedOrCreate(STATE, State::new);
		s.sinceSprint = player.isSprinting() ? 0 : s.sinceSprint + 1;
		s.sinceSlide++;
		if (posture != null && (!can(player) || posture == Posture.SLIDING && s.sinceSlide > Tuning.SLIDE_TICKS + 20)) set(player, null);
		tick(player);
	}

	/** Every player, on both sides, once a tick. */
	public static void tick(PlayerEntity player) {
		int side = player.getAttachedOrElse(ModData.LEAN, 0);
		boolean sliding = posture(player) == Posture.SLIDING;
		if (side == 0 && !sliding && !player.hasAttached(STATE)) return;
		State s = player.getAttachedOrCreate(STATE, State::new);
		s.lastOut = s.out;
		s.out = Lean.step(s.out, side);
		s.lastSlid = s.slid;
		s.slid = Math.clamp(s.slid + (sliding ? 1 : -1) / 4f, 0, 1);
	}

	private Moves() {}
}
