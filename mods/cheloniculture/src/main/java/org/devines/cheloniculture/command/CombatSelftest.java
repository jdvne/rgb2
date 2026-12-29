package org.devines.cheloniculture.command;

import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.behavior.Combat;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.behavior.Roles;
import org.devines.cheloniculture.behavior.TurtleBrain;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** The combat rules from the combat-AI playtest: who turtles go for, how hard they hit, and how much they shrug off. */
final class CombatSelftest {
	private static final List<net.minecraft.entity.Entity> SPAWNED = new ArrayList<>();

	static void run(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		stats(check);
		Difficulty was = world.getDifficulty();
		world.getServer().setDifficulty(Difficulty.NORMAL, true);
		BlockPos arena = at.up(70);
		for (BlockPos p : BlockPos.iterate(arena.add(-10, -1, -10), arena.add(10, -1, 10))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		try {
			targets(world, Vec3d.ofBottomCenter(arena), check);
			retaliation(world, Vec3d.ofBottomCenter(arena), check);
			light(world, Vec3d.ofBottomCenter(arena), check);
			climbing(world, arena, check);
			rigs(world, arena.up(12), check);
			shelter(world, arena, check);
			knight(world, Vec3d.ofBottomCenter(arena), check);
			beam(world, Vec3d.ofBottomCenter(arena), check);
			infect(world, Vec3d.ofBottomCenter(arena), check);
		} finally {
			SPAWNED.forEach(e -> e.discard());
			SPAWNED.clear();
			ChelonicultureCommand.clearBox(world, arena.add(-10, -1, -10), arena.add(10, 6, 10));
			world.getServer().setDifficulty(was, true);
		}
	}

	private static void stats(BiConsumer<Boolean, String> check) {
		Genome strongest = genome(TurtleTypes.WITHER, Gene.MAX_LEVEL, Trait.LETHAL);
		check.accept(Roles.damage(TurtleTypes.WITHER) <= 3 && Roles.WITHER_TICKS <= 60, "wither turtles bite softly");
		check.accept(Roles.hit(TurtleTypes.WITHER, strongest) <= Roles.WITHER_MAX_HIT, "a maxed lethal wither turtle still hits for at most " + Roles.WITHER_MAX_HIT);
		check.accept(Roles.hit(TurtleTypes.KNIGHT, genome(TurtleTypes.KNIGHT, Gene.MAX_LEVEL, Trait.LETHAL)) > Roles.WITHER_MAX_HIT, "the cap is the wither turtle's alone");
		// armor follows the material, as a small buff below the knights
		TurtleType[] harder = {TurtleTypes.GREEN, TurtleTypes.WOODEN, TurtleTypes.STONE, TurtleTypes.IRON, TurtleTypes.DIAMOND, TurtleTypes.OBSIDIAN, TurtleTypes.KNIGHT};
		for (int i = 1; i < harder.length; i++) {
			check.accept(Roles.armor(harder[i - 1]) < Roles.armor(harder[i]), "armor: " + harder[i - 1].id() + " < " + harder[i].id());
		}
		check.accept(Roles.armor(TurtleTypes.GREEN) == 0 && Roles.armor(TurtleTypes.OBSIDIAN) <= 8, "mineral armor stays a small buff");
		check.accept(Roles.damageTaken(TurtleTypes.KNIGHT) < 1 && Roles.damageTaken(TurtleTypes.WINGED_KNIGHT) < 1 && Roles.damageTaken(TurtleTypes.GREEN) == 1, "knights have built-in damage reduction");
		check.accept(Roles.beam(TurtleTypes.GUARDIAN) && !Roles.ranged(TurtleTypes.GUARDIAN), "guardian turtles fire a beam");
		check.accept(!TurtleBrain.followsByAir(TurtleTypes.MISSILE) && TurtleBrain.followsByAir(TurtleTypes.WINGED_RANGER), "missile turtles walk after their owner");
	}

	private static void targets(ServerWorld world, Vec3d here, BiConsumer<Boolean, String> check) {
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		player.refreshPositionAndAngles(here.x, here.y + 30, here.z, 0, 0); // well out of everyone's sight

		var pig = spawn(world, EntityType.PIG, here.add(3, 0, 0));
		TurtleEntity bystander = turtle(world, TurtleTypes.GREEN, here.add(-1, 0, 1));
		TurtleEntity hostile = turtle(world, TurtleTypes.HOSTILE, here);
		check.accept(TurtleBrain.pickTarget(hostile) == pig, "a hostile turtle goes for any mob, not just players");
		pig.discard();
		check.accept(TurtleBrain.pickTarget(hostile) == null, "...but leaves other turtles alone");
		hostile.discard();

		pig = spawn(world, EntityType.PIG, here.add(2, 0, 0));
		TurtleEntity creeper = turtle(world, TurtleTypes.CREEPER, here);
		check.accept(TurtleBrain.pickTarget(creeper) == null, "other hostile types go for players only");
		creeper.discard();
		TurtleEntity undead = turtle(world, TurtleTypes.UNDEAD, here);
		check.accept(TurtleBrain.pickTarget(undead) == null, "an undead turtle ignores pigs");
		var villager = spawn(world, EntityType.VILLAGER, here.add(0, 0, 4));
		check.accept(TurtleBrain.pickTarget(undead) == villager, "an undead turtle hunts villagers like a zombie");
		villager.discard();
		undead.discard();

		// the Hostile gene works from birth (hatched wild babies carry it)
		TurtleEntity baby = turtle(world, TurtleTypes.GREEN, here.add(0, 0, -1));
		TurtleHooks.setGenome(baby, genome(TurtleTypes.GREEN, 5, Trait.HOSTILE));
		baby.setBreedingAge(-24000);
		check.accept(baby.isBaby() && TurtleBrain.pickTarget(baby) != null, "a baby with the Hostile gene attacks");
		TurtleHooks.setGenome(baby, genome(TurtleTypes.GREEN, 5));
		check.accept(TurtleBrain.pickTarget(baby) == null, "a plain baby does not");
		baby.discard();

		// a Neutral turtle holds a grudge, and its neighbors take it up
		TurtleEntity neutral = turtle(world, TurtleTypes.NEUTRAL, here), friend = turtle(world, TurtleTypes.NEUTRAL, here.add(-2, 0, 0));
		check.accept(TurtleBrain.pickTarget(neutral) == null, "a neutral turtle starts peaceful");
		neutral.damage(world, world.getDamageSources().mobAttack(pig), 1);
		check.accept(TurtleBrain.pickTarget(neutral) == pig, "a hit neutral turtle turns on its attacker");
		check.accept(TurtleBrain.pickTarget(friend) == pig, "and the neutral turtles near it join in");
		check.accept(TurtleBrain.pickTarget(bystander) == null, "but not other types");
		Combat.forgive(neutral);
		Combat.forgive(friend);
		neutral.discard();
		friend.discard();

		// a missile turtle takes its owner's arrows as orders
		TurtleEntity missile = turtle(world, TurtleTypes.MISSILE, here);
		Loyalty.tame(missile, player.getUuid());
		check.accept(TurtleBrain.pickTarget(missile) == null, "a tamed missile waits for orders");
		pig.damage(world, world.getDamageSources().create(DamageTypes.ARROW, player), 1);
		check.accept(TurtleBrain.pickTarget(missile) == pig, "the owner's arrow counts as an order");

		// and the dragon, hit through one of its parts
		EnderDragonEntity dragon = spawn(world, EntityType.ENDER_DRAGON, here.add(0, 12, 8));
		dragon.getBodyParts()[0].damage(world, world.getDamageSources().playerAttack(player), 2);
		check.accept(TurtleBrain.pickTarget(missile) == dragon, "punching the dragon sends a missile turtle at it");
		float before = dragon.getHealth();
		dragon.timeUntilRegen = 0;
		dragon.damage(world, world.getDamageSources().create(DamageTypes.MOB_ATTACK, missile, player), 2);
		check.accept(dragon.getHealth() < before, "a turtle striking in its owner's name hurts the dragon");
		dragon.discard();
		missile.discard();
		pig.discard();

		// fear
		var cat = spawn(world, EntityType.CAT, here.add(4, 0, 0));
		var wolf = spawn(world, EntityType.WOLF, here.add(-4, 0, 0));
		check.accept(Combat.fears(TurtleTypes.CREEPER, cat) && !Combat.fears(TurtleTypes.CREEPER, wolf), "creeper turtles fear cats");
		check.accept(Combat.fears(TurtleTypes.WITHER, wolf) && !Combat.fears(TurtleTypes.WITHER, cat), "wither turtles fear wolves");
		check.accept(!Combat.fears(TurtleTypes.GREEN, cat), "other turtles fear neither");
		cat.discard();
		wolf.discard();
		bystander.discard();
	}

	/** Types that attack some things on sight fight back against everything else (issue #20). */
	private static void retaliation(ServerWorld world, Vec3d here, BiConsumer<Boolean, String> check) {
		// Noah's example: it hunts the trader, and the trader's llama spits at it
		var trader = spawn(world, EntityType.WANDERING_TRADER, here.add(0, 0, 5));
		var llama = spawn(world, EntityType.TRADER_LLAMA, here.add(4, 0, 0));
		TurtleEntity undead = turtle(world, TurtleTypes.UNDEAD, here);
		check.accept(TurtleBrain.pickTarget(undead) == trader, "an undead turtle hunts the wandering trader, not its llama");
		var spit = new net.minecraft.entity.projectile.LlamaSpitEntity(world, llama);
		undead.damage(world, world.getDamageSources().spit(spit, llama), 1);
		check.accept(TurtleBrain.pickTarget(undead) == llama, "...until the llama spits at it");
		Combat.forgive(undead);
		check.accept(TurtleBrain.pickTarget(undead) == trader, "once it has forgotten, it is back to the trader");
		trader.discard();
		llama.discard();
		undead.discard();

		// every hostile type, bite and arrow alike, and even on Peaceful, where they hunt nobody
		var pig = spawn(world, EntityType.PIG, here.add(3, 0, 0));
		for (TurtleType type : TurtleTypes.all()) {
			if (!Roles.hostile(type)) continue;
			TurtleEntity t = turtle(world, type, here), friend = turtle(world, type, here.add(0, 0, -3));
			if (type != TurtleTypes.HOSTILE) check.accept(TurtleBrain.pickTarget(t) == null, type.id() + " leaves a pig alone");
			t.damage(world, world.getDamageSources().create(DamageTypes.ARROW, new net.minecraft.entity.projectile.ArrowEntity(EntityType.ARROW, world), pig), 1);
			check.accept(TurtleBrain.pickTarget(t) == pig, type.id() + " fights back when shot");
			if (type != TurtleTypes.HOSTILE) check.accept(TurtleBrain.pickTarget(friend) == null, "...on its own: another " + type.id() + " stays out of it");
			world.getServer().setDifficulty(Difficulty.PEACEFUL, true);
			check.accept(TurtleBrain.pickTarget(t) == pig, type.id() + " fights back on Peaceful too");
			world.getServer().setDifficulty(Difficulty.NORMAL, true);
			// the temper genes still rule: Passive never fights
			TurtleHooks.setGenome(t, genome(type, 5, Trait.PASSIVE));
			check.accept(TurtleBrain.pickTarget(t) == null, "a passive " + type.id() + " never does");
			t.damage(world, world.getDamageSources().mobAttack(pig), 2);
			check.accept(TurtleBrain.pickTarget(t) == null, "...however often it is hit");
			t.discard();
			friend.discard();
		}

		// other turtles are left alone (issue #7) unless they start it
		TurtleEntity hostile = turtle(world, TurtleTypes.MONSTER, here), knight = turtle(world, TurtleTypes.KNIGHT, here.add(2, 0, 0));
		check.accept(TurtleBrain.pickTarget(hostile) == null, "a hostile type leaves a knight turtle alone");
		hostile.damage(world, world.getDamageSources().mobAttack(knight), 1);
		check.accept(TurtleBrain.pickTarget(hostile) == knight, "...unless the knight hits it first");
		Combat.forgive(hostile);
		hostile.timeUntilRegen = 0;
		org.devines.cheloniculture.behavior.Duel.start(hostile, knight);
		hostile.damage(world, world.getDamageSources().mobAttack(knight), 1);
		org.devines.cheloniculture.behavior.Duel.stop(hostile);
		check.accept(TurtleBrain.pickTarget(hostile) == null, "a duel leaves no grudge once it is stopped");
		hostile.discard();
		knight.discard();

		// and types that are not hostile are as they were
		TurtleEntity green = turtle(world, TurtleTypes.GREEN, here);
		green.damage(world, world.getDamageSources().mobAttack(pig), 1);
		check.accept(TurtleBrain.pickTarget(green) == null, "a plain turtle still does not fight back");
		TurtleHooks.setGenome(green, genome(TurtleTypes.GREEN, 5, Trait.HOSTILE));
		TurtleEntity other = turtle(world, TurtleTypes.KNIGHT, here.add(1, 0, 1));
		pig.discard();
		check.accept(TurtleBrain.pickTarget(green) == null, "the Hostile gene leaves turtles alone");
		green.timeUntilRegen = 0;
		green.damage(world, world.getDamageSources().mobAttack(other), 1);
		check.accept(TurtleBrain.pickTarget(green) == other, "...but fights back against one");
		green.discard();
		other.discard();
	}

	/** An arthropod turtle is neutral by day and hostile at night, like a spider, unless a temper gene says otherwise (issue #14). */
	private static void light(ServerWorld world, Vec3d here, BiConsumer<Boolean, String> check) {
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		var mode = player.interactionManager.getGameMode();
		player.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
		long time = world.getTimeOfDay();
		float rain = world.getRainGradient(1), thunder = world.getThunderGradient(1);
		world.setRainGradient(0);
		world.setThunderGradient(0);
		var pig = spawn(world, EntityType.PIG, here.add(3, 0, 0));
		TurtleEntity t = turtle(world, TurtleTypes.ARTHROPOD, here), monster = turtle(world, TurtleTypes.MONSTER, here.add(0, 0, 3));
		try {
			for (boolean night : new boolean[] {false, true}) {
				world.setTimeOfDay(night ? 18000 : 6000);
				world.calculateAmbientDarkness();
				String when = night ? " at night" : " by day";
				TurtleHooks.setGenome(t, genome(TurtleTypes.ARTHROPOD, 5));
				check.accept(TurtleBrain.hunts(t, player) == night, "an arthropod turtle " + (night ? "hunts players" : "leaves players alone") + when + ", brightness " + t.getBrightnessAtEyes());
				check.accept(TurtleBrain.hunts(monster, player), "a monster turtle hunts players" + when);
				t.timeUntilRegen = 0;
				t.damage(world, world.getDamageSources().mobAttack(pig), 0.5f);
				check.accept(TurtleBrain.pickTarget(t) == pig, "an arthropod turtle fights back" + when);
				Combat.forgive(t);
				check.accept(TurtleBrain.pickTarget(t) == null, "...and lets it go once it has forgotten" + when);
				TurtleHooks.setGenome(t, genome(TurtleTypes.ARTHROPOD, 5, Trait.HOSTILE));
				check.accept(TurtleBrain.hunts(t, player) && TurtleBrain.pickTarget(t) == pig, "with the Hostile gene it attacks everything" + when);
				for (Trait calm : List.of(Trait.NEUTRAL, Trait.PASSIVE)) {
					TurtleHooks.setGenome(t, genome(TurtleTypes.ARTHROPOD, 5, calm));
					check.accept(!TurtleBrain.hunts(t, player), "with the " + calm + " gene it hunts nobody" + when);
				}
				TurtleHooks.setGenome(t, genome(TurtleTypes.ARTHROPOD, 5, Trait.HOSTILE, Trait.PASSIVE));
				check.accept(TurtleBrain.hunts(t, player) == night, "with genes that cancel out it is back to its default" + when);
			}
		} finally {
			world.setTimeOfDay(time);
			world.setRainGradient(rain);
			world.setThunderGradient(thunder);
			world.calculateAmbientDarkness();
			player.changeGameMode(mode);
			t.discard();
			monster.discard();
			pig.discard();
		}
	}

	/** An arthropod turtle goes up a wall after its target; one that can't climb stays down. */
	private static void climbing(ServerWorld world, BlockPos arena, BiConsumer<Boolean, String> check) {
		check.accept(Roles.climbs(TurtleTypes.ARTHROPOD) && !Roles.climbs(TurtleTypes.MONSTER), "arthropod turtles climb, monster ones don't");
		for (BlockPos p : BlockPos.iterate(arena.add(3, 0, -3), arena.add(8, 3, 3))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		for (TurtleType type : List.of(TurtleTypes.ARTHROPOD, TurtleTypes.MONSTER)) {
			var pig = spawn(world, EntityType.PIG, Vec3d.ofBottomCenter(arena.add(5, 4, 0)));
			pig.setAiDisabled(true);
			TurtleEntity t = turtle(world, type, Vec3d.ofBottomCenter(arena.add(-2, 0, 0)));
			t.damage(world, world.getDamageSources().mobAttack(pig), 1);
			int ticks = 0;
			for (; ticks < 400 && pig.getHealth() == pig.getMaxHealth(); ticks++) {
				t.age++;
				t.tick();
			}
			boolean up = t.getY() >= arena.getY() + 3 && pig.getHealth() < pig.getMaxHealth();
			check.accept(up == Roles.climbs(type), type.id() + (up ? " got up a 4 block wall and bit in " + ticks + " ticks" : " stayed at the foot of the wall, at " + t.getPos()));
			t.discard();
			pig.discard();
		}
		for (BlockPos p : BlockPos.iterate(arena.add(3, 0, -3), arena.add(8, 3, 3))) world.setBlockState(p, Blocks.AIR.getDefaultState());
	}

	/** The testers' rigs, through the real commands: the llama does spit and is bitten for it, and the climber gets up its wall. */
	private static void rigs(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		var box = new net.minecraft.util.math.Box(at).expand(14, 10, 14);
		var server = world.getServer();
		var source = server.getCommandSource().withWorld(world).withPosition(Vec3d.ofBottomCenter(at.north(8))).withSilent();
		var mobs = net.minecraft.predicate.entity.EntityPredicates.VALID_ENTITY;
		world.getOtherEntities(null, box, e -> !(e instanceof PlayerEntity)).forEach(net.minecraft.entity.Entity::discard);

		check.accept(command(source, "cheloniculture rig llama"), "the rig llama command runs");
		var undead = world.getEntitiesByClass(TurtleEntity.class, box, mobs).stream().findFirst().orElse(null);
		var llama = world.getEntitiesByClass(net.minecraft.entity.passive.TraderLlamaEntity.class, box, mobs).stream().findFirst().orElse(null);
		check.accept(undead != null && llama != null && TurtleBrain.pickTarget(undead) instanceof net.minecraft.entity.passive.WanderingTraderEntity, "rig llama: an undead turtle after a trader");
		int ticks = 0;
		boolean turned = false, bitten = false;
		for (; undead != null && llama != null && ticks < 1200 && !bitten; ticks++) {
			tick(world, box);
			turned |= TurtleBrain.pickTarget(undead) == llama;
			bitten = llama.getHealth() < llama.getMaxHealth();
		}
		check.accept(turned && bitten, "rig llama: spat at, the turtle turns on the llama and bites it (" + ticks + " ticks, turned " + turned + ")");
		world.getOtherEntities(null, box, e -> !(e instanceof PlayerEntity)).forEach(net.minecraft.entity.Entity::discard);
		ChelonicultureCommand.clearBox(world, at.add(-5, -1, -5), at.add(5, 4, 5));

		check.accept(command(source, "cheloniculture rig climb"), "the rig climb command runs");
		var climber = world.getEntitiesByClass(TurtleEntity.class, box, mobs).stream().findFirst().orElse(null);
		var pig = spawn(world, EntityType.PIG, Vec3d.ofBottomCenter(at.add(0, 4, -1))); // in the player's place
		pig.setAiDisabled(true);
		if (climber != null) climber.damage(world, world.getDamageSources().mobAttack(pig), 1);
		for (ticks = 0; climber != null && ticks < 600 && pig.getHealth() == pig.getMaxHealth(); ticks++) tick(world, box);
		check.accept(climber != null && pig.getHealth() < pig.getMaxHealth() && climber.getY() > at.getY() + 2, "rig climb: the turtle comes up the wall and bites, at height " + (climber == null ? 0 : climber.getY() - at.getY()) + " (" + ticks + " ticks)");
		world.getOtherEntities(null, box, e -> !(e instanceof PlayerEntity)).forEach(net.minecraft.entity.Entity::discard);
		ChelonicultureCommand.clearBox(world, at.add(-4, -1, -4), at.add(4, 7, 6));
	}

	/** Straight through the dispatcher: the self-test is a command itself, and the manager would queue another until it is over. */
	private static boolean command(net.minecraft.server.command.ServerCommandSource source, String command) {
		try {
			return source.getServer().getCommandManager().getDispatcher().execute(command, source) == 1;
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			return false;
		}
	}

	private static void tick(ServerWorld world, net.minecraft.util.math.Box box) {
		for (var e : world.getOtherEntities(null, box, e -> !(e instanceof PlayerEntity) && !e.isRemoved())) {
			e.age++;
			e.tick();
		}
	}

	/** An undead turtle finds the one roofed spot in an open field. */
	private static void shelter(ServerWorld world, BlockPos arena, BiConsumer<Boolean, String> check) {
		BlockPos shade = arena.add(4, 0, 2);
		world.setBlockState(shade.up(2), Blocks.STONE.getDefaultState());
		TurtleEntity undead = turtle(world, TurtleTypes.UNDEAD, Vec3d.ofBottomCenter(arena));
		check.accept(shade.equals(TurtleBrain.findShelter(undead)), "an undead turtle finds shade: " + TurtleBrain.findShelter(undead));
		undead.discard();
	}

	/** Same hit, same armor gene: the knight loses less than its armor alone explains. */
	private static void knight(ServerWorld world, Vec3d here, BiConsumer<Boolean, String> check) {
		var pig = spawn(world, EntityType.PIG, here.add(3, 0, 0));
		TurtleEntity knight = turtle(world, TurtleTypes.KNIGHT, here), iron = turtle(world, TurtleTypes.IRON, here.add(0, 0, 2));
		float k = knight.getHealth(), i = iron.getHealth();
		knight.damage(world, world.getDamageSources().mobAttack(pig), 8);
		iron.damage(world, world.getDamageSources().mobAttack(pig), 8);
		check.accept(k - knight.getHealth() < i - iron.getHealth(), "a knight takes less than an iron turtle: " + (k - knight.getHealth()) + " vs " + (i - iron.getHealth()));
		check.accept(iron.getAttributeValue(net.minecraft.entity.attribute.EntityAttributes.ARMOR) >= Roles.armor(TurtleTypes.IRON), "iron turtles wear their armor");
		knight.discard();
		iron.discard();
		pig.discard();
	}

	/** A guardian turtle charges its beam before the hit lands. */
	private static void beam(ServerWorld world, Vec3d here, BiConsumer<Boolean, String> check) {
		var pig = spawn(world, EntityType.PIG, here.add(4, 0, 0));
		pig.setAiDisabled(true);
		TurtleEntity guardian = turtle(world, TurtleTypes.GUARDIAN, here);
		TurtleHooks.setGenome(guardian, genome(TurtleTypes.GUARDIAN, 5, Trait.HOSTILE)); // the Hostile gene points it at the pig
		int ticks = 0;
		boolean aimed = false;
		for (; ticks < 300 && pig.getHealth() == pig.getMaxHealth(); ticks++) {
			guardian.age++;
			guardian.tick();
			Long b = guardian.getAttached(org.devines.cheloniculture.ModAttachments.BEAM);
			aimed |= b != null && (int) (b >>> 32) == pig.getId();
		}
		check.accept(aimed, "while charging, the clients are told the beam's target (drawn like a guardian's)");
		check.accept(!guardian.hasAttached(org.devines.cheloniculture.ModAttachments.BEAM), "the beam is gone once it hits");
		check.accept(pig.getHealth() < pig.getMaxHealth(), "a guardian turtle's beam hits, ending " + guardian.distanceTo(pig) + " away");
		check.accept(ticks >= TurtleBrain.BEAM_TICKS, "only after charging (" + ticks + " ticks)");
		check.accept(pig.getRecentDamageSource() != null && pig.getRecentDamageSource().isOf(DamageTypes.INDIRECT_MAGIC), "the beam is magic, not a bite");
		guardian.discard();
		pig.discard();
	}

	/** On Hard, a villager killed by an undead turtle gets up as a zombie villager; any other turtle just kills it. */
	private static void infect(ServerWorld world, Vec3d here, BiConsumer<Boolean, String> check) {
		world.getServer().setDifficulty(net.minecraft.world.Difficulty.HARD, true);
		var villager = spawn(world, EntityType.VILLAGER, here.add(2, 0, 0));
		TurtleEntity undead = turtle(world, TurtleTypes.UNDEAD, here);
		boolean converted = org.devines.cheloniculture.behavior.Combat.infect(world, undead, villager);
		check.accept(converted && villager.isRemoved()
			&& !world.getEntitiesByType(EntityType.ZOMBIE_VILLAGER, new net.minecraft.util.math.Box(here, here).expand(4), z -> true).isEmpty(),
			"an undead turtle's kill turns a villager into a zombie villager (Hard)");
		world.getEntitiesByType(EntityType.ZOMBIE_VILLAGER, new net.minecraft.util.math.Box(here, here).expand(4), z -> true).forEach(net.minecraft.entity.Entity::discard);
		var other = spawn(world, EntityType.VILLAGER, here.add(2, 0, 0));
		TurtleEntity green = turtle(world, TurtleTypes.HOSTILE, here);
		check.accept(!org.devines.cheloniculture.behavior.Combat.infect(world, green, other), "other turtles never zombify villagers");
		other.discard();
		undead.discard();
		green.discard();
	}

	private static Genome genome(TurtleType type, float level, Trait... traits) {
		Map<Gene, Float> v = new EnumMap<>(Gene.class);
		for (Gene g : Gene.values()) v.put(g, g == Gene.ARMOR ? 0f : level);
		return Genome.of(type, List.of(traits), v, true);
	}

	private static TurtleEntity turtle(ServerWorld world, TurtleType type, Vec3d pos) {
		TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, pos, type, false, false);
		TurtleHooks.setGenome(t, genome(type, 5));
		SPAWNED.add(t);
		return t;
	}

	private static <T extends LivingEntity> T spawn(ServerWorld world, EntityType<T> type, Vec3d pos) {
		T e = type.create(world, SpawnReason.COMMAND);
		e.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
		world.spawnEntity(e);
		SPAWNED.add(e);
		return e;
	}

	private CombatSelftest() {}
}
