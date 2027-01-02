package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.LecternBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolItem;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.thaumaturgy.Blasts;
import org.devines.paratech.thaumaturgy.Motes;
import org.devines.paratech.thaumaturgy.OrangeMote;
import org.devines.paratech.thaumaturgy.ResidueBlock;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperiment2Block;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperiment2BlockEntity;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The self test's part for the second thaumaturgy experiment. The full-size blast goes off deep under spawn, and everything it touches is put back. */
final class BlastSelftest {
	private static final int R = Tuning.BLAST_RADIUS;

	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		FakePlayer player = new MemeticSelftest.Patient(world);
		Rig r = rig.apply("thaumaturgy_2", 0);
		ReconstitutionTableBlockEntity table = r.be(4, -1, 0, ReconstitutionTableBlockEntity.class);
		check.accept(table.preview().isOf(ModBlocks.THAUMATURGY_EXPERIMENT_2.asItem()), "Thaumaturgy Experiment 2's recipe, got " + table.preview());
		table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.THAUMATURGY_1));
		check.accept(table.preview().isEmpty(), "needs T2 Thaumaturgy data");
		residue(r, player, check);
		lasting(r, check);
		crossing(check);
		mote(r, player, check);
		blast(world, player, check);
		sky(world, check);
		away(world, check);
	}

	// ---- the experiment and its blast ---------------------------------------------------------------------------------

	private record Was(BlockState state, NbtCompound be) {}

	private static double distance(BlockPos a, BlockPos b) { return Math.sqrt(a.getSquaredDistance(b)); }

	private static void blast(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		// low enough to reach the bottom of the world
		BlockPos c = world.getSpawnPos().withY(world.getBottomY() + R - 6);
		ChunkPos home = new ChunkPos(c);
		int around = (R >> 4) + 3;
		for (int x = -around; x <= around; x++) for (int z = -around; z <= around; z++) world.getChunk(home.x + x, home.z + z);
		Box all = Box.of(c.toCenterPos(), 2 * R + 6, 2 * R + 6, 2 * R + 6);
		Map<BlockPos, Was> before = new LinkedHashMap<>();
		for (BlockPos p : BlockPos.iterate(c.add(-R - 2, -R + 6, -R - 2), c.add(R + 2, R + 2, R + 2))) if (distance(p, c) <= R + 2) {
			BlockEntity be = world.getBlockEntity(p);
			before.put(p.toImmutable(), new Was(world.getBlockState(p), be == null ? null : be.createNbt(world.getRegistryManager())));
		}
		Set<Entity> there = new HashSet<>(world.getOtherEntities(null, all));
		try {
			experiment(world, player, c, check);
			go(world, c, all, check);
		} finally {
			for (int i = 0; i < 9_999 && Blasts.active(world); i++) Blasts.tick(world, Long.MAX_VALUE);
			before.forEach((p, was) -> {
				if (world.getBlockState(p) != was.state) world.setBlockState(p, was.state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
				if (was.be != null && world.getBlockEntity(p) instanceof BlockEntity be) be.read(was.be, world.getRegistryManager());
			});
			for (Entity e : world.getOtherEntities(null, all)) if (!there.contains(e) && !e.isPlayer()) e.discard();
		}
	}

	/** Paying for it, and the countdown up to its last tick. */
	private static void experiment(ServerWorld world, FakePlayer player, BlockPos c, BiConsumer<Boolean, String> check) {
		world.setBlockState(c, ModBlocks.THAUMATURGY_EXPERIMENT_2.getDefaultState());
		var machine = (ThaumaturgyExperiment2BlockEntity) world.getBlockEntity(c);
		player.getAbilities().creativeMode = false;
		player.experienceLevel = 40;
		machine.setEnergy(Rf.THAUMATURGY_2_COST - 1);
		ThaumaturgyExperiment2Block.use(world, machine, player);
		check.accept(!machine.counting() && player.experienceLevel == 40, "99,999 RF aren't enough");
		check.accept(machine.receive(100) == 1 && machine.getEnergy() == 100_000, "it holds just the one charge");
		player.experienceLevel = 29;
		ThaumaturgyExperiment2Block.use(world, machine, player);
		check.accept(!machine.counting() && player.experienceLevel == 29 && machine.getEnergy() == 100_000, "nor 29 levels");
		player.experienceLevel = 31;
		ThaumaturgyExperiment2Block.use(world, machine, player);
		check.accept(machine.fuse() == 7 * 20 && player.experienceLevel == 1 && machine.getEnergy() == 0 && world.getBlockState(c).get(ThaumaturgyExperiment2Block.LIT), "for 30 levels and all of its charge it counts down from 7 seconds, " + machine.fuse());
		player.experienceLevel = 40;
		machine.setEnergy(Rf.THAUMATURGY_2_COST);
		ThaumaturgyExperiment2Block.use(world, machine, player);
		check.accept(machine.fuse() == 140 && player.experienceLevel == 40, "once at a time");
		player.experienceLevel = 0;
		for (int i = 0; i < 100; i++) machine.serverTick(world);
		var back = new ThaumaturgyExperiment2BlockEntity(c, machine.getCachedState());
		back.read(machine.createNbt(world.getRegistryManager()), world.getRegistryManager());
		check.accept(back.fuse() == 40 && machine.fuse() == 40, "it goes on from there after a restart, " + back.fuse());
		NbtCompound old = machine.createNbt(world.getRegistryManager());
		old.putInt("Fuse", 500);
		back.read(old, world.getRegistryManager());
		check.accept(back.fuse() == 140, "one saved when it was 30 seconds has 7 left at most, " + back.fuse());
		world.setBlockState(c, Blocks.STONE.getDefaultState());
		check.accept(!Blasts.active(world), "broken, it never goes off");
		world.setBlockState(c, ModBlocks.THAUMATURGY_EXPERIMENT_2.getDefaultState());
		machine = (ThaumaturgyExperiment2BlockEntity) world.getBlockEntity(c);
		machine.start(20);
		for (int i = 0; i < 19; i++) machine.serverTick(world);
		check.accept(!Blasts.active(world) && machine.fuse() == 1, "nor before its time");
	}

	private static MobEntity mob(ServerWorld world, EntityType<? extends MobEntity> type, BlockPos at) {
		MobEntity mob = type.create(world, SpawnReason.COMMAND);
		mob.refreshPositionAndAngles(at, 0, 0);
		mob.setAiDisabled(true);
		world.spawnEntity(mob);
		return mob;
	}

	private static void go(ServerWorld world, BlockPos c, Box all, BiConsumer<Boolean, String> check) {
		// a block of all sorts of things round the middle: a hundred of each container, full; and things that can't be destroyed
		int flags = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;
		for (BlockPos p : BlockPos.iterate(c.add(-12, 2, -12), c.add(12, 16, 12))) world.setBlockState(p, (p.getY() & 3) == 0 ? Blocks.SAND.getDefaultState() : (p.getY() & 3) == 1 ? Blocks.WATER.getDefaultState() : Blocks.STONE.getDefaultState(), flags);
		Block[] kinds = {Blocks.CHEST, Blocks.BARREL, ModBlocks.BARREL_CONTAINER, Blocks.LECTERN, Blocks.SHULKER_BOX, ModBlocks.CATALOG_CONTAINER};
		for (int k = 0; k < kinds.length; k++) for (int i = 0; i < 100; i++) {
			BlockPos p = c.add(i % 10 - 5, 4 + k, i / 10 - 5);
			world.setBlockState(p, kinds[k] == Blocks.LECTERN ? Blocks.LECTERN.getDefaultState().with(LecternBlock.HAS_BOOK, true) : kinds[k].getDefaultState(), flags);
			switch (world.getBlockEntity(p)) {
				case LecternBlockEntity l -> l.setBook(new ItemStack(Items.WRITTEN_BOOK));
				case StorageBlockEntity s -> { for (int n = 0; n < 10; n++) s.entries.getFirst().put(new ItemStack(Items.DIAMOND, 64), 64); }
				case Inventory inv -> { for (int s = 0; s < inv.size(); s++) inv.setStack(s, new ItemStack(Items.DIAMOND, 64)); }
				case null, default -> check.accept(false, "a container has a block entity: " + kinds[k]);
			}
		}
		Block[] firm = {Blocks.BEDROCK, Blocks.BARRIER, Blocks.END_PORTAL_FRAME, Blocks.COMMAND_BLOCK, ModBlocks.CREATIVE_GENERATOR, ModBlocks.GLYPHS.getFirst()};
		for (int k = 0; k < firm.length; k++) for (int i = 0; i < 20; i++) world.setBlockState(c.add(i - 10, 14, k * 2 - 6), firm[k].getDefaultState(), flags);

		for (int k = 0; k < Rigs.SCRANTONUM.size(); k++) for (int i = 0; i < 20; i++) world.setBlockState(c.add(i - 10, 12, k * 2 - 9), Rigs.SCRANTONUM.get(k).getDefaultState(), flags);
		// and a cave
		for (BlockPos p : BlockPos.iterate(c.add(-12, -12, -12), c.add(12, -2, 12))) world.setBlockState(p, Blocks.AIR.getDefaultState(), flags);

		MobEntity armored = mob(world, EntityType.HUSK, c.add(3, 0, 0)), edge = mob(world, EntityType.HUSK, c.add(R - 1, 0, 0)), out = mob(world, EntityType.HUSK, c.add(0, 0, R + 2)), golem = mob(world, EntityType.IRON_GOLEM, c.add(-3, 0, 0));
		var wears = new net.minecraft.item.Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
		var where = new net.minecraft.entity.EquipmentSlot[]{net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET};
		for (int i = 0; i < 4; i++) armored.equipStack(where[i], new ItemStack(wears[i]));
		armored.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 1_000, 3));
		for (MobEntity m : new MobEntity[]{armored, edge, out}) { m.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(1_000); m.setHealth(1_000); }
		var cart = EntityType.CHEST_MINECART.create(world, SpawnReason.COMMAND);
		cart.setPosition(c.add(0, 0, 3).toBottomCenterPos());
		for (int i = 0; i < cart.size(); i++) cart.setStack(i, new ItemStack(Items.DIAMOND, 64));
		world.spawnEntity(cart);
		world.spawnEntity(new ItemEntity(world, c.getX(), c.getY(), c.getZ(), new ItemStack(Items.DIAMOND, 64)));

		Map<BlockPos, BlockState> was = new LinkedHashMap<>();
		for (BlockPos p : BlockPos.iterate(c.add(-R - 2, -R + 6, -R - 2), c.add(R + 2, R + 2, R + 2))) if (distance(p, c) <= R + 2) was.put(p.toImmutable(), world.getBlockState(p));
		int chunks = world.getChunkManager().getLoadedChunkCount(), waiting = world.getBlockTickScheduler().getTickCount() + world.getFluidTickScheduler().getTickCount();

		((ThaumaturgyExperiment2BlockEntity) world.getBlockEntity(c)).serverTick(world);
		check.accept(world.getBlockState(c).isAir() && Blasts.active(world), "then it goes off");
		// what killed animals drop (a sheep its wool) is theirs, not a block's
		var loot = world.getEntitiesByClass(ItemEntity.class, all, i -> !i.getStack().isOf(Items.DIAMOND) && !i.getStack().isOf(Items.WRITTEN_BOOK));
		var motes = world.getEntitiesByType(ModBlocks.ORANGE_MOTE, all, m -> true);
		check.accept(motes.size() == 1 && motes.getFirst().getBoundingBox().getCenter().distanceTo(c.toCenterPos()) < 0.01, "and leaves an orange mote in the very middle");
		check.accept(armored.getHealth() == 800 && edge.getHealth() == 800, "100 hearts of damage from the middle to the edge, whatever one wears: " + armored.getHealth() + ", " + edge.getHealth());
		check.accept(out.getHealth() == 1_000 && golem.isDead(), "and none outside");
		check.accept(cart.isRemoved() && cart.isEmpty(), "carts go with what is in them");

		int ticks = 0;
		for (; Blasts.active(world) && ticks < 5_000; ticks++) {
			if (ticks == 3) Blasts.reload(world);
			Blasts.tick(world, Long.MAX_VALUE);
		}
		check.accept(!Blasts.active(world) && ticks > 4, "the blocks go over several ticks, through a restart, " + ticks);

		int solid = 0, gone = 0, firmGone = 0, outside = 0, glitched = 0, thaumic = 0, open = 0, loose = 0, close = 0, left = 0, bedrock = 0, scrantonum = 0;
		int[] in = new int[8], cut = new int[8], shellIn = new int[2], shellCut = new int[2];
		for (var e : was.entrySet()) {
			BlockPos p = e.getKey();
			BlockState old = e.getValue(), now = world.getBlockState(p);
			if (distance(p, c) > R) { if (old != now) outside++; continue; }
			boolean residue = now.isOf(ModBlocks.GLITCHED_RESIDUE) || now.isOf(ModBlocks.THAUMIC_RESIDUE);
			if (residue) {
				if (now.isOf(ModBlocks.GLITCHED_RESIDUE)) glitched++; else thaumic++;
				if (old.isAir()) loose++;
				if (distance(p, c) <= Tuning.RESIDUE_CLEAR) close++;
			}
			if (old.isAir()) open++;
			if (now.hasBlockEntity() != (world.getBlockEntity(p) != null)) left++;
			if (old.isAir()) continue;
			if (old.getHardness(world, p) < 0) { if (old.isOf(Blocks.BEDROCK)) bedrock++; if (now != old) firmGone++; continue; }
			if (Rigs.SCRANTONUM.contains(old.getBlock())) { if (now == old) scrantonum++; continue; }
			boolean out95 = now != old;
			int part = (p.getX() > c.getX() ? 1 : 0) + (p.getY() > c.getY() ? 2 : 0) + (p.getZ() > c.getZ() ? 4 : 0), shell = distance(p, c) > R * 0.8 ? 1 : 0;
			solid++; in[part]++; shellIn[shell]++;
			if (out95) { gone++; cut[part]++; shellCut[shell]++; }
		}
		double share = gone / (double) solid;
		check.accept(solid > 9_000 && Math.abs(share - 0.95) < 0.01, "95% of all blocks go, got " + share + " of " + solid);
		for (int i = 0; i < 8; i++) check.accept(in[i] < 2_000 || Math.abs(cut[i] / (double) in[i] - 0.95) < 0.025, "in every direction: " + cut[i] + " of " + in[i]);
		for (int i = 0; i < 2; i++) check.accept(shellIn[i] < 2_000 || Math.abs(shellCut[i] / (double) shellIn[i] - 0.95) < 0.025, "and as many far out as near: " + shellCut[i] + " of " + shellIn[i]);
		check.accept(firmGone == 0 && bedrock > 20, "nothing unbreakable goes, " + firmGone + " did; " + bedrock + " bedrock");
		check.accept(outside == 0, "nothing beyond its reach changes, " + outside + " did");
		check.accept(scrantonum == 200, "every block made of Scrantonum stays, got " + scrantonum + " of 200");
		double clouds = (glitched + thaumic - loose) / (double) gone, inAir = loose / (double) open;
		check.accept(Math.abs(clouds - 1 / 30.0) < 0.005 && Math.abs(glitched - thaumic) < 0.15 * (glitched + thaumic), "clouds of residue take the place of one block in 30, half of each kind: " + glitched + " glitched and " + thaumic + " thaumic, " + clouds + " of " + gone);
		check.accept(open > 5_000 && Math.abs(inAir - 1 / 30.0) < 0.008, "and as much of what was air before, " + inAir + " of " + open);
		check.accept(close == 0, "but none within 3 blocks of the mote, got " + close);
		check.accept(left == 0, "no block entity stays behind, " + left);
		var spilled = world.getEntitiesByClass(ItemEntity.class, all, i -> !loot.contains(i) && (i.getStack().isOf(Items.DIAMOND) || i.getStack().isOf(Items.WRITTEN_BOOK) || i.getStack().getItem() instanceof net.minecraft.item.BlockItem));
		check.accept(spilled.isEmpty(), "no block or container drops anything, got " + spilled.stream().map(ItemEntity::getStack).toList());
		check.accept(world.getChunkManager().getLoadedChunkCount() == chunks, "it loads no chunk");
		int now = world.getBlockTickScheduler().getTickCount() + world.getFluidTickScheduler().getTickCount();
		int all30 = glitched + thaumic;
		int[] held = BlastCommands.fade(world, c, R + 1, 120);
		check.accept(held[0] + held[1] == 0, "no cloud fades while the mote is there");
		motes.getFirst().discard();
		int[] ten = BlastCommands.fade(world, c, R + 1, 10), rest = BlastCommands.fade(world, c, R + 1, 120);
		check.accept(ten[0] + ten[1] == all30 && Math.abs(ten[0] / (double) all30 - 0.645) < 0.05 && rest[1] == 0, "without it two in three of " + all30 + " are gone after ten minutes, and in the end all: " + ten[0] + ", " + rest[0]);
		now = world.getBlockTickScheduler().getTickCount() + world.getFluidTickScheduler().getTickCount();
		check.accept(now <= waiting, "no water or sand is set moving: " + waiting + " ticks were due before, " + now + " after");
		Paratech.LOGGER.info("thaumic blast, radius {}: {} of {} blocks gone, {} glitched and {} thaumic residue, {} of them in {} of air; {} ticks", R, gone, solid, glitched, thaumic, loose, open, ticks);
	}

	/** In nothing but air. */
	private static void sky(ServerWorld world, BiConsumer<Boolean, String> check) {
		BlockPos c = world.getSpawnPos().withY(170);
		Blasts.start(world, c, R);
		int ticks = 0, in = 0, clouds = 0, other = 0;
		for (; Blasts.active(world) && ticks < 5_000; ticks++) Blasts.tick(world, Long.MAX_VALUE);
		for (BlockPos p : BlockPos.iterate(c.add(-R - 1, -R - 1, -R - 1), c.add(R + 1, R + 1, R + 1))) {
			BlockState s = world.getBlockState(p);
			if (distance(p, c) <= R) in++;
			if (s.getBlock() instanceof org.devines.paratech.thaumaturgy.ResidueBlock && distance(p, c) <= R) clouds++; else if (!s.isAir()) other++;
		}
		check.accept(Math.abs(clouds / (double) in - 1 / 30.0) < 0.002 && other == 0, "a blast in the open air leaves as many clouds, " + clouds + " in " + in + ", and " + other + " other blocks");
		Paratech.LOGGER.info("thaumic blast in the open air: {} clouds, {} ticks", clouds, ticks);
		int[] n = BlastCommands.fade(world, c, R + 1, 120);
		check.accept(n[0] == clouds && n[1] == 0, "and they fade, there being no mote, " + n[0]);
	}

	/** Where nothing is loaded it waits, and loads nothing. */
	private static void away(ServerWorld world, BiConsumer<Boolean, String> check) {
		BlockPos far = world.getSpawnPos().add(20_000, 0, 0).withY(300);
		int chunks = world.getChunkManager().getLoadedChunkCount();
		Blasts.start(world, far, 5);
		for (int i = 0; i < 100; i++) Blasts.tick(world, Long.MAX_VALUE);
		check.accept(Blasts.active(world) && world.getChunkManager().getLoadedChunkCount() == chunks, "a blast loads no chunk, and waits for those that are missing");
		ChunkPos home = new ChunkPos(far);
		for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) world.getChunk(home.x + x, home.z + z);
		for (int i = 0; i < 100; i++) Blasts.tick(world, Long.MAX_VALUE);
		check.accept(!Blasts.active(world), "and goes on once they are there");
	}

	// ---- what it leaves -----------------------------------------------------------------------------------------------

	private static void residue(Rig r, FakePlayer player, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		BlockPos at = r.at(2, 0, 0);
		BlockState glitched = ModBlocks.GLITCHED_RESIDUE.getDefaultState(), thaumic = ModBlocks.THAUMIC_RESIDUE.getDefaultState();
		MobEntity golem = EntityType.IRON_GOLEM.create(world, SpawnReason.COMMAND);
		LivingEntity stand = EntityType.ARMOR_STAND.create(world, SpawnReason.COMMAND);
		for (LivingEntity e : new LivingEntity[]{golem, player}) {
			e.setHealth(e.getMaxHealth());
			e.timeUntilRegen = 0;
			glitched.onEntityCollision(world, at, e);
			glitched.onEntityCollision(world, at, e);
			check.accept(e.getMaxHealth() - e.getHealth() == Tuning.GLITCHED_DAMAGE, "glitched residue hurts, but not every tick: " + e.getHealth());
			e.setHealth(e.getMaxHealth());
			thaumic.onEntityCollision(world, at, e);
			thaumic.onEntityCollision(world, at, e);
			check.accept(e.getStatusEffects().size() <= 1, "thaumic residue gives one effect at a time, got " + e.getStatusEffects());
			e.clearStatusEffects();
		}
		glitched.onEntityCollision(world, at, stand);
		thaumic.onEntityCollision(world, at, stand);
		check.accept(stand.getHealth() == stand.getMaxHealth() && stand.getStatusEffects().isEmpty(), "armor stands are no mobs");
		Set<Object> kinds = new HashSet<>();
		for (int i = 0; i < 600; i++) {
			golem.age += Tuning.THAUMIC_INTERVAL;
			golem.setHealth(golem.getMaxHealth());
			thaumic.onEntityCollision(world, at, golem);
			golem.getStatusEffects().forEach(e -> kinds.add(e.getEffectType()));
			golem.clearStatusEffects();
		}
		check.accept(kinds.size() > 10, "it can be any potion's effect, got " + kinds.size() + " kinds");
		List<String> can = ResidueBlock.effects().stream().map(e -> e.getIdAsString()).toList();
		check.accept(!can.isEmpty() && can.stream().allMatch(id -> id.startsWith("minecraft:")), "but only what vanilla's potions do, got " + can);
		player.clearStatusEffects();
		player.setHealth(player.getMaxHealth());

		// a whole cube of it, hanging in the air
		BlockPos high = r.at(2, 0, 2);
		for (BlockState cloud : new BlockState[]{glitched, thaumic}) {
			world.setBlockState(high, cloud);
			world.setBlockState(high.up(), Blocks.STONE.getDefaultState());
			world.setBlockState(high.up(), Blocks.AIR.getDefaultState());
			check.accept(world.getBlockState(high) == cloud, "residue floats, whatever changes around it");
			check.accept(cloud.getCollisionShape(world, high).isEmpty() && Block.isShapeFullCube(cloud.getOutlineShape(world, high)) && !cloud.isOpaqueFullCube() && cloud.getOpacity() == 0 && !cloud.shouldSuffocate(world, high), "one can walk through it, and light passes");
			check.accept(cloud.isSideInvisible(cloud, net.minecraft.util.math.Direction.UP) && !cloud.isSideInvisible(cloud == glitched ? thaumic : glitched, net.minecraft.util.math.Direction.UP), "clouds of a kind run together");
			if (cloud == glitched) for (double[] off : new double[][]{{0, 0.9, 0}, {0.75, 0.3, 0}, {0, -1.7, 0}, {1.4, 0, 0}, {0, 1.1, 0}}) {
				player.refreshPositionAndAngles(high.getX() + 0.5 + off[0], high.getY() + off[1], high.getZ() + 0.5, 0, 0);
				player.setHealth(20);
				player.timeUntilRegen = 0;
				player.age += 1_000;
				boolean touches = player.getBoundingBox().intersects(new Box(high));
				for (BlockPos p : BlockPos.iterate(player.getBoundingBox().contract(1e-5))) if (world.getBlockState(p) == cloud && VoxelShapes.matchesAnywhere(cloud.getInsideCollisionShape(world, p).offset(p.getX(), p.getY(), p.getZ()), VoxelShapes.cuboid(player.getBoundingBox()), net.minecraft.util.function.BooleanBiFunction.AND)) cloud.onEntityCollision(world, p, player);
				check.accept(player.getHealth() < 20 == touches, "any part of it counts as touched, at " + off[0] + ", " + off[1]);
			}
			world.setBlockState(high, Blocks.AIR.getDefaultState());
		}
		player.setHealth(player.getMaxHealth());
		check.accept(ModBlocks.GLITCHED_RESIDUE.asItem() == Items.AIR && ModBlocks.THAUMIC_RESIDUE.asItem() == Items.AIR, "nobody can pick it up");
	}

	/** Nothing clears a cloud away but creative players and time, and time only once the mote is gone. */
	private static void lasting(Rig r, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		FakePlayer player = new MemeticSelftest.Patient(world);
		player.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_PICKAXE));
		BlockPos at = r.at(8, 0, 2);
		for (Block b : new Block[]{ModBlocks.GLITCHED_RESIDUE, ModBlocks.THAUMIC_RESIDUE}) {
			BlockState cloud = b.getDefaultState();
			r.fill(5, 11, -3, 3, 0, 5, Blocks.AIR);
			world.setBlockState(at, cloud);
			check.accept(cloud.calcBlockBreakingDelta(player, world, at) == 0, "no tool breaks " + b);
			world.createExplosion(null, at.getX() + 0.5, at.getY() + 1.5, at.getZ() + 0.5, 6, net.minecraft.world.World.ExplosionSourceType.TNT);
			check.accept(world.getBlockState(at) == cloud, "no explosion does");
			check.accept(!net.minecraft.block.PistonBlock.isMovable(cloud, world, at, net.minecraft.util.math.Direction.UP, true, net.minecraft.util.math.Direction.UP), "no piston does");
			check.accept(!cloud.isReplaceable() && !cloud.canBucketPlace(net.minecraft.fluid.Fluids.WATER) && !cloud.canBucketPlace(net.minecraft.fluid.Fluids.LAVA), "no block or bucket takes its place");
			world.setBlockState(at.up(), Blocks.WATER.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (int i = 0; i < 3; i++) for (BlockPos p : BlockPos.iterate(at.add(-1, -1, -1), at.add(1, 1, 1))) world.getFluidState(p).onScheduledTick(world, p.toImmutable(), world.getBlockState(p));
			check.accept(world.getBlockState(at) == cloud && world.getBlockState(at.up().north()).isOf(Blocks.WATER), "water runs off it, and it stays, got " + world.getBlockState(at) + " and " + world.getBlockState(at.up().north()));

			for (Block front : new Block[]{b, Blocks.DIRT}) {
				r.fill(5, 11, -3, 3, 0, 5, Blocks.AIR);
				var machine = r.machine(8, 0, 2, ModBlocks.BREAKING_MACHINE, 10 * Rf.BREAK_COST);
				for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) world.setBlockState(at.offset(d), front.getDefaultState(), Block.NOTIFY_LISTENERS);
				for (int i = 0; i < 400; i++) ((org.devines.paratech.machine.Ticking) machine).serverTick(world);
				int there = 0;
				for (net.minecraft.util.math.Direction d : net.minecraft.util.math.Direction.values()) if (world.getBlockState(at.offset(d)).isOf(front)) there++;
				check.accept(there == (front == b ? 6 : 5), "the Breaking Machine takes dirt but no cloud, " + there + " of 6 left of " + front);
				machine.clear();
			}

			// time
			r.fill(5, 11, -3, 3, 0, 5, Blocks.AIR);
			OrangeMote mote = OrangeMote.spawn(world, at.up(Tuning.BLAST_RADIUS));
			check.accept(cloud.hasRandomTicks() && lasts(world, at, cloud, 2_000) == 2_000, "it lasts as long as the mote 40 blocks away");
			Motes.reload(world);
			check.accept(lasts(world, at, cloud, 2_000) == 2_000, "through a restart");
			check.accept(lasts(world, at.down(3), cloud, 2_000) < 2_000, "but further away is another crater's");
			mote.discard();
			int sum = 0;
			for (int i = 0; i < 2_000; i++) sum += lasts(world, at, cloud, 2_000);
			check.accept(Math.abs(sum / 2_000.0 - Tuning.RESIDUE_FADE) < 1, "then it goes, after nine random ticks on average, got " + sum / 2_000.0);
			NbtCompound old = new NbtCompound();
			mote = new OrangeMote(ModBlocks.ORANGE_MOTE, world);
			mote.setPosition(at.toCenterPos());
			mote.writeNbt(old);
			mote.tick();
			check.accept(lasts(world, at, cloud, 2_000) == 2_000, "a mote from before clouds faded holds them too, once it is loaded");
			mote.discard();
			old.putUuid("UUID", java.util.UUID.nameUUIDFromBytes(new byte[]{7}));
			old.putLong("Until", world.getTime());
			mote = new OrangeMote(ModBlocks.ORANGE_MOTE, world);
			mote.readNbt(old);
			mote.tick();
			check.accept(mote.isRemoved() && lasts(world, at, cloud, 2_000) < 2_000, "and one whose hour ran out while it was away doesn't");
			world.setBlockState(at, Blocks.AIR.getDefaultState());
		}
	}

	/** How many random ticks a cloud gets before it is gone, up to a limit. */
	private static int lasts(ServerWorld world, BlockPos at, BlockState cloud, int limit) {
		world.setBlockState(at, cloud, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		int n = 0;
		while (n < limit && world.getBlockState(at) == cloud) { cloud.randomTick(world, at, world.getRandom()); n++; }
		world.setBlockState(at, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		return n;
	}

	/** Straight to the middle from the edge, looking at nothing: how many clouds one runs into, on foot and flying, in many blasts. */
	private static void crossing(BiConsumer<Boolean, String> check) {
		int ways = 1_000;
		double[] met = new double[2], hurt = new double[2];
		for (int fly = 0; fly < 2; fly++) for (int way = 0; way < ways; way++) {
			BlockPos c = new BlockPos(0, 64, 0);
			double angle = way * 2.399963, dx = Math.cos(angle), dz = Math.sin(angle), up = fly * (0.1 + way % 9 / 10.0);
			Set<BlockPos> through = new HashSet<>();
			for (double at = R; at > 1; at -= 0.1) for (BlockPos p : BlockPos.iterate(new Box(0.5 + dx * at - 0.3, 64 + up, 0.5 + dz * at - 0.3, 0.5 + dx * at + 0.3, 65.8 + up, 0.5 + dz * at + 0.3))) through.add(p.toImmutable());
			for (BlockPos p : through) {
				BlockState cloud = Blasts.residue(way * 31L + 1, c, p);
				if (!cloud.isAir()) met[fly]++;
				if (cloud.isOf(ModBlocks.GLITCHED_RESIDUE)) hurt[fly]++;
			}
		}
		for (int i = 0; i < 2; i++) { met[i] /= ways; hurt[i] /= ways; }
		Paratech.LOGGER.info("straight to the middle of a crater: {} clouds on foot, {} of them glitched; {} flying, {} glitched", met[0], hurt[0], met[1], hurt[1]);
		check.accept(met[0] > 4 && met[0] < 7 && met[1] > 5 && met[1] < 9, "whoever goes straight to the middle meets a handful of clouds, got " + met[0] + " on foot and " + met[1] + " flying");
		check.accept(hurt[0] * Tuning.GLITCHED_DAMAGE / 2 < 15, "and lives in a set of Scrantonum, on average, got " + hurt[0] + " glitched ones");
	}

	private static boolean sees(ServerWorld world, FakePlayer player) { return GlyphBlock.seenBy(world, player, h -> true).contains(Cognitohazard.BLIND_SPOT); }

	private static void mote(Rig r, FakePlayer player, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		// close to spawn, where entities can be found
		BlockPos at = world.getSpawnPos().withY(290);
		Vec3d middle = at.toCenterPos();
		OrangeMote mote = OrangeMote.spawn(world, at);
		BiConsumer<Double, Float> stand = (away, turn) -> {
			player.refreshPositionAndAngles(middle.x, middle.y - player.getStandingEyeHeight(), middle.z - away, turn, 0);
			player.setHeadYaw(player.getYaw());
		};
		try {
			check.accept(mote.left() == 72_000, "an orange mote lasts an hour, " + mote.left());
			NbtCompound saved = mote.writeNbt(new NbtCompound());
			OrangeMote back = new OrangeMote(ModBlocks.ORANGE_MOTE, world);
			saved.putLong("Until", world.getTime() + 1);
			back.readNbt(saved);
			back.tick();
			check.accept(back.left() == 1 && !back.isRemoved(), "to the tick, through saving");
			saved.putLong("Until", world.getTime());
			back.readNbt(saved);
			back.tick();
			check.accept(back.isRemoved(), "and is gone after that");
			check.accept(!mote.damage(world, world.getDamageSources().generic(), 1_000) && mote.isAlive(), "nothing hurts it");

			for (double away : new double[]{3, 20, Tuning.GLYPH_RANGE - 0.5}) { stand.accept(away, 0f); check.accept(sees(world, player), "whoever looks at it from " + away + " blocks away gets a Blind Spot"); }
			stand.accept(20d, 30f);
			check.accept(sees(world, player), "a glance is enough");
			stand.accept(20d, 45f);
			check.accept(!sees(world, player), "but not looking away");
			stand.accept(Tuning.GLYPH_RANGE + 1, 0f);
			check.accept(!sees(world, player), "nor from too far");
			stand.accept(10d, 0f);
			for (Block b : new Block[]{Blocks.STONE, Blocks.GLASS}) {
				world.setBlockState(at.north(5), b.getDefaultState());
				check.accept(sees(world, player) == (b == Blocks.GLASS), "walls hide it and glass doesn't, " + b);
			}
			world.setBlockState(at.north(5), Blocks.AIR.getDefaultState());
			player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 100));
			check.accept(!sees(world, player), "nobody blinded sees it");
			player.removeStatusEffect(StatusEffects.BLINDNESS);
			Cognitohazards.give(player, Cognitohazard.BLINDNESS);
			stand.accept(25d, 0f);
			check.accept(!sees(world, player), "nor with the Blindness cognitohazard from beyond its fog");
			Cognitohazards.clear(player, Cognitohazard.BLINDNESS);

			stand.accept(3d, 0f);
			check.accept(AnomalyData.of(mote) == AnomalyData.THAUMATURGY_3 && DataToolItem.aimedAt(world, player) == AnomalyData.THAUMATURGY_3, "it gives T3 Thaumaturgy, got " + DataToolItem.aimedAt(world, player));
			stand.accept(8d, 0f);
			check.accept(DataToolItem.aimedAt(world, player) != AnomalyData.THAUMATURGY_3, "from close by only");
		} finally { mote.discard(); }

		check.accept(Cognitohazard.BLIND_SPOT.hazardClass == 'E' && Cognitohazards.give(player, Cognitohazard.BLIND_SPOT), "Blind Spot is a class E cognitohazard");
		Cognitohazards.lay(player);
		Cognitohazards.clearUpTo(player, 'F');
		check.accept(Cognitohazards.has(player, Cognitohazard.BLIND_SPOT), "which no bed or class F cure clears");
		check.accept(Cognitohazards.clearUpTo(player, 'E') == 1, "and a class E one does");
		check.accept(ModBlocks.GLYPHS.stream().noneMatch(b -> ((GlyphBlock) b).hazard == Cognitohazard.BLIND_SPOT), "there is no glyph of it");
		var assets = FabricLoader.getInstance().getModContainer(Paratech.MOD_ID).orElseThrow();
		for (Cognitohazard h : Cognitohazard.values()) check.accept(assets.findPath("assets/paratech/" + h.icon().getPath()).isPresent(), "no icon for " + h);
	}

	private BlastSelftest() {}
}
