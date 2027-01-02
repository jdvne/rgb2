package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.mob.GolemGuns;
import org.devines.gunner.move.Moves;
import org.devines.gunner.net.Net;
import org.devines.gunner.shoot.Shooting;
import org.devines.gunner.shoot.Trigger;
import org.lwjgl.glfw.GLFW;

/**
 * The keys, and everything that has to feel immediate: the bang, the flash and the kick come as the key goes down, by the same rules the server will apply,
 * and not when it answers. Whether the shot hit is for the server to say.
 */
public final class GunControl {
	static final GunKey FIRE = new GunKey("fire", InputUtil.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_LEFT), SCOPE = new GunKey("scope", InputUtil.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_RIGHT),
		RELOAD = new GunKey("reload", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R);
	/** A click this many ticks before the gun is ready still fires it. */
	private static final int REMEMBER = 4;

	private static double now, nextOfPair;
	private static double[][] next = new double[2][Gun.values().length];
	private static Hand last = Hand.OFF_HAND;
	private static int clicked, askedToReload;
	private static int scopedFor, scopeAsked;
	/** The use button did something else this tick; and the press that lowered a gun is still held, and is not to do anything else. */
	private static boolean used, spent;
	private static ItemStack scopedStack = ItemStack.EMPTY;
	private static Gun held;
	static int reloadLeft, reloadTotal;
	/** The view climbs with each shot and comes half of the way back. */
	private static float climbed;
	private static int sinceShot;
	/** How far each hand is kicked back, now and a tick ago, 0 to 1. */
	private static final float[] kick = new float[2], lastKick = new float[2];

	static void register() {
		ClientPreAttackCallback.EVENT.register((client, player, clicks) -> Gun.of(player.getMainHandStack()) != null); // no digging or punching with a gun
		ClientTickEvents.END_CLIENT_TICK.register(GunControl::tick);
		ClientPlayNetworking.registerGlobalReceiver(Net.Reload.ID, (r, context) -> { reloadLeft = r.ticks(); reloadTotal = Math.max(1, r.ticks()); });
		ClientPlayNetworking.registerGlobalReceiver(Net.Push.ID, (p, context) -> {
			ClientPlayerEntity player = context.player();
			if (!player.getAbilities().flying) player.setVelocity(Shooting.pushed(player.getVelocity(), p.by()));
		});
	}

	/** How charged the next shot is, as the server will find it. */
	static float charge() { return Scope.up ? Trigger.charge(scopedFor) : 0; }

	static float kick(Hand hand, float delta) { return lastKick[hand.ordinal()] + (kick[hand.ordinal()] - lastKick[hand.ordinal()]) * delta; }

	/** Something was opened, placed, eaten or raised. */
	public static void used() { used = true; }

	private static boolean raised() { return Scope.up || Scope.aimed; }

	/** A sniper rifle's scope, or any other gun's sights; not a pair's. */
	private static boolean canRaise(ClientPlayerEntity player) { return !GunItem.isAkimbo(player.getMainHandStack(), player.getOffHandStack()); }

	/** Whether the use button is the scope's just now, and not for doors and shields: with a sniper rifle always (but to hand it to an allay), with other guns while aiming. */
	public static boolean takesUse(MinecraftClient client) {
		if (client.player == null) return false;
		Gun gun = Gun.of(client.player.getMainHandStack());
		boolean gives = client.crosshairTarget instanceof EntityHitResult hit && hit.getEntity() instanceof MobEntity mob && GolemGuns.takes(mob, client.player.getMainHandStack());
		return gun != null && (gun.scoped() && !gives || raised() || spent) && SCOPE.sharesWith(client.options.useKey);
	}

	private static void tick(MinecraftClient client) {
		ClientPlayerEntity player = client.player;
		for (int i = 0; i < 2; i++) { lastKick[i] = kick[i]; kick[i] *= 0.55f; }
		if (player == null) { Scope.up = Scope.aimed = false; reloadLeft = 0; return; }
		if (client.isPaused()) return;
		Scope.tick();
		boolean elsewhere = used && SCOPE.sharesWith(client.options.useKey);
		used = false;
		if (!SCOPE.isPressed()) spent = false;
		now++;
		sinceShot++;
		if (reloadLeft > 0) reloadLeft--;
		if (askedToReload > 0) askedToReload--;
		settle(player);

		ItemStack main = player.getMainHandStack();
		Gun gun = Gun.of(main);
		if (gun != held) { held = gun; clicked = 0; if (gun == null) reloadLeft = 0; }
		boolean able = gun != null && player.isAlive() && !player.isSpectator() && client.currentScreen == null;
		if (raised() && (!able || Scope.up != gun.scoped() || !canRaise(player) || reloadLeft > 0 || scopedStack.getItem() != main.getItem() || ++scopeAsked > 20 && !player.hasAttached(ModData.SCOPED))) scope(player, false);
		if (Scope.up && ++scopedFor == Tuning.CHARGE_DELAY + Tuning.CHARGE_TICKS) player.playSound(ModSounds.CHARGED.value(), 0.5f, 1);
		if (!able) {
			for (GunKey k : GunKey.ALL) while (k.wasPressed()) {}
			return;
		}
		while (SCOPE.wasPressed()) if (!elsewhere && canRaise(player) && reloadLeft == 0) {
			spent = SCOPE.isPressed();
			scope(player, !raised());
		}
		boolean wantsReload = false;
		while (RELOAD.wasPressed()) wantsReload = true;
		if (wantsReload) send(Net.Key.RELOAD);
		if (clicked > 0) clicked--;
		while (FIRE.wasPressed()) clicked = REMEMBER;
		if ((clicked > 0 || FIRE.isPressed()) && !player.isUsingItem()) pull(player, main, gun);
	}

	private static void scope(ClientPlayerEntity player, boolean up) {
		Gun gun = Gun.of(player.getMainHandStack());
		if (Scope.up || up && gun.scoped()) player.playSound(up ? SoundEvents.ITEM_SPYGLASS_USE : SoundEvents.ITEM_SPYGLASS_STOP_USING, 0.8f, 1);
		Scope.up = up && gun.scoped();
		Scope.aimed = up && !gun.scoped();
		scopedFor = scopeAsked = 0;
		scopedStack = player.getMainHandStack();
		send(up ? Net.Key.SCOPE : Net.Key.UNSCOPE);
	}

	/** {@code Trigger.pull}, as this side knows it. */
	private static void pull(ClientPlayerEntity player, ItemStack main, Gun gun) {
		ItemStack off = player.getOffHandStack();
		boolean akimbo = GunItem.isAkimbo(main, off);
		if (reloadLeft > 0 && !(gun.stats.oneByOne() && GunItem.rounds(main) > 0)) return;
		if (!Trigger.hasRound(player, main) && !(akimbo && Trigger.hasRound(player, off))) {
			boolean spare = Trigger.spare(player, gun) > 0 || akimbo && Trigger.spare(player, Gun.of(off)) > 0;
			if (clicked == REMEMBER && !spare) player.playSound(ModSounds.EMPTY.value(), 0.7f, 1);
			if (spare && askedToReload == 0) { send(Net.Key.RELOAD); askedToReload = 10; }
			clicked = 0;
			return;
		}
		Hand hand = ready(player, akimbo);
		if (hand == null) return;
		ItemStack stack = player.getStackInHand(hand);
		Gun fired = Gun.of(stack);
		double interval = fired.stats.interval();
		next[hand.ordinal()][fired.ordinal()] = Math.max(next[hand.ordinal()][fired.ordinal()], now - 1) + interval;
		if (akimbo) nextOfPair = Math.max(nextOfPair, now - 1) + interval / 2;
		last = hand;
		clicked = 0;
		reloadLeft = 0;
		send(Net.Key.FIRE);
		if (!GunItem.isBottomless(stack)) GunItem.setRounds(stack, GunItem.rounds(stack) - 1); // the server's count follows

		boolean silenced = GunItem.isSilenced(stack);
		player.playSound((silenced ? ModSounds.SILENCED : ModSounds.SHOT.get(fired)).value(), 1, 0.95f + player.getRandom().nextFloat() * 0.1f);
		kick[hand.ordinal()] = Math.min(1, kick[hand.ordinal()] + 0.35f + fired.stats.climb() * 0.15f);
		if (!silenced && !Scope.up) ShotView.flash(player, (player.getMainArm() == Arm.LEFT) == (hand == Hand.MAIN_HAND));
		float climb = fired.stats.climb() * (Scope.up ? 0.4f : 1) * (Moves.isProne(player) ? Tuning.PRONE_CLIMB : 1) * (0.85f + player.getRandom().nextFloat() * 0.3f);
		player.setPitch(Math.max(-90, player.getPitch() - climb));
		player.setYaw(player.getYaw() + climb * 0.5f * (player.getRandom().nextFloat() - 0.5f));
		climbed += climb * 0.5f;
		sinceShot = 0;
		scopedFor = 0;
	}

	private static Hand ready(ClientPlayerEntity player, boolean akimbo) {
		if (!akimbo) return now >= next[0][Gun.of(player.getMainHandStack()).ordinal()] && Trigger.hasRound(player, player.getMainHandStack()) ? Hand.MAIN_HAND : null;
		if (now < nextOfPair) return null;
		for (Hand h : new Hand[]{last == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND, last}) {
			ItemStack stack = player.getStackInHand(h);
			if (now >= next[h.ordinal()][Gun.of(stack).ordinal()] && Trigger.hasRound(player, stack)) return h;
		}
		return null;
	}

	private static void settle(ClientPlayerEntity player) {
		if (climbed <= 0 || sinceShot < 2) return;
		float back = Math.min(climbed, Math.max(0.1f, climbed * 0.3f));
		climbed -= back;
		player.setPitch(Math.min(90, player.getPitch() + back));
	}

	private static void send(Net.Key key) { if (ClientPlayNetworking.canSend(Net.Press.ID)) ClientPlayNetworking.send(new Net.Press(key)); }

	private GunControl() {}
}
