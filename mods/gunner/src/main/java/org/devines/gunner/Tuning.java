package org.devines.gunner;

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
	static final Stats SHOTGUN = new Stats(           2.5f, 9, 18,     6,  11, true,  4.5f, 0.0f,  6,  28, 0.2f,  48, 0.50, 4.5f,  500, 112);
	static final Stats AK_RIFLE = new Stats(          5.0f, 1,  3,    30,  48, false, 1.2f, 3.0f, 24,  72, 0.6f, 128, 0.13, 1.4f, 2000, 112);
	static final Stats CLIP_SHOTGUN = new Stats(      1.8f, 9,  7,     8,  50, false, 6.0f, 1.5f,  5,  22, 0.2f,  40, 0.32, 3.0f,  700, 112);
	static final Stats JUDGE_SHOTGUN = new Stats(     2.0f, 6,  9,     5,  44, false, 7.0f, 0.0f,  4,  18, 0.2f,  32, 0.30, 3.5f,  500,  96);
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

	/** Even steps in pitch for each doubling of the damage, as an ear hears them. */
	public static float hitPitch(float damage) {
		double share = Math.log(Math.max(1, Math.min(HIT_HARD, damage))) / Math.log(HIT_HARD);
		return (float) (HIT_HIGH * Math.pow(HIT_LOW / HIT_HIGH, share));
	}

	private Tuning() {}
}
