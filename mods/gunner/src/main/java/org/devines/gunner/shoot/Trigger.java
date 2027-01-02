package org.devines.gunner.shoot;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModData;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.item.SatchelItem;
import org.devines.gunner.move.Moves;
import org.devines.gunner.net.Net;
import org.jetbrains.annotations.Nullable;

/**
 * A player's finger on the trigger, as the server sees it. A client can only ask; the rate, the rounds, reloading and the sniper rifle's charge are
 * all counted here. Time is counted in ticks of the player ({@link #tick}), not read off a clock.
 */
public final class Trigger {
	private static final AttachmentType<State> STATE = AttachmentRegistry.create(Gunner.id("trigger"));
	private static final EntityAttributeModifier SLOW = slow(Tuning.SCOPED_SLOWDOWN), SLOW_AIMING = slow(Tuning.AIMED_SLOWDOWN);

	private static EntityAttributeModifier slow(double by) { return new EntityAttributeModifier(Gunner.id("scoped"), -by, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL); }

	private static final class State {
		double now;
		/** For each hand and kind of gun, when it can fire again; and when either hand of a pair can. */
		final double[][] next = new double[2][Gun.values().length];
		double nextOfPair;
		Hand last = Hand.OFF_HAND;
		float heat;
		/** What is being reloaded, and ticks until that, or the next round, is in. */
		ItemStack reloading, reloadingOff;
		int left;
		/** The gun whose scope is up, and for how long, or since the last shot; or one that is aimed without, and for how long. */
		ItemStack scoped;
		int scopedFor;
	}

	private static State state(PlayerEntity player) { return player.getAttachedOrCreate(STATE, State::new); }

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(world -> {
			for (ServerPlayerEntity p : world.getPlayers()) if (p.hasAttached(STATE)) tick(p);
		});
	}

	private static boolean canAct(ServerPlayerEntity player) { return player.isAlive() && !player.isSpectator() && !player.isSleeping(); }

	/** The gun fired next: the main hand's, or of a pair, the other hand's turn if it is ready. Null if neither can fire now. */
	@Nullable private static Hand ready(ServerPlayerEntity player, State s, boolean akimbo) {
		if (!akimbo) return s.now >= s.next[0][Gun.of(player.getMainHandStack()).ordinal()] - Tuning.EARLY && hasRound(player, player.getMainHandStack()) ? Hand.MAIN_HAND : null;
		if (s.now < s.nextOfPair - Tuning.EARLY) return null;
		Hand other = s.last == Hand.MAIN_HAND ? Hand.OFF_HAND : Hand.MAIN_HAND;
		for (Hand h : new Hand[]{other, s.last}) {
			ItemStack stack = player.getStackInHand(h);
			if (s.now >= s.next[h.ordinal()][Gun.of(stack).ordinal()] - Tuning.EARLY && hasRound(player, stack)) return h;
		}
		return null;
	}

	/** One shot, if it is time for one. Null if not. */
	@Nullable public static Shooting.Result pull(ServerPlayerEntity player) {
		ItemStack main = player.getMainHandStack();
		if (Gun.of(main) == null || !canAct(player) || player.isUsingItem()) return null;
		State s = state(player);
		boolean akimbo = GunItem.isAkimbo(main, player.getOffHandStack());
		if (s.reloading != null) {
			if (!Gun.of(main).stats.oneByOne() || GunItem.rounds(main) == 0) return null;
			stopReloading(player, s);
		}
		Hand hand = ready(player, s, akimbo);
		if (hand == null) {
			if (!hasRound(player, main) && (!akimbo || !hasRound(player, player.getOffHandStack()))) reload(player);
			return null;
		}
		ItemStack stack = player.getStackInHand(hand);
		Gun gun = Gun.of(stack);
		double interval = gun.stats.interval(), due = s.next[hand.ordinal()][gun.ordinal()];
		s.next[hand.ordinal()][gun.ordinal()] = Math.max(due, s.now) + interval;
		if (akimbo) s.nextOfPair = Math.max(s.nextOfPair, s.now) + interval / 2;
		s.last = hand;
		spendRound(player, stack);

		float spread = gun.stats.spread() + gun.stats.bloom() * s.heat, charge = Shooting.UNSCOPED;
		if (akimbo) spread = Math.max(spread, 1) * Tuning.AKIMBO_SPREAD;
		if (gun.stats.pellets() == 1) spread = steadied(player, spread);
		s.heat = Math.min(1, s.heat + Tuning.HEAT);
		if (s.scoped == stack && !gun.scoped()) {
			if (s.scopedFor >= Tuning.AIM_TIME) spread *= gun.stats.pellets() > 1 ? Tuning.AIMED_PATTERN : Tuning.AIMED_SPREAD;
		} else if (s.scoped == stack) {
			charge = s.scopedFor >= Tuning.HEADSHOT_DELAY ? charge(s.scopedFor) : Shooting.UNSCOPED;
			s.scopedFor = 0;
		}
		Shooting.Result result = Shooting.fire(player, stack, hand, player.getRotationVector(), spread, charge);
		stack.damage(1, player, LivingEntity.getSlotForHand(hand));
		return result;
	}

	/** Lying down, a gun is steadier. */
	public static float steadied(PlayerEntity player, float spread) { return Moves.isProne(player) ? spread * Tuning.PRONE_SPREAD : spread; }

	/** How charged the sniper rifle is after this long behind the scope, 0 to 1. */
	public static float charge(int scopedFor) { return MathHelper.clamp((scopedFor - Tuning.CHARGE_DELAY) / (float) Tuning.CHARGE_TICKS, 0, 1); }

	// ---- rounds ----------------------------------------------------------------------------------------------------

	/** How many of its rounds are in the inventory, loose and in satchels; in creative mode, always enough. */
	public static int spare(PlayerEntity player, Gun gun) {
		if (player.isInCreativeMode()) return Integer.MAX_VALUE;
		int n = player.getInventory().count(gun.ammo.item());
		for (ItemStack satchel : SatchelItem.of(player)) n += SatchelItem.count(satchel, gun.ammo.item());
		return n;
	}

	public static boolean hasRound(PlayerEntity player, ItemStack stack) {
		return GunItem.rounds(stack) > 0 || GunItem.isBottomless(stack) && spare(player, Gun.of(stack)) > 0;
	}

	/** With a Bottomless Clip, from the inventory while there are any there. */
	private static void spendRound(ServerPlayerEntity player, ItemStack stack) {
		if (GunItem.isBottomless(stack) && take(player, Gun.of(stack).ammo.item(), 1) == 1) return;
		GunItem.setRounds(stack, GunItem.rounds(stack) - 1);
	}

	/** Takes up to this many out of the inventory, loose ones first, which frees its slots, then from satchels; how many there were. */
	private static int take(ServerPlayerEntity player, Item item, int want) {
		if (player.isInCreativeMode()) return want;
		int got = 0;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.size() && got < want; i++) {
			ItemStack stack = inventory.getStack(i);
			if (!stack.isOf(item)) continue;
			int n = Math.min(want - got, stack.getCount());
			stack.decrement(n);
			got += n;
		}
		for (ItemStack satchel : SatchelItem.of(player)) if (got < want) got += SatchelItem.take(satchel, item, want - got);
		if (got > 0) inventory.markDirty();
		return got;
	}

	// ---- reloading -------------------------------------------------------------------------------------------------

	private static boolean wantsRounds(ServerPlayerEntity player, ItemStack stack) {
		Gun gun = Gun.of(stack);
		return GunItem.rounds(stack) < gun.stats.magazine() && !GunItem.isBottomless(stack) && spare(player, gun) > 0;
	}

	/** Starts reloading, both guns of a pair together. False if there is nothing to do, or nothing to do it with. */
	public static boolean reload(ServerPlayerEntity player) {
		ItemStack main = player.getMainHandStack(), off = player.getOffHandStack();
		if (Gun.of(main) == null || !canAct(player)) return false;
		State s = state(player);
		boolean akimbo = GunItem.isAkimbo(main, off);
		if (s.reloading != null || !wantsRounds(player, main) && !(akimbo && wantsRounds(player, off))) return false;
		unscope(player, s);
		s.reloading = main;
		s.reloadingOff = akimbo ? off : null;
		s.left = reloadTime(main, off);
		Net.send(player, new Net.Reload(s.left));
		if (!Gun.of(main).stats.oneByOne()) play(player, ModSounds.RELOAD);
		return true;
	}

	/** Ticks until the guns in these hands, or the next round, are in. */
	public static int reloadTime(ItemStack main, ItemStack off) {
		int ticks = Gun.of(main).stats.reload();
		return GunItem.isAkimbo(main, off) ? Math.round(Math.max(ticks, Gun.of(off).stats.reload()) * Tuning.AKIMBO_RELOAD) : ticks;
	}

	public static boolean isReloading(PlayerEntity player) { return player.hasAttached(STATE) && state(player).reloading != null; }

	private static void stopReloading(ServerPlayerEntity player, State s) {
		if (s.reloading == null) return;
		s.reloading = s.reloadingOff = null;
		Net.send(player, new Net.Reload(0));
	}

	private static void fill(ServerPlayerEntity player, ItemStack stack, int most) {
		Gun gun = Gun.of(stack);
		int got = take(player, gun.ammo.item(), Math.min(most, gun.stats.magazine() - GunItem.rounds(stack)));
		GunItem.setRounds(stack, GunItem.rounds(stack) + got);
	}

	private static void play(ServerPlayerEntity player, RegistryEntry<SoundEvent> sound) {
		player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS, 0.6f, 1);
	}

	// ---- the scope -------------------------------------------------------------------------------------------------

	/** Raises the scope, or a gun without one to look along its sights; a pair can't be. */
	public static void scope(ServerPlayerEntity player, boolean up) {
		State s = state(player);
		ItemStack main = player.getMainHandStack();
		if (!up) { unscope(player, s); return; }
		if (Gun.of(main) == null || GunItem.isAkimbo(main, player.getOffHandStack()) || !canAct(player) || s.reloading != null || s.scoped == main) {
			if (s.scoped == null) player.removeAttached(ModData.SCOPED);
			return;
		}
		s.scoped = main;
		s.scopedFor = 0;
		player.setAttached(ModData.SCOPED, true);
		var speed = player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
		if (!speed.hasModifier(SLOW.id())) speed.addTemporaryModifier(Gun.of(main).scoped() ? SLOW : SLOW_AIMING);
	}

	private static void unscope(ServerPlayerEntity player, State s) {
		if (s.scoped == null) return;
		s.scoped = null;
		player.removeAttached(ModData.SCOPED);
		player.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).removeModifier(SLOW.id());
	}

	// ---- time ------------------------------------------------------------------------------------------------------

	/** A tick of everything that takes time. */
	public static void tick(ServerPlayerEntity player) {
		State s = state(player);
		s.now++;
		s.heat = Math.max(0, s.heat - Tuning.COOLING);
		ItemStack main = player.getMainHandStack();
		if (s.scoped != null) {
			if (s.scoped != main || GunItem.isAkimbo(main, player.getOffHandStack()) || !canAct(player)) unscope(player, s);
			else s.scopedFor++;
		}
		if (s.reloading == null) return;
		if (s.reloading != main || Gun.of(main) == null || s.reloadingOff != null && (s.reloadingOff != player.getOffHandStack() || Gun.of(s.reloadingOff) == null) || !canAct(player)) { stopReloading(player, s); return; }
		if (--s.left > 0) return;
		Tuning.Stats stats = Gun.of(main).stats;
		fill(player, main, stats.oneByOne() ? 1 : stats.magazine());
		if (s.reloadingOff != null) fill(player, s.reloadingOff, Gun.of(s.reloadingOff).stats.magazine());
		play(player, stats.oneByOne() && wantsRounds(player, main) ? ModSounds.ROUND_IN : ModSounds.LOADED);
		if (stats.oneByOne() && wantsRounds(player, main)) {
			s.left = stats.reload();
			Net.send(player, new Net.Reload(s.left));
		} else stopReloading(player, s);
	}

	/** Back to a player who never touched a gun: for tests. */
	public static void reset(ServerPlayerEntity player) {
		if (!player.hasAttached(STATE)) return;
		unscope(player, state(player));
		player.removeAttached(STATE);
	}

	private Trigger() {}
}
