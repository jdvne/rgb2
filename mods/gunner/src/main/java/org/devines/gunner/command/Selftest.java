package org.devines.gunner.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.loot.context.LootWorldContext;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.gen.GenerationStep;
import org.devines.gunner.Ammo;
import org.devines.gunner.Arsenal;
import org.devines.gunner.client.KeyDefaults;
import org.devines.gunner.Enchants;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModBlocks;
import org.devines.gunner.ModData;
import org.devines.gunner.ModItems;
import org.devines.gunner.ModSounds;
import org.devines.gunner.ModWorld;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GrenadeEntity;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.MobGuns;
import org.devines.gunner.shoot.Shooting;
import org.devines.gunner.shoot.Trigger;
import org.devines.packcore.Sections;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.rubies.recipe.ModRecipes;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/** /gunner selftest: a player shooting eastward in the sky over spawn. Prints GUNNER_SELFTEST PASS/FAIL. */
final class Selftest {
	private static final Vec3d EAST = new Vec3d(1, 0, 0);

	private final ServerWorld world;
	private final FakePlayer player;
	/** Where the player stands; the line of fire runs east from here. */
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	private Selftest(ServerWorld world, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.check = check;
		this.player = FakePlayer.get(world);
		BlockPos spawn = world.getSpawnPos();
		this.here = new BlockPos(spawn.getX() - 30, 250, spawn.getZ());
	}

	static int run(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		new Selftest(src.getServer().getOverworld(), check).all();
		return report(src, "GUNNER_SELFTEST", failures, checks[0]);
	}

	static int report(ServerCommandSource src, String marker, List<String> failures, int checks) {
		String result = failures.isEmpty() ? marker + " PASS (" + checks + " checks)" : marker + " FAIL: " + String.join("; ", failures.stream().distinct().limit(12).toList());
		Gunner.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	private void all() {
		Sections section = new Sections(Gunner.LOGGER, "gunner", check);
		Vec3d stood = player.getPos();
		float yaw = player.getYaw(), pitch = player.getPitch();
		List<ItemStack> had = new ArrayList<>();
		for (int i = 0; i < player.getInventory().size(); i++) had.add(player.getInventory().getStack(i).copy());
		try {
			for (var part : List.<Map.Entry<String, Runnable>>of(Map.entry("damage", this::damage), Map.entry("walls", this::walls), Map.entry("heads", this::heads), Map.entry("pellets and spread", this::spread),
				Map.entry("rate of fire", this::rate), Map.entry("reloading", this::reloading), Map.entry("satchel", () -> new SatchelChecks(world, player, here, check).run()), Map.entry("movement", () -> new MovementChecks(world, player, here, check).run()), Map.entry("scope", this::scope), Map.entry("aiming", this::aiming), Map.entry("as projectiles", () -> new ProjectileChecks(world, player, here, check).run()), Map.entry("keys", this::keys), Map.entry("armor", () -> new ArmorChecks(world, here, check).run()), Map.entry("akimbo", this::akimbo), Map.entry("silencer", this::silencer),
				Map.entry("enchantments", this::enchantments), Map.entry("heavy recoil", this::recoil), Map.entry("grenades", this::grenades), Map.entry("mobs", this::mobs), Map.entry("first gun", this::firstGun),
				Map.entry("armed mobs", () -> new MobChecks(world, player, here, check).armed()), Map.entry("armed mobs fighting", () -> new MobChecks(world, player, here, check).fights()), Map.entry("pillagers, vexes, allays and golems", () -> new HolderChecks(world, player, here, check).run()),
				Map.entry("the dragon's guns", () -> new DragonChecks(world, player, here, check).run()),
				Map.entry("doglins", () -> new MobChecks(world, player, here, check).doglins()),
				Map.entry("outposts", () -> new OutpostChecks(world, here, check).run()),
				Map.entry("grunt waves", () -> new WaveChecks(world, player, here, check).run()),
				Map.entry("recipes", this::recipes), Map.entry("lead", this::lead), Map.entry("loot", this::loot), Map.entry("rigs", this::rigs), Map.entry("names and models", this::assets)))
				section.run(part.getKey(), () -> {
					try { ready(); part.getValue().run(); }
					finally { clear(); }
				});
		} finally {
			player.getInventory().clear();
			for (int i = 0; i < had.size(); i++) player.getInventory().setStack(i, had.get(i));
			Trigger.reset(player);
			player.refreshPositionAndAngles(stood.x, stood.y, stood.z, yaw, pitch);
		}
	}

	/** The player alone with empty hands, looking east. */
	private void ready() {
		player.getInventory().clear();
		Trigger.reset(player);
		player.refreshPositionAndAngles(here.getX() + 0.5, here.getY(), here.getZ() + 0.5, -90, 0);
		player.setVelocity(Vec3d.ZERO);
	}

	private void clear() {
		for (Entity e : world.getOtherEntities(null, new Box(here).expand(80, 12, 12), e -> !e.isPlayer())) e.discard();
	}

	private HuskEntity target(int distance) { return target(distance, 0); }

	private HuskEntity target(int distance, int side) { return Rigs.target(world, here.add(distance, 0, side), Direction.WEST, 1000); }

	private Shooting.Result fire(ItemStack gun) { return Shooting.fire(player, gun, Hand.MAIN_HAND, EAST, 0, Shooting.UNSCOPED); }

	private static boolean near(double a, double b) { return Math.abs(a - b) < 0.02; }

	private void tick(int ticks) { for (int i = 0; i < ticks; i++) Trigger.tick(player); }

	// ---- shooting --------------------------------------------------------------------------------------------------

	private void damage() {
		for (Gun g : Gun.values()) {
			HuskEntity husk = target(2);
			float whole = g.stats.damage() * g.stats.pellets(), health = husk.getHealth();
			Shooting.Result r = fire(GunItem.loaded(g)), again = fire(GunItem.loaded(g));
			check.accept(near(r.damage(), whole), g.id + " does " + whole + " up close, got " + r.damage());
			check.accept(near(again.damage(), whole) && near(health - husk.getHealth(), 2 * whole), g.id + "'s second shot in the same tick does as much, got " + again.damage());
			check.accept(g.stats.falloff(0) == 1 && near(g.stats.falloff(g.stats.far()), g.stats.farShare()) && g.stats.falloff((g.stats.near() + g.stats.far()) / 2) <= 1, g.id + " loses damage with distance");
			husk.discard();
		}
		HuskEntity far = target(50);
		float got = fire(GunItem.loaded(Gun.PISTOL)).damage();
		check.accept(near(got, 4.5 * 0.5), "a pistol does half at 50 blocks, got " + got);
		far.discard();
		Shooting.Result miss = fire(GunItem.loaded(Gun.REVOLVER));
		check.accept(miss.struck().isEmpty() && miss.ends().size() == 1 && !miss.ends().getFirst().block(), "a shot at nothing hits nothing");
		HuskEntity weak = target(5);
		weak.setHealth(2);
		Shooting.Result kill = fire(GunItem.loaded(Gun.PISTOL));
		check.accept(kill.struck().size() == 1 && kill.struck().getFirst().killed() && near(kill.damage(), 2), "a kill is told, with the 2 damage that was left to do, got " + kill.struck());
		check.accept(Tuning.hitPitch(1) > Tuning.hitPitch(4) && Tuning.hitPitch(4) > Tuning.hitPitch(12) && near(Tuning.hitPitch(100), Tuning.HIT_LOW), "the harder a hit, the deeper its sound");
	}

	private void walls() {
		HuskEntity husk = target(6);
		BlockPos wall = here.add(3, 1, 0);
		try {
			world.setBlockState(wall, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
			Shooting.Result r = fire(GunItem.loaded(Gun.HUNTING_RIFLE));
			check.accept(r.struck().isEmpty() && r.ends().getFirst().block() && near(r.ends().getFirst().at().x, wall.getX()), "stone stops a bullet at its face");
			world.setBlockState(wall, Blocks.GLASS.getDefaultState(), Block.NOTIFY_LISTENERS);
			fire(GunItem.loaded(Gun.HUNTING_RIFLE));
			check.accept(world.getBlockState(wall).isOf(Blocks.GLASS) && husk.getHealth() == husk.getMaxHealth(), "glass stops one too, and doesn't break");
			world.setBlockState(wall, Blocks.COBWEB.getDefaultState(), Block.NOTIFY_LISTENERS);
			check.accept(fire(GunItem.loaded(Gun.HUNTING_RIFLE)).struck().size() == 1, "a cobweb doesn't stop a bullet");
		} finally { world.setBlockState(wall, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS); }
		husk.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		husk.setCurrentHand(Hand.OFF_HAND);
		for (int i = 0; i < 8; i++) husk.tick();
		float before = husk.getHealth();
		Shooting.Result r = fire(GunItem.loaded(Gun.PISTOL));
		check.accept(husk.isBlocking() && husk.getHealth() == before && r.struck().isEmpty(), "a raised shield stops a bullet, blocking " + husk.isBlocking() + ", lost " + (before - husk.getHealth()));
	}

	private void heads() {
		target(10);
		ItemStack sniper = GunItem.loaded(Gun.SNIPER_RIFLE);
		float body = Gun.SNIPER_RIFLE.stats.damage();
		Vec3d chest = new Vec3d(10, -0.7, 0);
		record Case(Vec3d aim, float charge, float damage, boolean head) {}
		for (Case c : new Case[]{new Case(EAST, Shooting.UNSCOPED, body, false), new Case(EAST, 0, body * 3, true), new Case(EAST, 1, body * 9, true), new Case(chest, 0, body, false), new Case(chest, 1, body * 3, false)}) {
			Shooting.Result r = Shooting.fire(player, sniper, Hand.MAIN_HAND, c.aim, 0, c.charge);
			check.accept(r.struck().size() == 1 && near(r.damage(), c.damage) && r.struck().getFirst().headshot() == c.head,
				"a sniper rifle at the " + (c.aim == EAST ? "head" : "chest") + ", charge " + c.charge + ", does " + c.damage + (c.head ? " as a headshot" : "") + ", got " + r.struck());
		}
	}

	private void spread() {
		target(3);
		ItemStack shotgun = GunItem.loaded(Gun.SHOTGUN);
		float spread = Gun.SHOTGUN.stats.spread();
		Shooting.Result close = Shooting.fire(player, shotgun, Hand.MAIN_HAND, new Vec3d(3, -0.5, 0), spread, Shooting.UNSCOPED);
		check.accept(close.ends().size() == 9 && close.struck().size() == 1 && close.struck().getFirst().pellets() == 9, "all 9 pellets hit at 3 blocks, got " + close.struck());
		clear();
		target(20);
		int most = 0;
		for (int i = 0; i < 20; i++) most = Math.max(most, Shooting.fire(player, shotgun, Hand.MAIN_HAND, EAST, spread, Shooting.UNSCOPED).struck().stream().mapToInt(Shooting.Struck::pellets).sum());
		check.accept(most > 0 && most < 9, "some of them hit at 20 blocks, got " + most);
		clear();
		for (Gun g : Gun.values()) {
			double widest = 0;
			for (int i = 0; i < 60; i++) for (var end : Shooting.fire(player, GunItem.loaded(g), Hand.MAIN_HAND, EAST, g.stats.spread(), Shooting.UNSCOPED).ends())
				widest = Math.max(widest, Math.toDegrees(Math.acos(Math.min(1, end.at().subtract(player.getEyePos()).normalize().dotProduct(EAST)))));
			check.accept(widest <= g.stats.spread() + 0.01 && widest >= g.stats.spread() * 0.6, g.id + " spreads up to " + g.stats.spread() + " degrees, got " + widest);
		}
	}

	// ---- the trigger -----------------------------------------------------------------------------------------------

	/** Shots in this many ticks of pulling three times a tick. */
	private int shots(int ticks) {
		int shots = 0;
		for (int i = 0; i < ticks; i++) {
			for (int j = 0; j < 3; j++) if (Trigger.pull(player) != null) shots++;
			tick(1);
		}
		return shots;
	}

	private void rate() {
		for (Gun g : Gun.values()) {
			ready();
			ItemStack gun = new ItemStack(g.item());
			GunItem.setRounds(gun, 1000);
			player.setStackInHand(Hand.MAIN_HAND, gun);
			int shots = shots(120);
			double due = 120 / g.stats.interval();
			check.accept(shots >= Math.floor(due) && shots <= due + Tuning.EARLY / g.stats.interval() + 2, g.id + " fires about " + due + " times in 120 ticks however often it is asked, got " + shots);
			check.accept(GunItem.rounds(gun) == 1000 - shots && gun.getDamage() == shots, g.id + " uses a round and a point of durability a shot, got " + (1000 - GunItem.rounds(gun)) + " and " + gun.getDamage());
		}
		ready();
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.STICK));
		check.accept(Trigger.pull(player) == null, "a stick doesn't shoot");
		ItemStack last = GunItem.loaded(Gun.PISTOL);
		last.setDamage(last.getMaxDamage() - 1);
		player.setStackInHand(Hand.MAIN_HAND, last);
		check.accept(Trigger.pull(player) != null && player.getMainHandStack().isEmpty(), "a worn-out gun breaks with its last shot");
	}

	private int count(Ammo ammo) { return player.getInventory().count(ammo.item()); }

	private void reloading() {
		ItemStack pistol = new ItemStack(Gun.PISTOL.item());
		player.setStackInHand(Hand.MAIN_HAND, pistol);
		player.getInventory().setStack(9, new ItemStack(Ammo.RIFLE.item(), 64));
		check.accept(Trigger.pull(player) == null && !Trigger.isReloading(player), "an empty pistol neither fires nor loads rifle rounds");
		player.getInventory().setStack(10, new ItemStack(Ammo.PISTOL.item(), 20));
		check.accept(Trigger.pull(player) == null && Trigger.isReloading(player), "pulling the trigger of an empty gun reloads it");
		tick(Gun.PISTOL.stats.reload() - 1);
		check.accept(GunItem.rounds(pistol) == 0 && Trigger.pull(player) == null, "it is empty until the reload is done");
		tick(1);
		check.accept(GunItem.rounds(pistol) == 12 && count(Ammo.PISTOL) == 8 && count(Ammo.RIFLE) == 64, "a reload takes 12 of 20 rounds, got " + GunItem.rounds(pistol) + " and " + count(Ammo.PISTOL) + " left");
		check.accept(!Trigger.reload(player), "a full gun doesn't reload");
		GunItem.setRounds(pistol, 2);
		Trigger.reload(player);
		tick(5);
		player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		tick(60);
		check.accept(GunItem.rounds(pistol) == 2 && count(Ammo.PISTOL) == 8, "putting the gun away stops a reload");

		ready();
		ItemStack shotgun = new ItemStack(Gun.SHOTGUN.item());
		player.setStackInHand(Hand.MAIN_HAND, shotgun);
		player.getInventory().setStack(9, new ItemStack(Ammo.SHELL.item(), 10));
		Trigger.reload(player);
		tick(Gun.SHOTGUN.stats.reload() * 2);
		check.accept(GunItem.rounds(shotgun) == 2 && Trigger.isReloading(player), "a shotgun is loaded shell by shell, got " + GunItem.rounds(shotgun));
		check.accept(Trigger.pull(player) != null && !Trigger.isReloading(player) && GunItem.rounds(shotgun) == 1 && count(Ammo.SHELL) == 8, "and can fire in the middle of it");
	}

	private void scope() {
		HuskEntity husk = target(10);
		ItemStack sniper = GunItem.loaded(Gun.SNIPER_RIFLE);
		player.setStackInHand(Hand.MAIN_HAND, sniper);
		float body = Gun.SNIPER_RIFLE.stats.damage();
		Shooting.Result unscoped = Trigger.pull(player);
		check.accept(unscoped != null && near(unscoped.damage(), body), "unscoped, a head counts as a body");
		tick(40);
		double speed = player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		Trigger.scope(player, true);
		check.accept(player.hasAttached(ModData.SCOPED) && player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) < speed * 0.5, "the scope slows you down");
		tick(Tuning.HEADSHOT_DELAY - 1);
		Shooting.Result quick = Trigger.pull(player);
		check.accept(quick != null && !quick.struck().getFirst().headshot(), "a shot just as the scope comes up is no headshot");
		tick(Tuning.CHARGE_DELAY + Tuning.CHARGE_TICKS);
		husk.setHealth(1000);
		Shooting.Result charged = Trigger.pull(player);
		check.accept(charged != null && near(charged.damage(), body * 9), "a charged headshot does " + body * 9 + ", got " + (charged == null ? null : charged.damage()));
		tick((int) Gun.SNIPER_RIFLE.stats.interval());
		Shooting.Result next = Trigger.pull(player);
		check.accept(next != null && next.damage() < body * 5, "a shot uses the charge up");
		Trigger.scope(player, false);
		check.accept(!player.hasAttached(ModData.SCOPED) && near(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED), speed), "lowering the scope gives your speed back");
	}

	/** The widest of many shots through the trigger, in degrees. */
	private double widest(int shots) {
		double widest = 0;
		for (int i = 0; i < shots; i++) {
			GunItem.setRounds(player.getMainHandStack(), 5);
			player.getMainHandStack().setDamage(0);
			tick(40);
			for (var end : Trigger.pull(player).ends()) widest = Math.max(widest, Math.toDegrees(Math.acos(Math.min(1, end.at().subtract(player.getEyePos()).normalize().dotProduct(EAST)))));
		}
		return widest;
	}

	private void aiming() {
		double speed = player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		for (Gun g : Gun.values()) {
			if (g.scoped()) continue;
			ready();
			player.setStackInHand(Hand.MAIN_HAND, GunItem.loaded(g));
			double hip = g.stats.spread(), due = hip * (g.stats.pellets() > 1 ? Tuning.AIMED_PATTERN : Tuning.AIMED_SPREAD);
			Trigger.scope(player, true);
			check.accept(player.hasAttached(ModData.SCOPED) && near(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED), speed * (1 - Tuning.AIMED_SLOWDOWN)), g.id + " can be aimed, which slows you a little");
			double got = widest(40);
			check.accept(got <= due + 0.01 && got >= due * 0.6, g.id + " aimed spreads up to " + due + " degrees and not " + hip + ", got " + got);
			target(10);
			tick(40);
			check.accept(Trigger.pull(player).struck().stream().noneMatch(Shooting.Struck::headshot), g.id + " aimed gets no headshots");
			clear();
			Trigger.scope(player, false);
			check.accept(!player.hasAttached(ModData.SCOPED) && near(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED), speed), g.id + " lowered gives your speed back");
			check.accept(widest(40) > due + 0.01, g.id + " from the hip spreads wider again");
		}
		ready();
		player.setStackInHand(Hand.MAIN_HAND, GunItem.loaded(Gun.JUDGE_SHOTGUN));
		Trigger.scope(player, true);
		double early = 0;
		for (int i = 0; i < 20; i++) {
			ready();
			player.setStackInHand(Hand.MAIN_HAND, GunItem.loaded(Gun.JUDGE_SHOTGUN));
			Trigger.scope(player, true);
			tick(Tuning.AIM_TIME - 1);
			for (var end : Trigger.pull(player).ends()) early = Math.max(early, Math.toDegrees(Math.acos(Math.min(1, end.at().subtract(player.getEyePos()).normalize().dotProduct(EAST)))));
		}
		check.accept(early > Gun.JUDGE_SHOTGUN.stats.spread() * Tuning.AIMED_PATTERN + 0.01, "a gun still coming up shoots as from the hip, got " + early);
		player.setStackInHand(Hand.OFF_HAND, GunItem.loaded(Gun.PISTOL));
		tick(1);
		check.accept(!player.hasAttached(ModData.SCOPED), "taking a second gun in the other hand lowers the first");
		Trigger.scope(player, true);
		check.accept(!player.hasAttached(ModData.SCOPED), "a pair can't be aimed");
		player.setStackInHand(Hand.OFF_HAND, ItemStack.EMPTY);
		GunItem.setRounds(player.getMainHandStack(), 0);
		player.getInventory().setStack(9, new ItemStack(Ammo.SHELL.item(), 10));
		Trigger.scope(player, true);
		Trigger.reload(player);
		check.accept(!player.hasAttached(ModData.SCOPED), "reloading lowers it");
		JsonObject aims = json("aim.json");
		for (Gun g : Gun.values()) check.accept(aims.has(g.id) != g.scoped(), g.id + (g.scoped() ? " has a scope and no" : " has") + " sights to aim along");
		for (Gun g : new Gun[]{Gun.SHOTGUN, Gun.CLIP_SHOTGUN, Gun.JUDGE_SHOTGUN}) for (Gun o : Gun.values())
			if (o.stats.pellets() == 1) check.accept(g.stats.climb() > o.stats.climb(), g.id + " turns the view up more than " + o.id);
	}

	private void keys() {
		check.accept(KeyDefaults.of("iris.keybind.reload", 82) != 82 && KeyDefaults.of("keybind.name.EMOTE_WHEEL", 82) != 82, "the keys of other mods on R start out elsewhere");
		check.accept(KeyDefaults.of("key.gunner.reload", 82) == 82 && KeyDefaults.of("iris.keybind.reload", 75) == 75, "Gunner's own stays there, and a key that isn't on R where it is");
	}

	private void akimbo() {
		ItemStack right = new ItemStack(Gun.PISTOL.item()), left = new ItemStack(Gun.PISTOL.item());
		GunItem.setRounds(right, 500);
		GunItem.setRounds(left, 500);
		player.setStackInHand(Hand.MAIN_HAND, right);
		player.setStackInHand(Hand.OFF_HAND, left);
		int shots = shots(120), fromRight = 500 - GunItem.rounds(right), fromLeft = 500 - GunItem.rounds(left);
		check.accept(shots >= 58 && shots <= 64 && Math.abs(fromRight - fromLeft) <= 1, "two pistols take turns and fire twice as fast, got " + fromRight + " and " + fromLeft + " in 120 ticks");
		GunItem.setRounds(right, 0);
		GunItem.setRounds(left, 0);
		player.getInventory().setStack(9, new ItemStack(Ammo.PISTOL.item(), 64));
		check.accept(Trigger.reload(player), "a pair reloads");
		tick(Math.round(Gun.PISTOL.stats.reload() * Tuning.AKIMBO_RELOAD) - 1);
		check.accept(GunItem.rounds(right) == 0, "a pair takes longer to reload than one");
		tick(1);
		check.accept(GunItem.rounds(right) == 12 && GunItem.rounds(left) == 12 && count(Ammo.PISTOL) == 40, "both are loaded together, got " + GunItem.rounds(right) + " and " + GunItem.rounds(left));
		for (Gun a : Gun.values()) for (Gun b : Gun.values()) {
			boolean pair = List.of(Gun.PISTOL, Gun.REVOLVER, Gun.JUDGE_SHOTGUN).containsAll(List.of(a, b));
			if (GunItem.isAkimbo(new ItemStack(a.item()), new ItemStack(b.item())) != pair) check.accept(false, a.id + " and " + b.id + (pair ? " can" : " can't") + " be fired as a pair");
		}
	}

	private ItemStack craft(ItemStack... grid) {
		List<ItemStack> stacks = new ArrayList<>(List.of(grid));
		while (stacks.size() < 9) stacks.add(ItemStack.EMPTY);
		CraftingRecipeInput in = CraftingRecipeInput.create(3, 3, stacks);
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private void silencer() {
		ItemStack gun = Rigs.enchanted(world, Gun.ASSAULT_RIFLE, Enchantments.POWER, 2), silencer = new ItemStack(ModItems.SILENCER);
		GunItem.setRounds(gun, 3);
		gun.setDamage(7);
		ItemStack quiet = craft(gun, silencer);
		check.accept(quiet.isOf(Gun.ASSAULT_RIFLE.item()) && GunItem.isSilenced(quiet) && GunItem.rounds(quiet) == 3 && quiet.getDamage() == 7 && Enchants.level(quiet, Enchantments.POWER) == 2, "a silencer goes on a gun, which keeps all else, got " + quiet);
		check.accept(craft(quiet, silencer).isEmpty() && craft(gun).isEmpty() && craft(gun, silencer, silencer).isEmpty(), "only one goes on");
		CraftingRecipeInput in = CraftingRecipeInput.create(1, 1, List.of(quiet));
		var off = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).orElse(null);
		check.accept(off != null && ItemStack.areEqual(off.value().craft(in, world.getRegistryManager()), gun) && off.value().getRecipeRemainders(in).getFirst().isOf(ModItems.SILENCER), "and comes off again whole");
		for (Gun g : Gun.values()) {
			boolean takes = g != Gun.REVOLVER && g != Gun.JUDGE_SHOTGUN;
			check.accept(craft(new ItemStack(g.item()), silencer).isEmpty() != takes, g.id + (takes ? " takes" : " doesn't take") + " a silencer");
			if (takes) continue;
			ItemStack old = GunItem.loaded(g);
			old.set(ModData.SILENCED, Unit.INSTANCE);
			check.accept(!GunItem.isSilenced(old), g.id + " with a silencer from before is as loud as without");
			CraftingRecipeInput alone = CraftingRecipeInput.create(1, 1, List.of(old));
			var apart = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, alone, world).orElse(null);
			check.accept(apart != null && ItemStack.areEqual(apart.value().craft(alone, world.getRegistryManager()), GunItem.loaded(g)) && apart.value().getRecipeRemainders(alone).getFirst().isOf(ModItems.SILENCER), "and " + g.id + " gives it back");
		}
		for (Gun g : Gun.values()) {
			int heard = g.stats.heard();
			check.accept(ModSounds.shotFrom(g, false, 3) == ModSounds.SHOT.get(g) && ModSounds.shotFrom(g, false, heard - 1) != ModSounds.SHOT.get(g) && ModSounds.shotFrom(g, false, heard - 1) != null && ModSounds.shotFrom(g, false, heard + 1) == null
				&& ModSounds.shotFrom(g, true, 3) == ModSounds.SILENCED && ModSounds.shotFrom(g, true, Tuning.SILENCED_HEARD + 1) == null, g.id + " is heard " + heard + " blocks off, and " + Tuning.SILENCED_HEARD + " with a silencer");
		}
	}

	// ---- enchantments ----------------------------------------------------------------------------------------------

	private RegistryEntry<Enchantment> enchantment(RegistryKey<Enchantment> key) { return world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(key); }

	private void enchantments() {
		for (Gun g : Gun.values()) {
			ItemStack stack = new ItemStack(g.item());
			for (var key : List.of(Enchantments.POWER, Enchantments.PIERCING, Enchantments.UNBREAKING, Enchantments.MENDING, Enchants.BOTTOMLESS_CLIP, Enchants.SHATTERING, Enchants.HEAVY_RECOIL))
				check.accept(stack.canBeEnchantedWith(enchantment(key), EnchantingContext.ACCEPTABLE) && stack.canBeEnchantedWith(enchantment(key), EnchantingContext.PRIMARY), g.id + " takes " + key.getValue());
			check.accept(!stack.canBeEnchantedWith(enchantment(Enchantments.FLAME), EnchantingContext.ACCEPTABLE), g.id + " doesn't take Flame");
		}
		check.accept(!new ItemStack(Items.DIAMOND_SWORD).canBeEnchantedWith(enchantment(Enchants.SHATTERING), EnchantingContext.ACCEPTABLE), "a sword doesn't take Shattering");
		check.accept(!Enchantment.canBeCombined(enchantment(Enchants.BOTTOMLESS_CLIP), enchantment(Enchantments.MENDING)), "Bottomless Clip and Mending exclude each other");

		HuskEntity first = target(3);
		float one = Gun.HUNTING_RIFLE.stats.damage(), power = fire(Rigs.enchanted(world, Gun.HUNTING_RIFLE, Enchantments.POWER, 5)).damage();
		check.accept(near(power, one * 1.4), "Power V adds 40%, got " + power + " for " + one);
		target(5);
		target(7);
		check.accept(fire(GunItem.loaded(Gun.HUNTING_RIFLE)).struck().size() == 1, "a bullet stops in whom it hits");
		List<Shooting.Struck> through = fire(Rigs.enchanted(world, Gun.HUNTING_RIFLE, Enchantments.PIERCING, 1)).struck();
		check.accept(through.size() == 2 && near(through.get(1).damage(), one * Tuning.PIERCED), "Piercing I goes through one and hits the next for " + one * Tuning.PIERCED + ", got " + through);
		check.accept(fire(Rigs.enchanted(world, Gun.HUNTING_RIFLE, Enchantments.PIERCING, 4)).struck().size() == 3, "Piercing IV goes through all three");

		first.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(20);
		float last = fire(GunItem.loaded(Gun.HUNTING_RIFLE)).damage();
		check.accept(last < one * 0.5, "armor works against bullets, got " + last);
		for (int level = 1; level <= 4; level++) {
			float now = fire(Rigs.enchanted(world, Gun.HUNTING_RIFLE, Enchants.SHATTERING, level)).damage();
			check.accept(now > last + 0.5, "Shattering " + level + " does more to armor than the level before, got " + now + " after " + last);
			last = now;
		}

		clear();
		ItemStack bottomless = Rigs.enchanted(world, Gun.SMG, Enchants.BOTTOMLESS_CLIP, 1);
		GunItem.setRounds(bottomless, 0);
		player.setStackInHand(Hand.MAIN_HAND, bottomless);
		check.accept(Trigger.pull(player) == null, "Bottomless Clip still needs rounds");
		player.getInventory().setStack(9, new ItemStack(Ammo.PISTOL.item(), 64));
		int shots = shots(60);
		check.accept(shots >= 40 && count(Ammo.PISTOL) == 64 - shots && !Trigger.isReloading(player), "with Bottomless Clip a submachine gun fires past its 30 rounds, straight from the inventory, got " + shots + " shots and " + count(Ammo.PISTOL) + " rounds left");
	}

	private void recoil() {
		HuskEntity shooter = target(0, 3);
		shooter.setVelocity(Vec3d.ZERO);
		Shooting.fire(shooter, GunItem.loaded(Gun.SHOTGUN), Hand.MAIN_HAND, EAST, 0, Shooting.UNSCOPED);
		check.accept(shooter.getVelocity().equals(Vec3d.ZERO), "a plain shot pushes nobody back");
		Shooting.fire(shooter, Rigs.enchanted(world, Gun.SHOTGUN, Enchants.HEAVY_RECOIL, 1), Hand.MAIN_HAND, EAST, 0, Shooting.UNSCOPED);
		check.accept(near(shooter.getVelocity().x, -Gun.SHOTGUN.stats.kick()), "Heavy Recoil I pushes back by " + Gun.SHOTGUN.stats.kick() + ", got " + shooter.getVelocity());
		Vec3d v = Vec3d.ZERO;
		for (int i = 0; i < 50; i++) v = Shooting.pushed(v, new Vec3d(0, 0.5, 0));
		check.accept(near(v.y, Tuning.RECOIL_SPEED), "no push goes faster than " + Tuning.RECOIL_SPEED + ", got " + v.y);
		for (Gun g : new Gun[]{Gun.SMG, Gun.ASSAULT_RIFLE, Gun.AK_RIFLE, Gun.LIGHT_MACHINE_GUN}) {
			double y = 0, speed = 0, next = 0;
			for (int t = 0; t < 60; t++) {
				if (t >= next) { speed = Shooting.pushed(new Vec3d(0, speed, 0), new Vec3d(0, g.stats.kick() * 3, 0)).y; next += g.stats.interval(); }
				y += speed;
				speed = (speed - 0.08) * 0.98;
			}
			check.accept(y > 5, "three seconds of " + g.id + " with Heavy Recoil III, fired down, lifts you, got " + y);
		}
		player.fallDistance = 30;
		Shooting.fire(player, Rigs.enchanted(world, Gun.SHOTGUN, Enchants.HEAVY_RECOIL, 3), Hand.MAIN_HAND, new Vec3d(0, -1, 0), 0, Shooting.UNSCOPED);
		check.accept(player.fallDistance < 1, "a fall it has stopped doesn't hurt, got " + player.fallDistance);
		player.fallDistance = 0;
	}

	private void grenades() {
		BlockPos lo = here.add(4, -1, -3), hi = here.add(12, 4, 3);
		try {
			for (boolean impact : new boolean[]{false, true}) {
				for (BlockPos p : BlockPos.iterate(lo, hi)) {
					boolean shell = p.getX() == lo.getX() || p.getX() == hi.getX() || p.getY() == lo.getY() || p.getY() == hi.getY() || p.getZ() == lo.getZ() || p.getZ() == hi.getZ();
					world.setBlockState(p, (shell ? Blocks.GLASS : Blocks.AIR).getDefaultState(), Block.NOTIFY_LISTENERS);
				}
				world.setBlockState(here.add(8, 0, 2), Blocks.TORCH.getDefaultState(), Block.NOTIFY_LISTENERS);
				HuskEntity near = target(9), far = target(11, 2);
				var stand = EntityType.ARMOR_STAND.create(world, SpawnReason.COMMAND);
				stand.refreshPositionAndAngles(here.getX() + 7.5, here.getY(), here.getZ() - 1.5, 0, 0);
				world.spawnEntity(stand);
				ItemEntity item = new ItemEntity(world, here.getX() + 7.5, here.getY(), here.getZ() + 0.5, new ItemStack(Items.DIAMOND));
				world.spawnEntity(item);
				GrenadeEntity grenade = new GrenadeEntity(world, here.getX() + 8, here.getY() + 2, here.getZ() + 0.5, new ItemStack(impact ? ModItems.IMPACT_GRENADE : ModItems.FRAG_GRENADE));
				world.spawnEntity(grenade);
				String name = impact ? "an impact grenade" : "a frag grenade";
				int lasted = 0;
				while (!grenade.isRemoved() && lasted < 200) { grenade.tick(); lasted++; }
				check.accept(impact ? lasted < 30 : lasted == Tuning.FRAG_FUSE, name + (impact ? " goes off where it lands" : " goes off after " + Tuning.FRAG_FUSE + " ticks") + ", got " + lasted);
				float a = near.getMaxHealth() - near.getHealth(), b = far.getMaxHealth() - far.getHealth(), most = impact ? Tuning.IMPACT_DAMAGE : Tuning.FRAG_DAMAGE;
				check.accept(a > most * 0.3 && a <= most && a > b, name + " hurts the nearer more, got " + a + " and " + b);
				check.accept(!stand.isRemoved() && !item.isRemoved(), name + " leaves armor stands and items alone");
				int glass = 0;
				for (BlockPos p : BlockPos.iterate(lo, hi)) if (world.getBlockState(p).isOf(Blocks.GLASS)) glass++;
				check.accept(glass == 9 * 6 * 7 - 7 * 4 * 5 && world.getBlockState(here.add(8, 0, 2)).isOf(Blocks.TORCH), name + " breaks no block, " + glass + " of 238 glass left");
				clear();
			}
		} finally { for (BlockPos p : BlockPos.iterate(lo, hi)) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE); }
	}

	// ---- mobs and players ------------------------------------------------------------------------------------------

	private void mobs() {
		HuskEntity shooter = target(4), victim = target(14);
		ItemStack empty = new ItemStack(Gun.HUNTING_RIFLE.item());
		shooter.equipStack(EquipmentSlot.MAINHAND, empty);
		Shooting.Result r = Shooting.fireAt(shooter, empty, victim, 0);
		check.accept(r.struck().size() == 1 && r.struck().getFirst().target() == victim && near(r.damage(), Gun.HUNTING_RIFLE.stats.damage()), "a mob shoots without rounds, got " + r.struck());
		check.accept(GunItem.rounds(empty) == 0 && empty.getDamage() == 0 && shooter.getHealth() == shooter.getMaxHealth(), "which neither wears its gun nor hurts itself");
		check.accept(victim.getAttacker() == shooter, "and is who did it");
		int hits = 0;
		for (int i = 0; i < 100; i++) hits += Shooting.fireAt(shooter, empty, victim, 12).struck().size();
		check.accept(hits > 2 && hits < 80, "a clumsy one hits now and then, got " + hits + " of 100");
	}

	private void firstGun() {
		ServerWorld overworld = world.getServer().getOverworld();
		Long anyone = overworld.getAttached(ModData.ARMED_SINCE), own = player.getAttached(ModData.ARMED_SINCE);
		try {
			overworld.removeAttached(ModData.ARMED_SINCE);
			Arsenal.forget(player);
			player.getInventory().setStack(20, new ItemStack(ModItems.PARTS.getFirst()));
			player.getInventory().updateItems();
			check.accept(!Arsenal.hasHadGun(player) && Arsenal.since(player) == -1 && !Arsenal.anyoneHasHadGun(world.getServer()), "a part of a gun isn't one");
			player.getInventory().setStack(21, new ItemStack(Gun.PISTOL.item()));
			player.getInventory().updateItems();
			player.getInventory().clear();
			check.accept(Arsenal.hasHadGun(player) && Arsenal.since(player) == overworld.getTime() && Arsenal.anyoneHasHadGun(world.getServer()), "a gun in the inventory is remembered after it is gone");
		} finally {
			player.setAttached(ModData.ARMED_SINCE, own);
			overworld.setAttached(ModData.ARMED_SINCE, anyone);
		}
	}

	// ---- things ----------------------------------------------------------------------------------------------------

	private static ItemStack first(Optional<Ingredient> i) { return i.map(x -> new ItemStack(x.getMatchingItems().findFirst().orElseThrow())).orElse(ItemStack.EMPTY); }

	private void recipes() {
		var manager = world.getRecipeManager();
		var registries = world.getRegistryManager();
		List<Item> made = new ArrayList<>();
		for (RecipeEntry<?> e : manager.values()) {
			if (!e.id().getValue().getNamespace().equals(Gunner.MOD_ID)) continue;
			String name = e.id().getValue().getPath();
			if (e.value() instanceof MachiningRecipe m) {
				for (var layout : m.layouts()) {
					List<ItemStack> grid = new ArrayList<>();
					for (int i = 0; i < 8; i++) grid.add(first(Optional.ofNullable(layout.get(i))));
					MachiningInput in = new MachiningInput(grid);
					check.accept(manager.getFirstMatch(ModRecipes.MACHINING, in, world).filter(r -> r.id().equals(e.id())).isPresent(), "nothing else is machined from what " + name + " is");
				}
				made.add(m.result().getItem());
			} else if (e.value() instanceof ShapedRecipe s) {
				CraftingRecipeInput in = CraftingRecipeInput.create(s.getWidth(), s.getHeight(), s.getIngredients().stream().map(Selftest::first).toList());
				ItemStack out = manager.getFirstMatch(RecipeType.CRAFTING, in, world).map(r -> r.value().craft(in, registries)).orElse(ItemStack.EMPTY);
				check.accept(ItemStack.areEqual(out, s.craft(in, registries)) && !out.isEmpty(), name + " makes what it says, got " + out);
				made.add(out.getItem());
			} else if (e.value() instanceof net.minecraft.recipe.ShapelessRecipe s) {
				ItemStack out = craft(s.getIngredientPlacement().getIngredients().stream().map(i -> first(Optional.of(i))).toArray(ItemStack[]::new));
				check.accept(!out.isEmpty() && Registries.ITEM.getId(out.getItem()).getNamespace().equals(Gunner.MOD_ID), name + " makes something of Gunner's, got " + out);
				made.add(out.getItem());
			}
		}
		for (Item i : ModItems.PARTS) check.accept(made.contains(i), i + " can be made");
		for (Item i : ModItems.AMMO.values()) check.accept(made.contains(i), i + " can be made");
		for (Item i : ModItems.GUNS.values()) check.accept(made.contains(i), i + " can be made");
		for (Item i : ModItems.ARMOR.values()) check.accept(made.contains(i), i + " can be made");
		for (Item i : List.of(ModItems.SILENCER, ModItems.AMMUNITION_SATCHEL, ModItems.BALLISTIC_FABRIC, ModItems.LEAD_BULLETS, ModItems.COPPER_CASINGS, ModItems.FRAG_GRENADE, ModItems.IMPACT_GRENADE, ModItems.LEAD_INGOT, ModItems.LEAD_NUGGET)) check.accept(made.contains(i), i + " can be made");
		for (var in : Map.of(ModItems.LEAD_INGOT, 1, ModItems.RAW_LEAD, 2).entrySet()) {
			SingleStackRecipeInput input = new SingleStackRecipeInput(new ItemStack(in.getKey()));
			ItemStack out = manager.getFirstMatch(ModRecipes.GRINDING, input, world).map(r -> r.value().craft(input, registries)).orElse(ItemStack.EMPTY);
			check.accept(out.isOf(ModItems.LEAD_DUST) && out.getCount() == in.getValue(), in.getKey() + " grinds to " + in.getValue() + " lead dust, got " + out);
		}
		for (Item i : List.of(ModItems.RAW_LEAD, ModItems.LEAD_DUST, ModBlocks.LEAD_ORE.asItem(), ModBlocks.DEEPSLATE_LEAD_ORE.asItem())) {
			SingleStackRecipeInput input = new SingleStackRecipeInput(new ItemStack(i));
			check.accept(manager.getFirstMatch(RecipeType.SMELTING, input, world).map(r -> r.value().craft(input, registries).isOf(ModItems.LEAD_INGOT)).orElse(false)
				&& manager.getFirstMatch(RecipeType.BLASTING, input, world).map(r -> r.value().craft(input, registries).isOf(ModItems.LEAD_INGOT)).orElse(false), i + " smelts and blasts to a lead ingot");
		}
		var unlock = world.getServer().getAdvancementLoader().get(Gunner.id("unlock_recipes"));
		check.accept(unlock != null && unlock.value().rewards().recipes().stream().allMatch(k -> manager.get(k).isPresent()) && !unlock.value().rewards().recipes().isEmpty(), "every recipe that is unlocked exists");
	}

	private void lead() {
		var pick = new ItemStack(Items.STONE_PICKAXE);
		for (Block b : List.of(ModBlocks.LEAD_ORE, ModBlocks.DEEPSLATE_LEAD_ORE, ModBlocks.LEAD_BLOCK)) {
			check.accept(b.getDefaultState().isToolRequired() && pick.isSuitableFor(b.getDefaultState()) && !new ItemStack(Items.WOODEN_PICKAXE).isSuitableFor(b.getDefaultState()), b + " needs a stone pickaxe");
			List<ItemStack> drops = Block.getDroppedStacks(b.getDefaultState(), world, here, null, null, pick);
			check.accept(drops.size() == 1 && drops.getFirst().isOf(b == ModBlocks.LEAD_BLOCK ? ModBlocks.LEAD_BLOCK.asItem() : ModItems.RAW_LEAD), b + " drops what it should, got " + drops);
		}
		var placed = world.getRegistryManager().getOrThrow(RegistryKeys.PLACED_FEATURE).getOptional(ModWorld.LEAD_ORE).orElse(null);
		if (placed == null) { check.accept(false, "there is a lead ore feature"); return; }
		var steps = world.getBiome(world.getSpawnPos()).value().getGenerationSettings().getFeatures();
		check.accept(steps.get(GenerationStep.Feature.UNDERGROUND_ORES.ordinal()).contains(placed), "the biome at spawn has lead ore");
		BlockPos center = here.add(30, 0, 24), lo = center.add(-7, -6, -7), hi = center.add(7, 6, 7);
		int stone = 0, deep = 0;
		try {
			for (long seed = 1; seed <= 6; seed++) {
				for (BlockPos p : BlockPos.iterate(lo, hi)) world.setBlockState(p, (p.getY() < center.getY() ? Blocks.DEEPSLATE : Blocks.STONE).getDefaultState(), Block.NOTIFY_LISTENERS);
				placed.value().feature().value().generate(world, world.getChunkManager().getChunkGenerator(), Random.create(seed), center);
				for (BlockPos p : BlockPos.iterate(lo, hi)) {
					if (world.getBlockState(p).isOf(ModBlocks.LEAD_ORE)) stone++;
					if (world.getBlockState(p).isOf(ModBlocks.DEEPSLATE_LEAD_ORE)) deep++;
				}
			}
		} finally { for (BlockPos p : BlockPos.iterate(lo, hi)) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS); }
		check.accept(stone > 0 && deep > 0 && stone + deep >= 12, "veins of lead form in stone and in deepslate, got " + stone + " and " + deep + " in six");
	}

	private void loot() {
		var context = new LootWorldContext.Builder(world).add(LootContextParameters.ORIGIN, here.toCenterPos()).build(LootContextTypes.CHEST);
		for (String name : List.of("supplies/gun", "supplies/fine_gun", "supplies/ammo")) {
			LootTable table = world.getServer().getReloadableRegistries().getLootTable(RegistryKey.of(RegistryKeys.LOOT_TABLE, Gunner.id(name)));
			List<ItemStack> got = table.generateLoot(context);
			check.accept(got.size() == 1 && (name.endsWith("gun") ? Gun.of(got.getFirst()) != null  : ModItems.AMMO.containsValue(got.getFirst().getItem())), "the loot table " + name + " gives one, got " + got);
		}
	}

	private void rigs() {
		Map<String, Integer> husks = new java.util.HashMap<>(Map.of("range", 5, "sniper", 5, "shotgun", 6, "akimbo", 5, "silencer", 1, "enchants", 7, "grenades", 4, "models", 11, "aim", 3, "projectiles", 3));
		husks.put("armor", 4);
		husks.put("satchel", 1);
		husks.put("movement", 3);
		husks.put("dragon", 1);
		for (String name : Rigs.NAMES) {
			ready();
			try {
				Rigs.build(player, name);
				int got = world.getEntitiesByType(EntityType.HUSK, new Box(here).expand(80, 12, 12), e -> true).size();
				if (name.startsWith("armed_")) {
					var armed = world.getEntitiesByClass(MobEntity.class, new Box(here).expand(80, 12, 12), e -> true);
					check.accept(armed.size() == 1 && MobGuns.suiting(armed.getFirst().getType()).contains(Gun.of(armed.getFirst().getMainHandStack())), "the " + name + " rig has one, with a gun that suits it, got " + armed);
				} else if (name.equals("doglins")) check.accept(world.getEntitiesByClass(Doglin.class, new Box(here).expand(80, 12, 12), e -> true).size() == 3, "the doglins rig has three");
				else check.accept(husks.getOrDefault(name, 0) == got, "the " + name + " rig has " + husks.getOrDefault(name, 0) + " targets, got " + got);
				if (name.equals("models")) check.accept(world.getEntitiesByType(EntityType.ITEM_FRAME, new Box(here).expand(12), e -> Gun.of(e.getHeldItemStack()) != null).size() == Gun.values().length, "and every gun in a frame");
				check.accept(!player.getInventory().isEmpty() || name.equals("models"), "the " + name + " rig gives something");
			} finally {
				clear();
				for (BlockPos p : BlockPos.iterate(here.add(-1, -4, -11), here.add(66, 4, 11))) if (!world.getBlockState(p).isAir()) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			}
		}
		clear();
	}

	private static JsonObject json(String path) {
		try (InputStream in = Selftest.class.getResourceAsStream("/assets/gunner/" + path)) {
			return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
	}

	/** What only a client would complain of. */
	private void assets() {
		JsonObject lang = json("lang/en_us.json"), sounds = json("sounds.json");
		check.accept(lang.get("death.attack.gunner.bullet").getAsString().contains("%2$s"), "whoever is shot is told by whom");
		for (Item i : Registries.ITEM) {
			var id = Registries.ITEM.getId(i);
			if (!id.getNamespace().equals(Gunner.MOD_ID)) continue;
			check.accept(lang.has(i.getTranslationKey()), i.getTranslationKey() + " has a name");
			JsonObject item = json("items/" + id.getPath() + ".json");
			check.accept(item != null, id + " has an item definition");
			if (item == null) continue;
			List<String> models = new ArrayList<>();
			JsonObject m = item.getAsJsonObject("model");
			if (m.has("model")) models.add(m.get("model").getAsString());
			else for (String on : List.of("on_true", "on_false")) models.add(m.getAsJsonObject(on).get("model").getAsString());
			for (String model : models) {
				if (model.startsWith("minecraft:")) continue;
				JsonObject found = json("models/" + model.replace("gunner:", "") + ".json");
				check.accept(found != null, model + " exists");
				if (found != null) for (var t : found.getAsJsonObject("textures").entrySet())
					check.accept(Selftest.class.getResource("/assets/gunner/textures/" + t.getValue().getAsString().replace("gunner:", "") + ".png") != null, t.getValue() + " of " + model + " exists");
			}
		}
		for (var e : Registries.SOUND_EVENT.getIds()) {
			if (!e.getNamespace().equals(Gunner.MOD_ID)) continue;
			JsonObject s = sounds.getAsJsonObject(e.getPath());
			if (s != null) for (var sound : s.getAsJsonArray("sounds")) // either a file of ours or, for a Doglin, one of vanilla's events
				check.accept(sound.isJsonObject() ? sound.getAsJsonObject().get("name").getAsString().startsWith("minecraft:entity.wolf.") : Selftest.class.getResource("/assets/gunner/sounds/" + sound.getAsString().replace("gunner:", "") + ".ogg") != null, e + " has a sound");
			check.accept(s != null, e + " is in sounds.json");
			if (s != null && s.has("subtitle")) check.accept(lang.has(s.get("subtitle").getAsString()), e + " has a subtitle");
		}
		for (String key : List.of("entity.gunner.grenade", "entity.gunner.doglin", "message.gunner.wave.0", "message.gunner.wave.1", "message.gunner.wave.2", "container.gunner.ammo_crate", "container.gunner.weapon_crate", "book.gunner.poems.outpost", "enchantment.gunner.bottomless_clip", "enchantment.gunner.shattering", "enchantment.gunner.heavy_recoil", "death.attack.gunner.bullet", "death.attack.gunner.bullet.item",
			"death.attack.gunner.bullet.player", "death.attack.gunner.grenade", "death.attack.gunner.grenade.player", "death.attack.gunner.headshot", "key.gunner.fire", "key.gunner.scope", "key.gunner.reload", "key.categories.gunner", "itemGroup.gunner"))
			check.accept(lang.has(key), key + " is in the language file");
	}
}
