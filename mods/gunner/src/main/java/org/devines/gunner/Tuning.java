package org.devines.gunner;

import net.minecraft.world.Difficulty;

/** Every tunable number in Gunner. Damage is in half hearts, times in ticks (20 a second), angles in degrees, distances in blocks. */
public final class Tuning {
	/**
	 * @param damage     a bullet's (a pellet's), up close and before armor
	 * @param pellets    bullets a shot
	 * @param interval   between two shots, which may be a fraction: 1.5 is 800 shots a minute
	 * @param magazine   rounds it holds
	 * @param reload     how long a reload takes; for a gun loaded {@code oneByOne}, a round
	 * @param spread     how far off the aim a bullet may go; for a shotgun, the edge of its pattern
	 * @param bloom      what holding the trigger adds to that
	 * @param near       damage is whole up to here
	 * @param far        and {@code farShare} of it from here on
	 * @param range      where a bullet stops
	 * @param kick       how hard Heavy Recoil I pushes, in blocks a tick
	 * @param climb      how far a shot turns the view up
	 * @param durability shots
	 * @param heard      how far off a shot is heard, without a silencer
	 */
	public record Stats(float damage, int pellets, double interval, int magazine, int reload, boolean oneByOne, float spread, float bloom,
	                    float near, float far, float farShare, int range, double kick, float climb, int durability, int heard) {
		/** What is left of the damage this far away. */
		public float falloff(double distance) {
			if (distance <= near) return 1;
			return distance >= far ? farShare : (float) (1 - (1 - farShare) * (distance - near) / (far - near));
		}
	}

	//                                                   damage pellets every  mag reload 1by1  spread bloom near far share range kick  climb  lasts heard
	static final Stats PISTOL = new Stats(            4.5f, 1,  4,    12,  28, false, 0.8f, 1.5f, 16,  48, 0.5f,  96, 0.14, 1.6f,  600,  64);
	static final Stats SMG = new Stats(               2.5f, 1,  1.5,  30,  40, false, 1.6f, 3.0f, 10,  32, 0.4f,  72, 0.06, 0.7f, 1800,  80);
	static final Stats ASSAULT_RIFLE = new Stats(     4.0f, 1,  2.5,  30,  44, false, 0.7f, 2.0f, 28,  80, 0.6f, 128, 0.10, 0.9f, 1800, 112);
	static final Stats SNIPER_RIFLE = new Stats(      8.0f, 1, 30,     5,  64, false, 0.0f, 0.0f, 200, 201, 1f, 200, 0.45, 4.0f,  400, 176);
	static final Stats HUNTING_RIFLE = new Stats(    13.0f, 1, 24,     5,  14, true,  0.2f, 0.0f, 48, 128, 0.7f, 160, 0.40, 3.5f,  500, 144);
	static final Stats SHOTGUN = new Stats(           2.5f, 9, 18,     6,  11, true,  4.5f, 0.0f,  6,  28, 0.2f,  48, 0.50, 9.0f,  500, 112);
	static final Stats AK_RIFLE = new Stats(          5.0f, 1,  3,    30,  48, false, 1.2f, 3.0f, 24,  72, 0.6f, 128, 0.13, 1.4f, 2000, 112);
	static final Stats CLIP_SHOTGUN = new Stats(      1.8f, 9,  7,     8,  50, false, 6.0f, 1.5f,  5,  22, 0.2f,  40, 0.32, 5.5f,  700, 112);
	static final Stats JUDGE_SHOTGUN = new Stats(     2.0f, 6,  9,     5,  44, false, 7.0f, 0.0f,  4,  18, 0.2f,  32, 0.30, 6.5f,  500,  96);
	static final Stats LIGHT_MACHINE_GUN = new Stats( 4.0f, 1,  2,   100, 110, false, 1.6f, 2.5f, 28,  80, 0.6f, 128, 0.09, 0.8f, 3000, 128);
	static final Stats REVOLVER = new Stats(          8.5f, 1,  9,     6,  44, false, 0.4f, 1.0f, 20,  64, 0.5f, 112, 0.28, 3.0f,  500,  88);

	/** Holding the trigger: how much of the bloom a shot adds, and how much goes in a tick. */
	public static final float HEAT = 0.14f, COOLING = 0.035f;
	/** How far off its place in the pattern a pellet may go, as a share of the spread. */
	public static final float PELLET_JITTER = 0.15f;
	/** Shots that arrive this much too early still count (the network bunches them up), but the next one then waits that much longer. */
	public static final double EARLY = 2;

	/** One gun in each hand: each fires at its own rate, this much less surely, and the two take this much longer to reload. */
	public static final float AKIMBO_SPREAD = 2.0f, AKIMBO_RELOAD = 1.6f;

	/** The sniper rifle, after Team Fortress 2's: it starts charging this long after the scope is raised or a shot, and is charged this long after that. */
	public static final int CHARGE_DELAY = 20, CHARGE_TICKS = 44;
	/** Scoped this long, a bullet can hit a head. */
	public static final int HEADSHOT_DELAY = 4;
	/** What a full charge, and a hit to the head, multiply the damage by. */
	public static final float CHARGED = 3, HEADSHOT = 3;
	/** Walking speed taken off while scoped, and while a light machine gun is in hand. */
	public static final double SCOPED_SLOWDOWN = 0.7, HEAVY_SLOWDOWN = 0.15;
	/** The view through the scope, as a share of the usual (a spyglass has 0.1), and how fast the mouse turns it, compared with a spyglass. */
	public static final float SCOPE_VIEW = 0.2f, SCOPE_TURN = 2;

	/** Looking along the sights of any other gun, once it has been up for {@code AIM_TIME}: what is left of its spread, bloom included, and of a shotgun's pattern. */
	public static final int AIM_TIME = 4;
	public static final float AIMED_SPREAD = 0.4f, AIMED_PATTERN = 0.7f;
	/** Walking speed taken off meanwhile, and what is left of the view. */
	public static final double AIMED_SLOWDOWN = 0.3;
	public static final float AIMED_VIEW = 0.75f;

	// ---- moving -----------------------------------------------------------------------------------------------------------------

	/** Leaning: how far the eye goes out, in how many ticks, how much the view tilts, and the size of the head, which needs that much room. */
	public static final double LEAN = 0.6, LEAN_HEAD = 0.4;
	public static final int LEAN_TICKS = 4;
	public static final float LEAN_TILT = 7;
	/** A slide: how long, how fast at first and at last (some 5 blocks in all), how much faster Speed can make it, and the ticks of sprinting on the ground it takes. */
	public static final int SLIDE_TICKS = 18, SLIDE_RUN_UP = 10;
	public static final double SLIDE_FAST = 0.5, SLIDE_SLOW = 0.06, SLIDE_MOST = 1.4;
	/** A sprint's blocks a tick. */
	public static final double SPRINT = 0.28;
	/** A dash: ticks between the two taps, how long, how fast at first and at last (3 blocks in all) and after it, and ticks from one to the next. */
	public static final int DASH_TAP = 5, DASH_TICKS = 6, DASH_REST = 30;
	public static final double DASH_FAST = 0.7, DASH_SLOW = 0.3, DASH_AFTER = 0.1;
	/** Lying down: what is left of a bullet's spread (not a shotgun's pattern), and of how far the view climbs. */
	public static final float PRONE_SPREAD = 0.75f, PRONE_CLIMB = 0.6f;

	/** Stacks of ammunition an Ammunition Satchel holds. */
	public static final int SATCHEL_SLOTS = 12;

	/** Silenced, a shot is heard this far off, whatever the gun. */
	public static final int SILENCED_HEARD = 12;
	/** Beyond this share of how far a shot is heard, it is a dull thud. */
	public static final float DISTANT = 0.45f;
	/** How far off others see a tracer. */
	public static final int SEEN = 128;

	/** How far a hitbox reaches past the body, for forgiveness. */
	public static final double MARGIN = 0.08;
	/** A target is where the shooter saw it: this many ticks ago, plus their ping, but no more than the most. */
	public static final int REWIND = 3, REWIND_MOST = 8;
	/** Damage from which a hit knocks its target back, and how hard, a point of damage and at most. */
	public static final float KNOCKBACK_FROM = 7, KNOCKBACK = 0.03f, KNOCKBACK_MOST = 0.5f;

	/** Power: damage a level. Shattering's share of armor ignored is in its JSON (15% a level). */
	public static final float POWER = 0.08f;
	/** Piercing: what is left of the damage for the next in line. */
	public static final float PIERCED = 0.8f;
	/** Heavy Recoil never pushes faster than this, in blocks a tick. */
	public static final double RECOIL_SPEED = 0.7;

	/** Grenades: damage at the middle, blocks to where it is none, and ticks to a frag's blast. */
	public static final float FRAG_DAMAGE = 22, IMPACT_DAMAGE = 14;
	public static final float FRAG_RADIUS = 6, IMPACT_RADIUS = 4;
	public static final int FRAG_FUSE = 50;
	public static final float THROW = 1.1f, BOUNCE = 0.35f, GRENADE_KNOCKBACK = 0.6f;
	/** Ticks between two throws. */
	public static final int THROW_COOLDOWN = 15;

	/** The hit sound: the harder the hit, the deeper. Its pitch for a scratch, and from {@link #HIT_HARD} damage on. */
	public static final float HIT_HIGH = 1.6f, HIT_LOW = 0.6f, HIT_HARD = 24;

	// ---- armor ----------------------------------------------------------------------------------------------------------------

	/**
	 * A piece of armor.
	 *
	 * @param armor      points, as vanilla counts them
	 * @param durability times 11 for a helmet, 16 for a chestplate, 15 for leggings and 13 for boots; iron has 15, diamond 33
	 * @param bullets    and {@code blasts}: points of protection against those, 4% each, added to what enchantments give; 20 count at most
	 * @param slows      walking speed taken off
	 */
	public record Piece(int armor, float toughness, int durability, int bullets, int blasts, double slows) {}

	//                                                        armor tough lasts bullets blasts slows
	static final Piece BULLETPROOF_VEST = new Piece(              4, 0, 22, 10, 1, 0);
	static final Piece SWAT_HELMET = new Piece(                   2, 1, 26,  3, 2, 0);
	static final Piece SWAT_VEST = new Piece(                     6, 1, 26,  6, 4, 0);
	static final Piece SWAT_LEGGINGS = new Piece(                 5, 1, 26,  3, 2, 0);
	static final Piece SWAT_BOOTS = new Piece(                    2, 1, 26,  1, 2, 0);
	static final Piece BOMB_SUIT_HELMET = new Piece(              3, 3, 36,  0, 5, 0.05);
	static final Piece BOMB_SUIT_JACKET = new Piece(              8, 3, 36,  0, 7, 0.10);
	static final Piece BOMB_SUIT_TROUSERS = new Piece(            6, 3, 36,  0, 5, 0.10);
	static final Piece BOMB_SUIT_BOOTS = new Piece(               3, 3, 36,  0, 3, 0.05);
	/** What a piece of the Bomb Suit takes off the push of a blast; four take all of it. */
	public static final double BOMB_SUIT_STANDS = 0.25;

	// ---- mobs with guns -------------------------------------------------------------------------------------------------------

	/**
	 * How a mob uses a gun.
	 *
	 * @param keep  the distance it likes to fight at
	 * @param reach and the most it fires from
	 * @param aim   how long it takes aim before each burst, which is the warning
	 * @param burst shots in a row
	 * @param rest  and how long it waits after them
	 */
	public record Use(int keep, int reach, int aim, int burst, int rest) {}

	//                                              keep reach aim burst rest
	static final Use PISTOL_USE = new Use(            10, 24, 14,  3, 30);
	static final Use SMG_USE = new Use(                9, 20, 14,  6, 36);
	static final Use ASSAULT_RIFLE_USE = new Use(     16, 32, 18,  4, 36);
	static final Use SNIPER_RIFLE_USE = new Use(      28, 56, 46,  1, 60);
	static final Use HUNTING_RIFLE_USE = new Use(     22, 44, 28,  1, 46);
	static final Use SHOTGUN_USE = new Use(            6, 14, 18,  1, 34);
	static final Use AK_RIFLE_USE = new Use(          16, 32, 18,  4, 40);
	static final Use CLIP_SHOTGUN_USE = new Use(       6, 14, 18,  2, 46);
	static final Use JUDGE_SHOTGUN_USE = new Use(      6, 12, 16,  2, 40);
	static final Use LIGHT_MACHINE_GUN_USE = new Use( 16, 32, 26, 10, 60);
	static final Use REVOLVER_USE = new Use(          10, 24, 18,  2, 36);

	/** Chance for a mob to spawn with a gun, once the nearest player has had one; for it to drop that; and the most that is then left of the gun. */
	public static final float MOB_GUN = 0.01f, MOB_GUN_DROP = 0.01f, MOB_GUN_LEFT = 0.1f;
	/** What a mob's shot does to a player, as a share of a player's shot, and the most, before difficulty (half as much again on Hard) and armor. Other mobs take all of it. */
	public static final float MOB_DAMAGE = 0.5f, MOB_DAMAGE_MOST = 10;
	/** How many degrees off a mob may fire on top of its gun's spread; a hunting rifle half that, a sniper rifle a quarter. By difficulty from Peaceful to Hard; at other mobs, {@code MOB_SPREAD_MOBS} of it. */
	public static final float MOB_SPREAD_MOBS = 0.4f;
	static final float[] MOB_SPREAD = {6, 6, 4, 2.5f};
	/** And how long it aims, as a share of what the table says. */
	static final float[] MOB_AIM = {1.3f, 1.3f, 1, 0.8f};
	/** How much of the way to where its target is now a mob's aim moves in a tick: whoever runs across its line is missed. */
	public static final double MOB_TRACKING = 0.3;

	/** An Iron Golem with a shotgun punches whoever is nearer than {@code GOLEM_PUNCH}, and shoots again at whoever is farther than {@code GOLEM_SHOOT}. */
	public static final double GOLEM_PUNCH = 3, GOLEM_SHOOT = 4;
	/** An Allay never runs dry, so it waits this many times as long as other mobs between bursts. */
	public static final int ALLAY_REST = 2;
	/** An Allay looks for its player's enemies this far off, or as far as its gun reaches if that is less. */
	public static final int ALLAY_WATCH = 24;
	/** How fast a Vex flies to its next spot, and how far above its target's eyes those are at most. */
	public static final double VEX_SPEED = 0.5, VEX_HEIGHT = 3;

	// ---- the Ender Dragon's miniguns --------------------------------------------------------------------------------------------

	/** Each of its two, which fire by turns: {@code interval} is from one's shot to the other's. Players take all of this damage, unlike a mob's. */
	public static final Stats DRAGON = new Stats(     3.5f, 1,  1,     1,   1, false, 4.0f, 0.0f, 200, 201, 1f, 112, 0.00, 0.0f,    1, 128);
	/** As far from the middle of the island as its boss bar is shown, a player is in the fight. */
	public static final double DRAGON_FIGHT = 192;
	/** How far off it shoots at somebody. */
	public static final double DRAGON_REACH = 72;
	/** Ticks the barrels spin before the first bullet, bullets in a burst, one a tick, and ticks from one burst to the next spin, and at most this many more. */
	public static final int DRAGON_SPIN = 30, DRAGON_BURST = 40, DRAGON_REST = 110, DRAGON_REST_MORE = 40;
	/** How far a gun turns out to its own side, across the dragon's back, up and down, and how fast in a tick. */
	public static final double DRAGON_OUT = 110, DRAGON_IN = 40, DRAGON_UP = 35, DRAGON_DOWN = 70, DRAGON_TURN = 6;
	/** How much of the way to where its target is now its aim goes in a tick: less than a mob's, so running across it helps. */
	public static final double DRAGON_TRACKING = 0.15;

	public static float mobSpread(Gun gun, Difficulty d, boolean atPlayer) { return gun.stats.spread() + MOB_SPREAD[d.getId()] * (atPlayer ? 1 : MOB_SPREAD_MOBS) * (gun == Gun.SNIPER_RIFLE ? 0.25f : gun == Gun.HUNTING_RIFLE ? 0.5f : 1); }

	public static int mobAim(Gun gun, Difficulty d) { return Math.round(gun.use.aim() * MOB_AIM[d.getId()]); }

	// ---- Doglins --------------------------------------------------------------------------------------------------------------

	/** As much as a player has. */
	public static final double DOGLIN_HEALTH = 20, DOGLIN_SPEED = 0.28, DOGLIN_SIGHT = 40;
	/** Chance to drop its gun to a player, and what is left of it then, from and to. Its ammunition is in the loot table. */
	public static final float DOGLIN_GUN_DROP = 0.1f, DOGLIN_GUN_LEAST = 0.25f, DOGLIN_GUN_MOST = 0.75f;

	// ---- Outposts -------------------------------------------------------------------------------------------------------------

	/** No block of one is nearer than this to x 0, z 0. How many there are is in the structure set, as vanilla's Pillager Outposts. */
	public static final int OUTPOST_DISTANCE = 2000;
	/** The most the ground may rise or fall under one. */
	public static final int OUTPOST_SLOPE = 14;
	/** And how many of the 25 places looked at under one may be water. */
	public static final int OUTPOST_WET = 8;
	/** More Doglins turn up by day while there are fewer than this many within {@link #OUTPOST_NEAR} blocks. */
	public static final int OUTPOST_MOST = 10, OUTPOST_NEAR = 40;
	/** How far its Doglins wander from where they were posted. */
	public static final int OUTPOST_BEAT = 14;

	// ---- Grunt Waves ----------------------------------------------------------------------------------------------------------

	/** Ticks of a player's own time in the Overworld between two waves: 20 days. */
	public static final int WAVE_EVERY = 20 * 24_000;
	/** When each warning comes, in ticks before the attack, and how often Doglins bark from then on. */
	public static final int[] WAVE_WARNINGS = {2_400, 1_200, 400}, WAVE_BARKS = {220, 110, 45};
	/** Doglins in the first wave, how many more in each after it, for each further player who is attacked together, and the most. */
	public static final int WAVE_FIRST = 2, WAVE_GROWTH = 1, WAVE_COMPANY = 2, WAVE_MOST = 12;
	/** Players this near to the one whose wave it is share it. */
	public static final int WAVE_SHARED = 64;
	/** Up to this wave they have only pistols, revolvers, submachine guns and shotguns. */
	public static final int WAVE_GREEN = 3;
	/** They come from this far off in the open; a spot nearer than {@code WAVE_UNSEEN} has to be out of sight. */
	public static final int WAVE_NEAR = 28, WAVE_FAR = 52, WAVE_UNSEEN = 40;
	/** The same in caves, where there is less room, and how far up or down. */
	public static final int WAVE_CAVE_NEAR = 16, WAVE_CAVE_FAR = 40, WAVE_CAVE_HEIGHT = 14;
	/** Looking for a spot this often, for this long; then the wave passes by. */
	public static final int WAVE_RETRY = 100, WAVE_GIVE_UP = 1_200;
	/** How long they track the player down before they settle where they are. */
	public static final int WAVE_HUNT = 3_600;
	/** Doglins left over from this many waves ago may despawn, so that they never pile up without end. */
	public static final int WAVE_KEPT = 3;

	/** How many come in a player's nth wave, from 1. */
	public static int waveSize(int wave) { return Math.min(WAVE_MOST, WAVE_FIRST + WAVE_GROWTH * (wave - 1)); }

	/** Even steps in pitch for each doubling of the damage, as an ear hears them. */
	public static float hitPitch(float damage) {
		double share = Math.log(Math.max(1, Math.min(HIT_HARD, damage))) / Math.log(HIT_HARD);
		return (float) (HIT_HIGH * Math.pow(HIT_LOW / HIT_HIGH, share));
	}

	private Tuning() {}
}
