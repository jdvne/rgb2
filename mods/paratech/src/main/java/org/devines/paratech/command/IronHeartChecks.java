package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.PistonBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageSources;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.heart.HeartCall;
import org.devines.paratech.heart.HeartThings;
import org.devines.paratech.heart.IronHeartCoreBlock;
import org.devines.paratech.heart.IronHeartCoreBlock.Used;
import org.devines.paratech.heart.IronHeartCoreBlockEntity;
import org.devines.paratech.heart.IronHeartStructure;
import org.devines.paratech.heart.IronHeartStructure.Part;
import org.devines.paratech.heart.IronHearts;
import org.devines.paratech.heart.IronSheetFrameBlock;
import org.devines.paratech.heart.TheHeart;
import org.devines.paratech.machine.BreakingMachineBlock;
import org.devines.paratech.machine.DamageMachineBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/** The self test's part for the Iron Heart. Over spawn, in the only chunks where entities can be looked up; it builds its own and takes it away again. */
final class IronHeartChecks {
	private static final Direction.Axis[] WAYS = {Direction.Axis.X, Direction.Axis.Z};

	private final ServerWorld world;
	private final Rig r;
	private final BiConsumer<Boolean, String> check;
	private final BlockPos at;
	private final FakePlayer player;
	private final DamageSources sources;

	private IronHeartChecks(ServerWorld world, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.check = check;
		r = new Rig(world, world.getSpawnPos().withY(285).add(0, 0, -7), Direction.SOUTH);
		at = r.at(7, 0, 2);
		player = FakePlayer.get(world);
		sources = world.getDamageSources();
	}

	static void run(ServerWorld world, BiConsumer<Boolean, String> check) {
		IronHeartChecks t = new IronHeartChecks(world, check);
		int loaded = world.getChunkManager().getLoadedChunkCount();
		Vec3d was = t.player.getPos();
		ItemStack held = t.player.getMainHandStack();
		t.player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		try {
			for (Runnable part : new Runnable[]{t::made, t::shape, t::building, t::held, t::removed, t::reloaded, t::wounds, t::still, t::machine, t::calling, t::walking, t::water, t::seizing}) {
				t.tidy();
				part.run();
			}
			check.accept(world.getChunkManager().getLoadedChunkCount() <= loaded, "an Iron Heart loads no chunks");
		} finally {
			t.tidy();
			t.player.setPosition(was);
			t.player.setStackInHand(Hand.MAIN_HAND, held);
		}
	}

	private void tidy() {
		for (BlockPos p : BlockPos.iterate(r.at(0, -6, -1), r.at(12, 6, 8))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		for (Entity e : world.getOtherEntities(null, new Box(at).expand(14))) if (!e.isPlayer()) e.discard();
	}

	private IronHeartCoreBlockEntity core() { return (IronHeartCoreBlockEntity) world.getBlockEntity(at); }
	private boolean active() { return world.getBlockState(at).isOf(ModBlocks.IRON_HEART_CORE) && world.getBlockState(at).get(IronHeartCoreBlock.ACTIVE); }
	private List<TheHeart> hearts() { return world.getEntitiesByClass(TheHeart.class, new Box(at).expand(8), e -> true); }
	private List<ItemEntity> lying() { return world.getEntitiesByClass(ItemEntity.class, new Box(at).expand(8), e -> true); }
	private int ingots() { return lying().stream().filter(e -> e.getStack().isOf(Items.IRON_INGOT)).mapToInt(e -> e.getStack().getCount()).sum(); }
	private void tick(int ticks) { for (int i = 0; i < ticks; i++) core().serverTick(world); }
	private void put(BlockPos p, BlockState state) { world.setBlockState(p, state, Block.NOTIFY_LISTENERS); }

	private TheHeart start(Direction.Axis axis) {
		Rigs.ironHeart(world, at, axis, 0);
		core().activate(world, axis);
		tick(1);
		return core().heart();
	}

	private List<BlockPos> frames() { return IronHeartStructure.spots(core().axis()).stream().filter(s -> s.part() == Part.FRAME).map(s -> at.add(s.offset())).toList(); }
	private int rusted() { return IronHeartStructure.look(world, at, core().axis()).rusted(); }
	private void rust(int n) { for (BlockPos p : frames()) put(p, world.getBlockState(p).with(IronSheetFrameBlock.RUSTED, n-- > 0)); }

	// ---- what it is made of -------------------------------------------------------------------------------------------------

	private void made() {
		ItemStack out = Selftest.craft(world, ".S.S.S.S.", 'S', Rigs.named("hyper_compressed_iron_sheet", 1).getItem());
		check.accept(out.isOf(ModBlocks.IRON_SHEET_FRAME.asItem()) && out.getCount() == 4, "four sheets craft four Iron Sheet Frames, got " + out);
		Rigs.build(r, "iron_heart");
		ReconstitutionTableBlockEntity table = r.be(3, 4, 0, ReconstitutionTableBlockEntity.class);
		check.accept(table.preview().isOf(ModBlocks.IRON_HEART_CORE.asItem()) && table.preview().getCount() == 1, "the table makes an Iron Heart Core, got " + table.preview());
		table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.PROCESSING_2));
		check.accept(table.preview().isEmpty(), "not with the processing data alone");
		table.setStack(ReconstitutionTableBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.THAUMATURGY_3));
		check.accept(table.preview().isEmpty(), "nor with the thaumaturgy data alone");
		table.clear();
		for (boolean rusted : new boolean[]{false, true}) {
			var drops = Block.getDroppedStacks(ModBlocks.IRON_SHEET_FRAME.getDefaultState().with(IronSheetFrameBlock.RUSTED, rusted), world, at, null, null, new ItemStack(Items.STONE_PICKAXE));
			check.accept(drops.size() == 1 && ItemStack.areEqual(drops.getFirst(), new ItemStack(ModBlocks.IRON_SHEET_FRAME)), "a frame drops a clean one, rusted or not, got " + drops);
		}
		List<Text> lines = new ArrayList<>();
		ModBlocks.IRON_SHEET_FRAME.asItem().appendTooltip(new ItemStack(ModBlocks.IRON_SHEET_FRAME), net.minecraft.item.Item.TooltipContext.create(world), lines, net.minecraft.item.tooltip.TooltipType.BASIC);
		String says = lines.stream().map(Text::getString).collect(Collectors.joining(" "));
		check.accept(says.equals("A light but sturdy frame. Gets rusty when in contact with water, so keep it away from that unless you don't want it to work."), "the frame's description, word for word, got " + says);
	}

	private void shape() {
		int[] want = {62, 40, 20, 2};
		for (Direction.Axis axis : WAYS) {
			var spots = IronHeartStructure.spots(axis);
			boolean right = spots.size() == 124 && IronHeartStructure.FRAMES == 62;
			for (Part part : Part.values()) right &= spots.stream().filter(s -> s.part() == part).count() == want[part.ordinal()];
			for (var s : spots) right &= IronHeartStructure.part(axis, s.offset().getX(), s.offset().getY(), s.offset().getZ()) == s.part()
				&& spots.stream().anyMatch(o -> o.part() == s.part() && o.offset().equals(new BlockPos(-s.offset().getX(), -s.offset().getY(), -s.offset().getZ())));
			right &= IronHeartStructure.part(axis, 0, 0, 0) == null && IronHeartStructure.part(axis, 3, 0, 0) == null && IronHeartStructure.part(axis, axis == Direction.Axis.X ? 2 : 0, 0, axis == Direction.Axis.X ? 0 : 2) == Part.AIR;
			check.accept(right, "62 sheet frames, 40 gearbox frames, 20 bars and two hollows along " + axis + ", the same from either end");
		}
		check.accept(!IronHeartStructure.seized(46) && IronHeartStructure.seized(47), "47 of 62 rusted frames are three quarters, 46 are not");
	}

	private void building() {
		put(at, ModBlocks.IRON_HEART_CORE.getDefaultState());
		check.accept(IronHeartCoreBlock.use(world, at, player) == Used.BLUEPRINT && IronHeartCoreBlock.use(world, at, player) == Used.WRONG && IronHeartCoreBlock.use(world, at, player) == Used.BLUEPRINT, "on its own, it shows the blueprint, then takes it away, and so on");
		for (Direction.Axis axis : WAYS) {
			tidy();
			Rigs.ironHeart(world, at, axis, 0);
			check.accept(IronHeartStructure.mistakes(world, at, axis) == 0, "the rig has all of it");
			int bad = 0;
			for (var s : IronHeartStructure.spots(axis)) {
				BlockPos p = at.add(s.offset());
				BlockState was = world.getBlockState(p);
				put(p, s.part() == Part.AIR ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState());
				if (IronHeartStructure.mistakes(world, at, axis) != 1 || IronHeartCoreBlock.use(world, at, player) == Used.ACTIVATED) bad++;
				put(p, was);
			}
			check.accept(bad == 0 && !active(), "it doesn't start with any one block wrong, got " + bad + " that don't matter");
			BlockPos frame = frames().getFirst();
			put(frame, world.getBlockState(frame).with(IronSheetFrameBlock.RUSTED, true));
			check.accept(IronHeartCoreBlock.use(world, at, player) != Used.ACTIVATED, "nor with a rusted frame");
			put(frame, world.getBlockState(frame).with(IronSheetFrameBlock.RUSTED, false));
			player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.STICK));
			check.accept(click(frame) == ActionResult.PASS && !active(), "a part does nothing with something in hand");
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
			check.accept(click(frame).isAccepted() && active() && core().axis() == axis, "an empty hand on any part starts it, hollows along " + axis);
			check.accept(IronHeartStructure.mistakes(world, at, axis) == 0 && hearts().size() == 1, "its blocks stay what they are, and The Heart is there");
			check.accept(IronHeartCoreBlock.use(world, at, player) == Used.RUNNING && click(frame) == ActionResult.PASS, "running, it needs no more clicks");
		}
	}

	private ActionResult click(BlockPos p) { return UseBlockCallback.EVENT.invoker().interact(player, world, Hand.MAIN_HAND, new BlockHitResult(p.toCenterPos(), Direction.UP, p, false)); }

	// ---- that it can't be broken, and is ordinary again after ----------------------------------------------------------------------

	private int soft() {
		int n = world.getBlockState(at).getHardness(world, at) < 0 ? 0 : 1;
		for (var s : IronHeartStructure.spots(Direction.Axis.X)) if (s.part() != Part.AIR && world.getBlockState(at.add(s.offset())).getHardness(world, at.add(s.offset())) >= 0) n++;
		return n;
	}

	private void held() {
		Rigs.ironHeart(world, at, Direction.Axis.X, 0);
		check.accept(soft() == 123, "before it runs, all 123 blocks can be broken, got " + soft());
		start(Direction.Axis.X);
		check.accept(soft() == 0, "once it runs, none can, got " + soft());
		int broken = 0, moved = 0;
		List<BlockPos> parts = new ArrayList<>(List.of(at));
		IronHeartStructure.spots(Direction.Axis.X).stream().filter(s -> s.part() != Part.AIR).forEach(s -> parts.add(at.add(s.offset())));
		for (BlockPos p : parts) {
			BlockState state = world.getBlockState(p);
			if (state.calcBlockBreakingDelta(player, world, p) > 0 || player.interactionManager.tryBreakBlock(p) || world.breakBlock(p, true, player) || world.removeBlock(p, false) || world.getBlockState(p) != state) broken++;
			if (PistonBlock.isMovable(state, world, p, Direction.EAST, true, Direction.EAST)) moved++;
		}
		check.accept(broken == 0 && moved == 0, "neither a player, a wither nor a dragon breaks it and no piston moves it, got " + broken + " broken and " + moved + " moved");
		for (Vec3d from : new Vec3d[]{at.toCenterPos().add(3.5, 0, 0), at.toCenterPos().add(2, 0, 0), at.toCenterPos().add(0, 3.5, 0)}) {
			WitherSkullEntity skull = EntityType.WITHER_SKULL.create(world, SpawnReason.COMMAND);
			skull.setCharged(true);
			world.createExplosion(skull, from.x, from.y, from.z, 7, false, World.ExplosionSourceType.MOB);
		}
		check.accept(IronHeartStructure.mistakes(world, at, Direction.Axis.X) == 0 && active(), "a wither's explosions, outside and in its hollow, leave it whole");
		r.machine(7, 4, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
		r.set(7, 3, 0, ModBlocks.BREAKING_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, r.right.getOpposite()));
		r.be(7, 3, 0, MachineBlockEntity.class).setEnergy(Rf.BREAKER_MAX);
		Rig.fastForward(world, r.at(7, 3, 0), 1, 400);
		check.accept(IronHeartStructure.mistakes(world, at, Direction.Axis.X) == 0, "nor does a Breaking Machine");
		BlockPos beside = r.at(7, 3, 0);
		check.accept(world.getBlockState(beside).getHardness(world, beside) > 0 && !IronHearts.holds(world, at.add(2, 0, 0)), "what is beside it and in its hollows is ordinary");
	}

	private void removed() {
		start(Direction.Axis.X);
		BlockPos part = frames().get(20);
		world.setBlockState(part, Blocks.AIR.getDefaultState());
		tick(1);
		check.accept(!active() && hearts().isEmpty() && IronHeartStructure.mistakes(world, at, Direction.Axis.X) == 1, "a part taken by a command stops it, and The Heart is gone");
		check.accept(world.breakBlock(frames().getFirst(), false), "and its blocks can be broken again");
		tidy();
		start(Direction.Axis.X);
		world.setBlockState(at, Blocks.STONE.getDefaultState());
		check.accept(hearts().isEmpty() && soft() == 124 - 1, "without its core, The Heart is gone at once and every block is ordinary, got " + hearts().size() + " and " + soft());
		tidy();
		TheHeart heart = start(Direction.Axis.X);
		world.setBlockState(at, world.getBlockState(at).with(IronHeartCoreBlock.ACTIVE, false));
		heart.tick();
		check.accept(hearts().isEmpty() && soft() == 123, "switched off by a command, it is the same");
		tidy();
		TheHeart stray = HeartThings.THE_HEART.create(world, SpawnReason.COMMAND);
		stray.refreshPositionAndAngles(at, 0, 0);
		world.spawnEntity(stray);
		stray.tick();
		check.accept(hearts().isEmpty(), "one without a core doesn't last a tick");
	}

	/** As when its chunk is unloaded and comes back, or the game is restarted. */
	private void reloaded() {
		TheHeart before = start(Direction.Axis.Z);
		before.damage(world, sources.playerAttack(player), 13);
		tick(500);
		NbtCompound saved = core().createNbtWithIdentifyingData(world.getRegistryManager());
		check.accept(!before.saveSelfNbt(new NbtCompound()), "The Heart itself is never saved");
		world.removeBlockEntity(at);
		world.addBlockEntity(BlockEntity.createFromNbt(at, world.getBlockState(at), saved, world.getRegistryManager()));
		check.accept(IronHearts.holds(world, at) && IronHearts.holds(world, at.add(-2, -2, -2)), "after a reload it can't be broken, before its first tick");
		tick(1);
		before.tick();
		check.accept(active() && hearts().size() == 1 && hearts().getFirst() == core().heart() && core().heart() != before, "and has one Heart, got " + hearts().size());
		check.accept(core().hurt() == 13 && core().quiet() == 501, "and remembers its wounds and how long it was left alone, got " + core().hurt() + " and " + core().quiet());
		tick(20);
		check.accept(hearts().size() == 1, "still one later");
		core().heart().discard();
		tick(1);
		check.accept(hearts().size() == 1, "and again one if something takes it away");
	}

	// ---- The Heart -----------------------------------------------------------------------------------------------------------------

	private boolean hit(TheHeart heart, DamageSource by, float amount) { heart.timeUntilRegen = 0; return heart.damage(world, by, amount); }

	private void wounds() {
		TheHeart heart = start(Direction.Axis.X);
		DamageSource blow = sources.playerAttack(player);
		player.setPosition(at.toCenterPos().add(5, -2, 0));
		check.accept(hit(heart, blow, 19.5f) && ingots() == 0 && hit(heart, blow, 0.5f) && ingots() == 1, "half a heart short of ten it drops nothing, and then an iron ingot, got " + ingots());
		check.accept(lying().stream().allMatch(e -> e.getX() > at.getX() + 3 && !heart.getBoundingBox().contains(e.getPos())), "outside, on the side of whoever hit it");
		hit(heart, blow, 50);
		check.accept(ingots() == 3 && core().hurt() == 10, "a blow of 25 hearts gives two and counts the rest, got " + ingots() + " and " + core().hurt());
		heart.timeUntilRegen = 0;
		check.accept(heart.damage(world, blow, 5) && !heart.damage(world, blow, 5) && core().hurt() == 15, "two blows at once count once, as with any creature");
		for (int i = 0; i < 20; i++) heart.tick();
		check.accept(heart.damage(world, blow, 1) && core().hurt() == 16, "and a second later again");
		lying().forEach(Entity::discard);
		hit(heart, blow, 1e9f);
		check.accept(ingots() == 64 && core().hurt() == 16, "no blow gives more than a stack, got " + ingots());
		check.accept(heart.isAlive() && heart.getHealth() == heart.getMaxHealth() && hearts().size() == 1, "and it is none the worse");
		MobEntity zombie = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
		zombie.refreshPositionAndAngles(r.at(3, 0, 0), 0, 0);
		float was = core().hurt();
		heart.timeUntilRegen = 0;
		check.accept(zombie.tryAttack(world, heart) && core().hurt() == was + 3, "a zombie's blow counts, got " + (core().hurt() - was));
		check.accept(hit(heart, sources.explosion(null, null), 0.5f) && core().hurt() == was + 3.5f, "and an explosion");
		for (DamageSource s : new DamageSource[]{sources.cactus(), sources.inFire(), sources.lava(), sources.inWall(), sources.outOfWorld(), sources.genericKill(), sources.generic(), sources.drown()}) check.accept(!hit(heart, s, 100), s.getName() + " doesn't hurt it");
		heart.kill(world);
		tick(1);
		check.accept(core().hurt() == was + 3.5f && core().heart() == heart && !heart.isRemoved(), "nor does /kill");
		check.accept(!zombie.canTarget(heart) && !EntityType.WARDEN.create(world, SpawnReason.COMMAND).isValidTarget(heart) && heart.getType().isIn(EntityTypeTags.WITHER_FRIENDS), "but no creature goes after it by itself");
	}

	private void still() {
		TheHeart heart = start(Direction.Axis.X);
		Vec3d home = heart.getPos();
		heart.move(MovementType.PISTON, new Vec3d(1, 1, 1));
		heart.takeKnockback(5, 1, 1);
		heart.addVelocity(3, 3, 3);
		for (int i = 0; i < 20; i++) heart.tick();
		check.accept(heart.getPos().equals(home) && !heart.isPushable() && !heart.canBeLeashed() && !heart.startRiding(EntityType.PIG.create(world, SpawnReason.COMMAND), true), "nothing moves The Heart");
		heart.setPosition(home.add(20, 0, 0));
		tick(1);
		check.accept(heart.getPos().equals(home) && hearts().size() == 1, "and if it is teleported, it is back at once");
		Box box = heart.getBoundingBox(), blocks = new Box(at).expand(2);
		check.accept(box.contains(blocks.minX, blocks.minY, blocks.minZ) && box.getLengthX() < 5.2 && box.getLengthX() > 5 && Math.abs(box.getCenter().distanceTo(at.toCenterPos())) < 0.01, "it is as big as the structure, and a hair more");
		check.accept(!heart.getType().isSaveable() && !heart.getType().isSummonable() && heart.cannotDespawn() && heart.canHit() && !heart.intersectionChecked, "it isn't saved or summoned, doesn't despawn, can be hit and doesn't keep blocks from being placed");
	}

	private void machine() {
		Rigs.build(r, "iron_heart_active");
		DamageMachineBlockEntity machine = r.be(7, 3, 0, DamageMachineBlockEntity.class);
		TheHeart heart = core().heart();
		check.accept(heart != null && active() && core().axis() == r.forward.getAxis(), "the rig runs, a hollow to the front");
		Rig.fastForward(world, r.at(7, 3, 0), 3, 60);
		check.accept(core().hurt() == 0, "the lever holds the Damage Machine off");
		r.set(7, 3, 1, Blocks.AIR);
		for (int i = 0; i < 4; i++) {
			heart.timeUntilRegen = 0;
			Rig.fastForward(world, r.at(7, 3, 0), 3, Rf.DAMAGE_TICKS);
		}
		check.accept(machine.count(Items.IRON_INGOT) == 2 && lying().isEmpty() && core().quiet() <= Rf.DAMAGE_TICKS, "four blows of the Damage Machine give it two iron ingots, and it keeps them, got " + machine.count(Items.IRON_INGOT) + " and " + lying().size() + " on the ground");
	}

	// ---- calling ---------------------------------------------------------------------------------------------------------------------

	private void calling() {
		TheHeart heart = start(Direction.Axis.X);
		tick(Tuning.HEART_PATIENCE - 2);
		check.accept(Tuning.HEART_PATIENCE == 10 * 60 * 20 && !core().calls(), "a tick short of ten minutes it is quiet");
		tick(1);
		check.accept(core().calls(), "then it calls");
		Vec3d middle = at.toCenterPos();
		player.setPosition(middle.add(Tuning.HEART_RANGE - 0.5, 0, 0));
		check.accept(core().reaches(player) && core().call(world, List.of(player)) == 1 && core().call(world, List.of(player)) == 0, "whoever is in reach is told, once");
		check.accept(HeartThings.WAIL.fixedRange().equals(java.util.Optional.of(Tuning.HEART_RANGE)) && HeartThings.DRONE.fixedRange().equals(HeartThings.WAIL.fixedRange()), "it is heard as far as it calls");
		player.setPosition(middle.add(0, 0, Tuning.HEART_RANGE + 0.5));
		check.accept(!core().reaches(player), "and nobody further off is called");
		player.setPosition(middle.add(5, 0, 0));
		hit(heart, sources.playerAttack(player), 1);
		check.accept(!core().calls() && core().quiet() == 0, "a blow makes it stop");
		tick(Tuning.HEART_PATIENCE - 1);
		check.accept(!core().calls(), "and it takes ten minutes again");
		tick(1);
		check.accept(core().calls() && core().call(world, List.of(player)) == 1, "before they are told again");
		world.setBlockState(frames().getFirst(), Blocks.AIR.getDefaultState());
		tick(1);
		check.accept(!active() && !core().calls(), "stopped, it doesn't call");
		tidy();
		Rigs.build(r, "iron_heart_calling");
		tick(99);
		boolean before = core().calls();
		tick(1);
		check.accept(!before && core().calls(), "the rig starts calling after five seconds");
	}

	/** Whichever way a player looks, the steps lead straight there, as vanilla turns keys into movement. */
	private void walking() {
		int bad = 0;
		for (int yaw = -180; yaw < 180; yaw += 7) for (int way = 0; way < 360; way += 11) {
			double dx = 30 * Math.cos(Math.toRadians(way)), dz = 30 * Math.sin(Math.toRadians(way)), sin = Math.sin(Math.toRadians(yaw)), cos = Math.cos(Math.toRadians(yaw));
			float[] keys = HeartCall.steer(dx, dz, yaw);
			double x = keys[0] * cos - keys[1] * sin, z = keys[1] * cos + keys[0] * sin;
			if (Math.abs(x - dx / 30) > 0.01 || Math.abs(z - dz / 30) > 0.01) bad++;
		}
		check.accept(bad == 0, "an idle player walks straight to it, whichever way they look, got " + bad + " wrong");
		check.accept(HeartCall.steer(3.8, -3.8, 50) == null && HeartCall.steer(0, 0, 0) == null && HeartCall.steer(4, 0, 0) != null, "and stops beside it");
	}

	// ---- rust --------------------------------------------------------------------------------------------------------------------------

	private void water() {
		BlockPos p = r.at(4, 0, 0);
		BlockState clean = ModBlocks.IRON_SHEET_FRAME.getDefaultState(), flowing = Blocks.WATER.getDefaultState().with(FluidBlock.LEVEL, 5), slab = Blocks.STONE_SLAB.getDefaultState();
		for (Direction d : Direction.values()) for (BlockState wet : new BlockState[]{Blocks.WATER.getDefaultState(), flowing, slab.with(Properties.WATERLOGGED, true)}) {
			world.setBlockState(p, clean);
			world.setBlockState(p.offset(d), wet);
			boolean came = world.getBlockState(p).get(IronSheetFrameBlock.RUSTED);
			put(p, Blocks.AIR.getDefaultState());
			world.setBlockState(p, clean);
			boolean placed = world.getBlockState(p).get(IronSheetFrameBlock.RUSTED);
			put(p.offset(d), Blocks.AIR.getDefaultState());
			check.accept(came && placed, "water " + d + " of a frame rusts it, whichever came first: " + wet);
		}
		world.setBlockState(p, clean);
		for (BlockState dry : new BlockState[]{slab, Blocks.LAVA.getDefaultState(), Blocks.ICE.getDefaultState()}) world.setBlockState(p.up(), dry);
		world.setBlockState(p.add(1, 1, 0), Blocks.WATER.getDefaultState());
		check.accept(!world.getBlockState(p).get(IronSheetFrameBlock.RUSTED), "nothing else does, nor water at an edge");
	}

	private void seizing() {
		start(Direction.Axis.X);
		rust(46);
		tick(1);
		check.accept(active() && rusted() == 46, "with 46 rusted frames it runs");
		tick(Tuning.HEART_MEND - 2);
		int before = rusted();
		tick(1);
		check.accept(before == 46 && rusted() == 45, "and cleans one every " + Tuning.HEART_MEND + " ticks, got " + rusted());
		tick(45 * Tuning.HEART_MEND);
		check.accept(rusted() == 0 && active(), "until all are clean, got " + rusted());
		// a corner of it, in water that stays: that frame touches nothing else
		BlockPos corner = frames().stream().min(Comparator.comparingInt(q -> q.getX() + q.getY() + q.getZ())).orElseThrow();
		world.setBlockState(corner.west(), Blocks.WATER.getDefaultState());
		check.accept(rusted() == 1, "water rusts a running one's frames too, got " + rusted());
		tick(3 * Tuning.HEART_MEND);
		check.accept(rusted() == 1 && active(), "but one in the water stays rusted");
		put(corner.west(), Blocks.AIR.getDefaultState());
		tick(Tuning.HEART_MEND);
		check.accept(rusted() == 0, "until the water is gone");
		rust(47);
		tick(1);
		check.accept(!active() && hearts().isEmpty() && rusted() == 47 && IronHeartStructure.mistakes(world, at, Direction.Axis.X) == 47, "with 47 it stops, and is its blocks again, rusted as they were");
		core().serverTick(world);
		tick(2 * Tuning.HEART_MEND);
		check.accept(rusted() == 47 && IronHeartCoreBlock.use(world, at, player) != Used.ACTIVATED, "which don't clean themselves, and it won't start with them");
		tidy();
		Rigs.build(r, "iron_heart_rusting");
		tick(1);
		BlockPos last = frames().stream().filter(q -> !world.getBlockState(q).get(IronSheetFrameBlock.RUSTED)).findFirst().orElseThrow();
		check.accept(active() && rusted() == 46, "the rig has 46");
		world.setBlockState(last, world.getBlockState(last).with(IronSheetFrameBlock.RUSTED, true));
		tick(1);
		check.accept(!active(), "and one more stops it");
	}
}
