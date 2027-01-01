package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.DefaultAttributeRegistry;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.mob.ModMobs;
import org.devines.paratech.mob.TypeBlueBeing;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperimentBlock;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperimentBlockEntity;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** The self test's part for the Thaumaturgy Experiment and the Type Blue Being. In the chunks over spawn, the only ones where entities can be looked up. */
final class TypeBlueSelftest {
	/** One that knows only the given players. */
	private static final class Watched extends TypeBlueBeing {
		private final List<? extends PlayerEntity> players;

		private Watched(ServerWorld world, List<? extends PlayerEntity> players) {
			super(ModMobs.TYPE_BLUE_BEING, world);
			this.players = players;
		}

		@Override protected List<? extends PlayerEntity> players() { return players; }
	}

	private final ServerWorld world;
	private final Rig r;
	private final BiConsumer<Boolean, String> check;
	private final BlockPos middle;

	private TypeBlueSelftest(ServerWorld world, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.check = check;
		r = new Rig(world, world.getSpawnPos().withY(285).add(0, 0, -BeingCommands.MIDDLE), Direction.SOUTH);
		middle = r.at(BeingCommands.MIDDLE, 0, 0);
	}

	static void run(ServerWorld world, BiConsumer<Boolean, String> check) {
		TypeBlueSelftest t = new TypeBlueSelftest(world, check);
		int loaded = world.getChunkManager().getLoadedChunkCount();
		try {
			t.made();
			t.itself();
			t.switching();
			t.sending();
			t.alone();
			t.remaining();
			t.guarding();
			t.sapping();
			t.cursing();
			t.neutral();
			t.walls();
			check.accept(world.getChunkManager().getLoadedChunkCount() <= loaded, "beings and their experiment load no chunks");
		} finally {
			t.sweep();
			for (BlockPos p : BlockPos.iterate(r(t, 0, -14, -2), r(t, 29, 14, 12))) if (!world.getBlockState(p).isAir()) {
				if (world.getBlockEntity(p) instanceof net.minecraft.inventory.Inventory inv) inv.clear();
				world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			}
		}
	}

	private static BlockPos r(TypeBlueSelftest t, int f, int right, int up) { return t.r.at(f, right, up); }

	// ---- helpers -------------------------------------------------------------------------------------------------------

	private List<TypeBlueBeing> beings() { return world.getEntitiesByClass(TypeBlueBeing.class, new Box(middle).expand(40), Entity::isAlive); }
	private void sweep() { for (Entity e : world.getOtherEntities(null, new Box(middle).expand(40), e -> !e.isPlayer())) e.discard(); }

	/** A fresh open floor with an experiment that is off. */
	private ThaumaturgyExperimentBlockEntity fresh(boolean vault) {
		sweep();
		Rigs.build(r, vault ? "thaumaturgy_vault" : "thaumaturgy");
		return experiment();
	}

	private ThaumaturgyExperimentBlockEntity experiment() { return (ThaumaturgyExperimentBlockEntity) world.getBlockEntity(middle); }
	private static void ticks(ThaumaturgyExperimentBlockEntity e, ServerWorld world, int n) { for (int i = 0; i < n; i++) e.tick(world, p -> true); }
	/** The world would count its age. */
	private static void ran(TypeBlueBeing b, int ticks) { for (int i = 0; i < ticks && !b.isRemoved(); i++) { b.age++; b.tick(); } }

	private MemeticSelftest.Patient patient(double forward) {
		MemeticSelftest.Patient p = new MemeticSelftest.Patient(world);
		p.getAbilities().invulnerable = false;
		p.setHealth(20);
		move(p, forward);
		return p;
	}

	/** So many blocks from the middle of the experiment, on the floor. */
	private void move(Entity e, double forward) { e.refreshPositionAndAngles(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5 + forward, 0, 0); }

	/** One that the running experiment takes for its own, so many blocks from it. */
	private Watched sent(ThaumaturgyExperimentBlockEntity e, double forward, PlayerEntity... players) {
		Watched b = new Watched(world, List.of(players));
		move(b, forward);
		world.spawnEntity(b);
		e.activate();
		b.follow(e, true);
		return b;
	}

	private double away(Entity e) { return Math.sqrt(e.squaredDistanceTo(middle.toCenterPos())); }

	// ---- the checks ----------------------------------------------------------------------------------------------------

	private void made() {
		fresh(false);
		ReconstitutionTableBlockEntity table = r.be(4, -4, 0, ReconstitutionTableBlockEntity.class);
		check.accept(table.preview().isOf(ModBlocks.THAUMATURGY_EXPERIMENT.asItem()), "the thaumaturgy experiment's recipe, got " + table.preview());
		for (AnomalyData one : new AnomalyData[]{AnomalyData.THAUMATURGY_1, AnomalyData.MONSTER_1}) {
			table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(one));
			check.accept(table.preview().isEmpty(), "takes both kinds of data, not just " + one);
		}
		List<Text> lines = new java.util.ArrayList<>();
		ModBlocks.THAUMATURGY_EXPERIMENT.appendTooltip(new ItemStack(ModBlocks.THAUMATURGY_EXPERIMENT), Item.TooltipContext.DEFAULT, lines, TooltipType.BASIC);
		check.accept((lines.get(0).getString() + " " + lines.get(1).getString()).equals("A great magical source of power. Be very careful, dangerous entities may want to take this power for their own."), "its description is Noah's, got " + lines);
	}

	private void itself() {
		sweep();
		check.accept(DefaultAttributeRegistry.get(ModMobs.TYPE_BLUE_BEING).getBaseValue(EntityAttributes.MAX_HEALTH) == DefaultAttributeRegistry.get(EntityType.IRON_GOLEM).getBaseValue(EntityAttributes.MAX_HEALTH), "a being has an iron golem's health");
		check.accept(SpawnEggItem.forEntity(ModMobs.TYPE_BLUE_BEING) == ModMobs.TYPE_BLUE_BEING_SPAWN_EGG && ModMobs.TYPE_BLUE_BEING.isSaveable(), "it has an egg, and is saved");
		check.accept(AnomalyData.of(ModMobs.TYPE_BLUE_BEING.create(world, SpawnReason.COMMAND)) == AnomalyData.THAUMATURGY_2, "and holds T2 Thaumaturgy");
		for (int i = 0; i < 5; i++) {
			Watched b = new Watched(world, List.of());
			move(b, 5);
			world.spawnEntity(b);
			b.damage(world, world.getDamageSources().generic(), 1_000);
			List<ItemEntity> drops = world.getEntitiesByClass(ItemEntity.class, new Box(middle).expand(20), e -> true);
			check.accept(!b.isAlive() && drops.size() == 1 && drops.getFirst().getStack().isOf(ModItems.BLUE_ENERGY_MOTE) && drops.getFirst().getStack().getCount() == 1, "it always drops one mote, whatever killed it, got " + drops);
			sweep();
		}
	}

	private void switching() {
		ThaumaturgyExperimentBlockEntity e = fresh(false);
		FakePlayer p = patient(2);
		p.getAbilities().creativeMode = false;
		ticks(e, world, 40);
		check.accept(!e.running() && beings().isEmpty(), "it does nothing by itself");
		p.experienceLevel = 29;
		ThaumaturgyExperimentBlock.use(world, e, p);
		check.accept(!e.running() && p.experienceLevel == 29, "29 levels aren't enough");
		ticks(e, world, 20);
		p.experienceLevel = 65;
		ThaumaturgyExperimentBlock.use(world, e, p);
		check.accept(e.running() && p.experienceLevel == 35, "it takes 30");
		check.accept(world.getBlockState(middle).getLuminance() == Blocks.GLOWSTONE.getDefaultState().getLuminance() && ModBlocks.THAUMATURGY_EXPERIMENT.getDefaultState().getLuminance() == 0, "it shines like glowstone, only while active");
		for (int i = 0; i < 20; i++) { ticks(e, world, 4); ThaumaturgyExperimentBlock.use(world, e, p); }
		check.accept(e.running() && p.experienceLevel == 35, "holding the button down doesn't shut it down");
		ticks(e, world, 20);
		ThaumaturgyExperimentBlock.use(world, e, p);
		check.accept(!e.running() && p.experienceLevel == 35 && world.getBlockState(middle).getLuminance() == 0, "using it again does, and gives nothing back");
		sweep();
		ticks(e, world, 2 * Tuning.BEING_RESPAWN);
		check.accept(beings().isEmpty(), "shut down, it sends no more");
		p.getAbilities().creativeMode = true;
		p.experienceLevel = 0;
		ThaumaturgyExperimentBlock.use(world, e, p);
		check.accept(e.running(), "it is free in creative");
		p.getAbilities().creativeMode = false;
	}

	private void sending() {
		ThaumaturgyExperimentBlockEntity e = fresh(false);
		e.activate();
		e.tick(world, p -> false);
		check.accept(beings().isEmpty(), "none is put where nothing moves");
		e.tick(world, p -> true);
		List<TypeBlueBeing> all = beings();
		check.accept(all.size() == 1 && all.getFirst().isAfter(e), "one being comes at once, got " + all.size());
		if (all.isEmpty()) return;
		TypeBlueBeing first = all.getFirst();
		double away = away(first);
		check.accept(away > Tuning.BEING_GUARD + 1 && away < 20, "a bit away: " + away);
		check.accept(first.cannotDespawn(), "it doesn't despawn while the experiment runs");
		ticks(e, world, 3 * Tuning.BEING_RESPAWN);
		check.accept(beings().size() == 1, "there is one at a time");
		first.damage(world, world.getDamageSources().generic(), 1_000);
		ticks(e, world, Tuning.BEING_RESPAWN / 2);

		// saved and loaded half way through the minute
		ThaumaturgyExperimentBlockEntity back = new ThaumaturgyExperimentBlockEntity(middle, world.getBlockState(middle));
		back.read(e.createNbt(world.getRegistryManager()), world.getRegistryManager());
		check.accept(back.running() && back.waiting() == e.waiting() && back.wave() == 1, "it goes on where it was after a restart");
		e.read(back.createNbt(world.getRegistryManager()), world.getRegistryManager());
		ticks(e, world, Tuning.BEING_RESPAWN / 2 - 1);
		check.accept(beings().isEmpty(), "no other for a minute after it died");
		ticks(e, world, 1);
		all = beings();
		check.accept(all.size() == 1 && Tuning.BEING_RESPAWN == 60 * 20, "then the next, got " + all.size());
		if (all.isEmpty()) return;

		// gone some other way, and back after it was replaced
		TypeBlueBeing second = all.getFirst();
		NbtCompound kept = new NbtCompound();
		second.saveNbt(kept);
		second.discard();
		ticks(e, world, Tuning.BEING_RESPAWN);
		check.accept(beings().size() == 1, "one that is just gone is replaced too");
		TypeBlueBeing old = (TypeBlueBeing) EntityType.loadEntityWithPassengers(kept, world, SpawnReason.LOAD, x -> x);
		check.accept(old != null && old.getUuid().equals(second.getUuid()), "a being can be saved and loaded");
		world.spawnEntity(old);
		ticks(e, world, Tuning.BEING_CALL_INTERVAL);
		check.accept(old.isRemoved() && beings().size() == 1, "one that was replaced vanishes when it turns up again");

		// nowhere to stand: none of the floor left
		fresh(false);
		for (BlockPos p : BlockPos.iterate(r.at(1, -12, -1), r.at(27, 12, -1))) if (!p.equals(middle.down())) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		e = experiment();
		e.activate();
		ticks(e, world, 1);
		check.accept(beings().size() == 1 && beings().getFirst().isPhasing(), "without any ground around it comes phasing");
		if (beings().isEmpty()) return;
		TypeBlueBeing b = beings().getFirst();
		for (int i = 0; i < 900 && e.running(); i++) ran(b, 1);
		check.accept(!e.running() && b.isAlive() && b.getY() > middle.getY() - 4, "and gets there over nothing, now at " + b.getPos() + ", running " + e.running());
	}

	/** Nobody about: it walks there, waits ten seconds, and shuts it down. */
	private void alone() {
		ThaumaturgyExperimentBlockEntity e = fresh(false);
		Watched b = sent(e, 13);
		boolean phased = false;
		int ticks = 0, beside = 0;
		while (e.running() && ticks < 1_200) {
			ran(b, 1);
			ticks++;
			phased |= b.isPhasing();
			if (TypeBlueBeing.gap(b.getBoundingBox(), new Box(middle)) <= 1) beside++;
			if (beside == 100) { // half way, saved and loaded
				NbtCompound nbt = new NbtCompound();
				b.writeCustomDataToNbt(nbt);
				b.readCustomDataFromNbt(nbt);
			}
		}
		Paratech.LOGGER.info("type blue being: shut the experiment down after {} ticks, {} of them beside it", ticks, beside);
		check.accept(!phased, "with an open way it walks");
		check.accept(!e.running() && Math.abs(beside - 200) <= 1 && Tuning.BEING_SHUTDOWN == 200, "ten seconds beside it shut it down, got " + beside + " of " + ticks + " ticks, at " + away(b));
		ran(b, 20);
		check.accept(b.isAlive() && b.getTarget() == null && !b.cannotDespawn() && !b.isPersistent() && b.getType().getSpawnGroup() == SpawnGroup.MONSTER, "then it is an ordinary mob that can despawn");
		e.activate();
		ticks(e, world, 1);
		ran(b, 1);
		check.accept(beings().equals(List.of(b)) && b.isAfter(e) && b.cannotDespawn(), "started again, the experiment has it back, and sends no other");
	}

	/** The experiment and everything after it, tick by tick. */
	private void together(ThaumaturgyExperimentBlockEntity e, int ticks) {
		for (int i = 0; i < ticks; i++) { ticks(e, world, 1); for (TypeBlueBeing b : beings()) ran(b, 1); }
	}

	private Watched egg(double forward, PlayerEntity... players) {
		Watched b = new Watched(world, List.of(players));
		move(b, forward);
		world.spawnEntity(b);
		return b;
	}

	/** Those that are about already take it on, however they got there, and as often as it is started. */
	private void remaining() {
		ThaumaturgyExperimentBlockEntity e = fresh(false);
		FakePlayer p = patient(60);
		List<Watched> eggs = List.of(egg(10, p), egg(11.5, p), egg(-10, p));
		ran(eggs.getFirst(), 5);
		e.activate();
		for (int i = 0; i < 1_200 && e.running(); i++) together(e, 1);
		check.accept(!e.running() && eggs.stream().anyMatch(b -> away(b) < 3), "beings from eggs shut down an experiment started near them, nearest at " + eggs.stream().mapToDouble(this::away).min().orElse(-1));
		for (int round = 0; round < 3; round++) {
			together(e, 40);
			e.activate();
			for (int i = 0; i < 1_200 && e.running(); i++) together(e, 1);
			check.accept(!e.running() && eggs.stream().noneMatch(Entity::isRemoved), "and again when it is started again, round " + round);
		}
		move(p, 4);
		e.activate();
		// three at once would kill them before the last is there
		for (int i = 0; i < 200; i++) { together(e, 1); p.setHealth(20); }
		check.accept(eggs.stream().allMatch(b -> b.getTarget() == p), "a player in the ring is attacked by all of them");
		check.accept(beings().size() == 3, "with three about, it sent none of its own, got " + beings().size());
		clean(p);

		// when those are dead, a minute, as ever
		for (Watched b : eggs) b.damage(world, world.getDamageSources().generic(), 1_000);
		ticks(e, world, Tuning.BEING_RESPAWN - 1);
		boolean early = !beings().isEmpty();
		ticks(e, world, 1);
		check.accept(!early && beings().size() == 1, "the next one comes a minute after the last of them died, got " + beings().size());

		// on and off for a while
		e = fresh(false);
		for (int i = 0; i < 30; i++) { e.activate(); together(e, 60); e.deactivate(world); together(e, 5); }
		check.accept(beings().size() == 1, "switching it on and off thirty times leaves one being, got " + beings().size());

		// who counts as around
		e = fresh(false);
		Watched near = egg(31), far = egg(33.5), still = egg(5);
		still.setAiDisabled(true);
		e.activate();
		ticks(e, world, 1);
		check.accept(near.isAfter(e) && !far.isAfter(e) && !still.isAfter(e) && beings().size() == 3, "it calls those within 32 blocks that can move, and no others");
		near.discard();
		ticks(e, world, Tuning.BEING_RESPAWN);
		check.accept(beings().size() == 3, "and one without a mind doesn't keep the next away, got " + beings().size());

		// two experiments, 9 blocks apart
		e = fresh(false);
		BlockPos second = middle.add(0, 0, 9);
		world.setBlockState(second, ModBlocks.THAUMATURGY_EXPERIMENT.getDefaultState());
		ThaumaturgyExperimentBlockEntity other = (ThaumaturgyExperimentBlockEntity) world.getBlockEntity(second);
		Watched here = egg(-5), there = egg(13);
		e.activate();
		ticks(e, world, 1);
		check.accept(here.isAfter(e) && there.isAfter(e), "one experiment running has both");
		other.activate();
		ticks(other, world, 1);
		ticks(e, world, 20);
		check.accept(here.isAfter(e) && there.isAfter(other) && beings().size() == 2, "of two, each goes for the nearer one");
		other.deactivate(world);
		ran(there, 1);
		ticks(e, world, 10);
		check.accept(there.isAfter(e), "and for the one that is left when that stops");
		sweep();
		Watched own = egg(13);
		own.follow(e, true);
		other.activate();
		ticks(other, world, 20);
		check.accept(own.isAfter(e), "one that an experiment sent stays with it while it runs");
		sweep();
		for (int i = 0; i < Tuning.BEING_CROWD; i++) egg(-6).follow(e, true);
		other.activate();
		ticks(other, world, 2 * Tuning.BEING_RESPAWN);
		check.accept(beings().size() == Tuning.BEING_CROWD, "none is sent into a crowd, got " + beings().size());
		world.setBlockState(second, Blocks.AIR.getDefaultState());
	}

	/** Whom it attacks, and for how long. */
	private void guarding() {
		ThaumaturgyExperimentBlockEntity e = fresh(false);
		FakePlayer p = patient(12.5), other = patient(-3);
		Watched b = sent(e, 13, p);
		ran(b, 3);
		check.accept(b.getTarget() == null, "a player beside it, but over 10 blocks from the experiment, is ignored");
		b.damage(world, world.getDamageSources().playerAttack(p), 1);
		ran(b, 1);
		check.accept(b.getTarget() == null, "even one that hits it");
		move(p, 9);
		move(b, 13);
		ran(b, 1);
		check.accept(b.getTarget() == null, "from outside the 10 blocks it attacks nobody");
		move(b, 9.5);
		ran(b, 1);
		check.accept(b.getTarget() == p && b.isAngryAt(world, p), "within them, it attacks a player who is too");

		Watched two = sent(e, 8, p, other);
		ran(two, 1);
		check.accept(two.getTarget() == p, "the nearest one first");
		move(p, 25);
		ran(two, 5);
		check.accept(two.getTarget() == p, "it follows past the 10 blocks, whoever else is near");
		move(p, 29.8);
		ran(two, 1);
		check.accept(two.getTarget() == p, "up to 30 blocks");
		move(p, 30.5);
		ran(two, 1);
		check.accept(two.getTarget() == null || two.getTarget() == other, "and no further");
		move(p, 5);
		move(two, 6);
		two.setTarget(null);
		ran(two, 1);
		check.accept(two.getTarget() == p, "back inside, it is fair game again");
		p.setHealth(0);
		ran(two, 1);
		check.accept(two.getTarget() == other, "death ends it, and the next one is up");
		other.getAbilities().invulnerable = true;
		ran(two, 1);
		check.accept(two.getTarget() == null, "nobody in creative");

		// a mob that hits it is struck back at, until a player is there to see to
		LivingEntity golem = EntityType.IRON_GOLEM.create(world, SpawnReason.COMMAND);
		move(golem, 4);
		two.damage(world, world.getDamageSources().mobAttack(golem), 1);
		ran(two, 1);
		check.accept(two.getTarget() == golem, "it strikes back at mobs");
		other.getAbilities().invulnerable = false;
		ran(two, 1);
		check.accept(two.getTarget() == other, "but players near the experiment come first");
		e.deactivate(world);
		ran(two, 1);
		check.accept(two.getTarget() == null, "once the experiment is off it leaves them alone");
		sweep();
		Watched broken = sent(e, 6, other);
		ran(broken, 1);
		boolean had = broken.getTarget() == other;
		world.setBlockState(middle, Blocks.AIR.getDefaultState());
		ran(broken, 1);
		check.accept(had && broken.getTarget() == null && !broken.cannotDespawn(), "breaking the experiment ends it too");
	}

	private void sapping() {
		ThaumaturgyExperimentBlockEntity e = fresh(false);
		FakePlayer p = patient(5);
		p.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
		Watched b = sent(e, 8, p);
		int in = 0;
		float before = p.getHealth();
		for (int i = 0; i < 200 && in < 100; i++) {
			ran(b, 1);
			boolean near = TypeBlueBeing.gap(b.getBoundingBox(), p.getBoundingBox()) <= Tuning.BEING_REACH;
			if (b.isSapping()) in++;
			if (in == 0) check.accept(p.getHealth() == before, "it takes nothing from further away");
			if (in == 9) check.accept(p.getHealth() == before, "nor in the first half second");
			if (in == 10) check.accept(p.getHealth() == before - 1, "then a hit point, armor or not, got " + p.getHealth());
			if (b.isSapping()) check.accept(near || TypeBlueBeing.gap(b.getBoundingBox(), p.getBoundingBox()) < Tuning.BEING_REACH + 0.4, "only within three blocks");
		}
		check.accept(in == 100 && p.getHealth() == before - 10, "ten in five seconds, got " + (before - p.getHealth()) + " in " + in + " ticks");
		check.accept(!b.isPhasing(), "and it walked up to them");
		for (double gap : new double[]{2.9, 3.1}) for (boolean wall : new boolean[]{false, true}) {
			move(p, 5);
			b.setPhasing(false);
			move(b, 5 + (p.getWidth() + b.getWidth()) / 2 + gap);
			if (wall) r.fill(BeingCommands.MIDDLE + 6, BeingCommands.MIDDLE + 6, -3, 3, 0, 4, Blocks.STONE);
			b.setTarget(p);
			ran(b, 1);
			check.accept(b.isSapping() == gap < 3, "it reaches three blocks, " + (wall ? "wall or not" : "in the open") + ", and no further: " + gap);
			if (wall) r.fill(BeingCommands.MIDDLE + 6, BeingCommands.MIDDLE + 6, -3, 3, 0, 4, Blocks.AIR);
		}
		p.getInventory().clear();
		clean(p);

		// anyone it attacks, not only players
		LivingEntity cow = EntityType.COW.create(world, SpawnReason.COMMAND);
		move(cow, 4);
		Watched wild = new Watched(world, List.of());
		move(wild, 6);
		wild.setTarget(cow);
		ran(wild, 60);
		check.accept(cow.getHealth() < cow.getMaxHealth(), "it saps other mobs too");
	}

	private void cursing() {
		ThaumaturgyExperimentBlockEntity e = fresh(false);
		FakePlayer p = patient(-8);
		Watched b = sent(e, 8, p);
		b.setTarget(p);
		ran(b, 1);
		check.accept(p.getStatusEffects().isEmpty() && Cognitohazards.of(p).isEmpty(), "no curse from 16 blocks");
		move(b, 1.5);
		b.setTarget(p);
		ran(b, 1);
		check.accept(p.getStatusEffects().size() + Cognitohazards.of(p).size() == 1, "one from under 10");
		clean(p);
		for (int i = 0; i < 5 * 20 - 1; i++) ran(b, 1);
		boolean early = !p.getStatusEffects().isEmpty() || !Cognitohazards.of(p).isEmpty();
		ran(b, 1);
		check.accept(!early && p.getStatusEffects().size() + Cognitohazards.of(p).size() == 1, "and the next after five seconds");

		int hazards = 0, rolls = 4_000;
		Set<Object> kinds = new HashSet<>();
		boolean good = true;
		for (int i = 0; i < rolls; i++) {
			clean(p);
			b.afflict(p);
			hazards += Cognitohazards.of(p).size();
			for (Cognitohazard h : Cognitohazards.of(p)) { good &= h.hazardClass == 'F'; kinds.add(h); }
			for (StatusEffectInstance s : p.getStatusEffects()) { good &= s.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL && s.getDuration() == 600; kinds.add(s.getEffectType()); }
			good &= p.getStatusEffects().size() + Cognitohazards.of(p).size() == 1;
		}
		check.accept(good, "each curse is one harmful effect of 30 seconds, or one class F cognitohazard");
		check.accept(hazards > rolls * 0.07 && hazards < rolls * 0.13, "a tenth of them cognitohazards, got " + hazards + " of " + rolls);
		check.accept(kinds.size() > 14 && kinds.containsAll(List.of(Cognitohazard.SPEED_REDUCTION, Cognitohazard.HUNGER, Cognitohazard.BLINDNESS, Cognitohazard.NO_BACKWARDS)), "of every kind, got " + kinds.size());
		for (Cognitohazard h : Cognitohazard.values()) if (h.hazardClass == 'F') Cognitohazards.give(p, h);
		p.clearStatusEffects();
		for (int i = 0; i < 50; i++) { p.clearStatusEffects(); b.afflict(p); good &= p.getStatusEffects().size() == 1; }
		check.accept(good, "someone with every class F cognitohazard gets effects");
		LivingEntity zombie = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
		for (int i = 0; i < 200; i++) { zombie.clearStatusEffects(); b.afflict(zombie); good &= zombie.getStatusEffects().size() == 1 && Cognitohazards.of(zombie).isEmpty(); }
		check.accept(good, "and so do mobs, always one that works on them");
		clean(p);
	}

	private static void clean(LivingEntity p) {
		p.clearStatusEffects();
		for (Cognitohazard h : Cognitohazard.values()) Cognitohazards.clear(p, h);
	}

	private void neutral() {
		fresh(false);
		FakePlayer p = patient(3);
		Watched b = new Watched(world, List.of(p));
		move(b, 5);
		ran(b, 100);
		check.accept(b.getTarget() == null && !b.isAngryAt(world, p) && p.getHealth() == 20 && p.getStatusEffects().isEmpty(), "without an experiment it leaves players alone");
		check.accept(!b.cannotDespawn(), "and can despawn");
		b.damage(world, world.getDamageSources().playerAttack(p), 1);
		check.accept(b.getTarget() == p, "until one hits it");
		move(p, 60);
		ran(b, 1);
		check.accept(b.getTarget() == null, "and runs off");
	}

	/** Closed in: through the wall and out again, unhurt. */
	private void walls() {
		ThaumaturgyExperimentBlockEntity e = fresh(true);
		Watched b = sent(e, -11);
		int phased = through(e, b);
		check.accept(phased > 5 && !e.running(), "it goes through the wall of a closed room, phasing " + phased + " ticks, running " + e.running() + ", at " + b.getPos());
		settled(b, "in the room");

		// a player in a closed room a block too low for it
		e = fresh(true);
		r.fill(BeingCommands.MIDDLE - 3, BeingCommands.MIDDLE + 3, -3, 3, 2, 3, Blocks.STONE);
		FakePlayer p = patient(2);
		b = sent(e, -9, p);
		for (int i = 0; i < 300 && p.getHealth() == 20; i++) ran(b, 1);
		check.accept(p.getHealth() < 20 && b.getHealth() == 100, "nor does a low roof keep it from anyone, at " + b.getPos());
		NbtCompound nbt = new NbtCompound();
		b.writeCustomDataToNbt(nbt);
		Watched again = new Watched(world, List.of());
		again.readCustomDataFromNbt(nbt);
		check.accept(b.isPhasing() && again.isPhasing() && again.noClip, "saved half in a wall, it loads phasing");
		p.setHealth(0);
		e.deactivate(world);
		ran(b, 300);
		settled(b, "under a low roof");

		// buried under solid stone
		e = fresh(false);
		r.fill(BeingCommands.MIDDLE - 5, BeingCommands.MIDDLE + 5, -5, 5, 0, 6, Blocks.STONE);
		r.set(BeingCommands.MIDDLE, 0, 0, ModBlocks.THAUMATURGY_EXPERIMENT);
		e = experiment();
		b = sent(e, 11);
		phased = through(e, b);
		check.accept(phased > 5 && !e.running(), "it gets to one buried in stone, at " + b.getPos() + ", running " + e.running());
		ran(b, 300);
		settled(b, "in solid stone");
	}

	/** Until the experiment is shut down; how long it phased. */
	private int through(ThaumaturgyExperimentBlockEntity e, Watched b) {
		int phased = 0;
		for (int i = 0; i < 1_500 && e.running(); i++) { ran(b, 1); if (b.isPhasing()) phased++; }
		ran(b, 100);
		return phased;
	}

	private void settled(TypeBlueBeing b, String where) {
		Vec3d at = b.getPos();
		check.accept(!b.isRemoved() && b.getHealth() == 100 && !b.isPhasing() && !b.noClip && world.isSpaceEmpty(b) && at.y >= middle.getY() - 0.01, "after its business " + where + " it stands free and unhurt, at " + at + ", health " + b.getHealth() + ", phasing " + b.isPhasing());
	}
}
