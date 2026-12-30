package org.devines.cheloniculture.tutorial;

import net.minecraft.block.Blocks;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.automation.Cargo;
import org.devines.cheloniculture.automation.MachineBlockEntity;
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.automation.NurseryBlockEntity;
import org.devines.cheloniculture.automation.NurseryRealm;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.automation.TankBlockEntity;
import org.devines.cheloniculture.automation.TubeBlockEntity;
import org.devines.cheloniculture.automation.TideFrameBlock;
import org.devines.cheloniculture.automation.TideGateBlockEntity;
import org.devines.cheloniculture.behavior.Farmer;
import org.devines.cheloniculture.behavior.FarmerTask;
import org.devines.cheloniculture.behavior.Harvest;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerState;
import org.devines.cheloniculture.behavior.MinerTask;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.command.ChelonicultureCommand;
import org.devines.cheloniculture.command.FarmerCommands;
import org.devines.cheloniculture.behavior.TurtleBrain;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.tryitout.Scene;
import org.devines.tryitout.Tutorial;
import org.devines.tryitout.TutorialProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * Cheloniculture's tutorials for the Try It Out menu. Text is in this mod's lang file under
 * {@code tutorial.cheloniculture.<name>}. Each scene starts from flat grass with the player at (0, 0, -8) looking south
 * (+z); +x is on their left.
 */
public class ChelonicultureTutorials implements TutorialProvider {

	private static Identifier id(String path) { return Identifier.of(Cheloniculture.MOD_ID, path); }

	@Override
	public void registerTutorials() {
		Tutorial.builder(id("genetics")).mods(Cheloniculture.MOD_ID).order(10).icon(() -> ModItems.GENOME_SCANNER)
			.scene("meet", s -> {
				pen(s);
				TurtleType[] types = {TurtleTypes.GREEN, TurtleTypes.RED, TurtleTypes.YELLOW, TurtleTypes.BLUE, TurtleTypes.SOFT, TurtleTypes.IRON};
				for (int i = 0; i < types.length; i++) turtle(s, types[i], -3.5 + i * 1.4, 2, false, false);
				s.give(new ItemStack(ModItems.GENOME_SCANNER), new ItemStack(ModItems.TAGGING_PLIERS), new ItemStack(Items.NAME_TAG, 16));
			})
			.expect("six turtles in the pen", s -> s.entities(TurtleEntity.class).size() == 6)
			.expect("the player has a scanner", s -> s.player().getInventory().contains(new ItemStack(ModItems.GENOME_SCANNER)))
			.action("genes", s -> {
				TurtleEntity good = turtle(s, TurtleTypes.RED, -2, 0, false, false), bad = turtle(s, TurtleTypes.RED, 2, 0, false, false);
				TurtleHooks.setGenome(good, TurtleHooks.genomeOf(good).withTraits(List.of(Trait.FAST, Trait.HEALTHY, Trait.ARMORED)));
				TurtleHooks.setGenome(bad, TurtleHooks.genomeOf(bad).withTraits(List.of(Trait.SLOW, Trait.SICKLY)));
				s.say(net.minecraft.text.Text.translatable("tutorial.cheloniculture.genetics.genes.say"));
			})
			.expect("two more turtles", s -> s.entities(TurtleEntity.class).size() == 8)
			.text("tags")
			.register();

		Tutorial.builder(id("breeding")).mods(Cheloniculture.MOD_ID).order(20).icon(() -> Items.TURTLE_EGG)
			.scene("beach", s -> {
				beach(s);
				tagged(turtle(s, TurtleTypes.RED, -1, 2, false, true));
				tagged(turtle(s, TurtleTypes.YELLOW, 1, 2, false, true));
				s.give(new ItemStack(Items.SEAGRASS, 32), new ItemStack(ModItems.GENOME_SCANNER));
			})
			.expect("a pair in love", s -> s.entities(TurtleEntity.class).stream().filter(TurtleEntity::isInLove).count() == 2)
			.action("more", s -> {
				tagged(turtle(s, TurtleTypes.BLUE, -3, 3, false, true));
				tagged(turtle(s, TurtleTypes.YELLOW, -4, 3, false, true));
				tagged(turtle(s, TurtleTypes.RED, 3, 3, false, true));
				tagged(turtle(s, TurtleTypes.BLUE, 4, 3, false, true));
				for (TurtleEntity t : s.entities(TurtleEntity.class)) if (!t.isBaby()) { t.setBreedingAge(0); t.setLoveTicks(600); }
			})
			.expect("every adult is in love", s -> s.entities(TurtleEntity.class).stream().allMatch(t -> t.isBaby() || t.isInLove()))
			.action("net", s -> {
				// a laid red x yellow clutch and a soft x hard one, ready to scoop up and move
				int[][] at = {{-5, 5}, {5, 5}};
				TurtleType[][] parents = {{TurtleTypes.RED, TurtleTypes.YELLOW}, {TurtleTypes.SOFT, TurtleTypes.HARD}};
				for (int i = 0; i < 2; i++) {
					s.set(at[i][0], 0, at[i][1], Blocks.TURTLE_EGG.getDefaultState().with(net.minecraft.block.TurtleEggBlock.EGGS, 3));
					TurtleHooks.recordClutch(s.world(), s.pos(at[i][0], 0, at[i][1]),
						org.devines.cheloniculture.genetics.Genetics.wild(parents[i][0], s.random()), org.devines.cheloniculture.genetics.Genetics.wild(parents[i][1], s.random()));
				}
				s.give(new ItemStack(ModItems.EGG_NET));
			})
			.expect("two clutches of three eggs wait on the sand", s -> s.get(-5, 0, 5).isOf(Blocks.TURTLE_EGG) && s.get(5, 0, 5).isOf(Blocks.TURTLE_EGG)
				&& TurtleHooks.findClutch(s.world(), s.pos(5, 0, 5)) != null)
			.text("odds")
			.register();

		Tutorial.builder(id("incubator")).mods(Cheloniculture.MOD_ID).order(30).icon(() -> ModBlocks.INCUBATOR_ITEM)
			.scene("setup", s -> {
				s.fill(-5, -1, 0, 5, -1, 7, Blocks.SAND);
				s.set(0, 0, 4, ModBlocks.INCUBATOR);
				IncubatorBlockEntity inc = s.blockEntity(0, 0, 4, IncubatorBlockEntity.class);
				inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 16));
				inc.setStack(IncubatorBlockEntity.SLOT_TAGS, new ItemStack(Items.NAME_TAG, 4));
				IncubatorBlockEntity.tryAbsorb(s.world(), s.pos(0, 0, 4), wild(s, TurtleTypes.RED), wild(s, TurtleTypes.YELLOW), 3);
				turtle(s, TurtleTypes.RED, -2, 2, false, true);
				turtle(s, TurtleTypes.YELLOW, 2, 2, false, true);
				s.give(new ItemStack(Items.COAL, 16), new ItemStack(Items.NAME_TAG, 8), new ItemStack(ModItems.GENOME_SCANNER), new ItemStack(ModBlocks.INCUBATOR_ITEM));
			})
			.expect("the incubator holds a clutch", s -> s.blockEntity(0, 0, 4, IncubatorBlockEntity.class).clutchCount() == 1)
			.action("hatch", s -> {
				IncubatorBlockEntity inc = s.blockEntity(0, 0, 4, IncubatorBlockEntity.class);
				if (inc == null) return;
				BlockPos p = s.pos(0, 0, 4);
				for (int i = 0; i < IncubatorBlockEntity.BASE_HATCH_TICKS * 2 && inc.clutchCount() > 0; i++)
					IncubatorBlockEntity.tick(s.world(), p, s.world().getBlockState(p), inc);
			})
			.expect("the clutch hatched into tagged babies", s -> s.blockEntity(0, 0, 4, IncubatorBlockEntity.class).clutchCount() == 0
				&& s.entities(TurtleEntity.class).stream().anyMatch(t -> t.isBaby() && TurtleHooks.isTagged(t)))
			.register();

		Tutorial.builder(id("nests")).mods(Cheloniculture.MOD_ID).order(35).icon(() -> Items.SUSPICIOUS_GRAVEL)
			.scene("dig", s -> {
				s.fill(-9, -1, 0, -1, -1, 8, Blocks.SAND); // a beach on your right
				s.fill(1, -1, 0, 9, -1, 8, Blocks.STONE); // a stony shore on your left
				nest(s, org.devines.cheloniculture.world.RuinStructure.Kind.NEST, -7);
				nest(s, org.devines.cheloniculture.world.RuinStructure.Kind.GRAVEL_NEST, 3);
				s.set(0, 0, 7, ModBlocks.INCUBATOR);
				s.blockEntity(0, 0, 7, IncubatorBlockEntity.class).setStack(IncubatorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 16));
				s.give(new ItemStack(Items.BRUSH), new ItemStack(ModItems.GENOME_SCANNER), new ItemStack(ModBlocks.INCUBATOR_ITEM));
			})
			.expect("a sand nest and a gravel nest, each with a clutch to brush out", s -> count(s, Blocks.SUSPICIOUS_SAND) >= 1 && count(s, Blocks.SUSPICIOUS_GRAVEL) >= 2)
			.action("hatch", s -> {
				IncubatorBlockEntity inc = s.blockEntity(0, 0, 7, IncubatorBlockEntity.class);
				if (inc == null) return;
				for (var pool : List.of(org.devines.cheloniculture.world.NestEggs.Pool.NEST, org.devines.cheloniculture.world.NestEggs.Pool.GRAVEL))
					inc.addEggs(2, org.devines.cheloniculture.world.NestEggs.roll(pool, s.random()), s.random());
				BlockPos p = s.pos(0, 0, 7);
				for (int i = 0; i < IncubatorBlockEntity.BASE_HATCH_TICKS * 4 && inc.clutchCount() > 0; i++)
					IncubatorBlockEntity.tick(s.world(), p, s.world().getBlockState(p), inc);
			})
			.expect("both wild clutches hatched", s -> s.blockEntity(0, 0, 7, IncubatorBlockEntity.class).clutchCount() == 0
				&& s.entities(TurtleEntity.class).stream().filter(TurtleEntity::isBaby).count() >= 4)
			.text("where")
			.register();

		Tutorial.builder(id("tank")).mods(Cheloniculture.MOD_ID).order(40).icon(() -> ModAutomation.TANK)
			.scene("tank", s -> {
				BlockPos controller = ChelonicultureCommand.buildTank(s.world(), s.pos(-2, 0, 2), 4, 4);
				if (s.world().getBlockEntity(controller) instanceof TankBlockEntity tank) tank.validate();
				s.view(-6, 0, -3, -2, 1, 3);
				for (TurtleType t : List.of(TurtleTypes.LARGE, TurtleTypes.SMALL, TurtleTypes.RAINBOW, TurtleTypes.DIAMOND))
					s.give(carrier(s, t, false));
				s.give(new ItemStack(Items.SEAGRASS, 64), new ItemStack(ModItems.TURTLE_CARRIER, 4),
					ModPotions.stack(ModPotions.GENE_CATALYST), ModPotions.stack(ModPotions.GENETIC_STABILIZER));
			})
			.expect("the tank formed", s -> s.blockEntity(-3, 1, 2, TankBlockEntity.class) != null)
			.action("fill", s -> {
				TankBlockEntity tank = s.blockEntity(-3, 1, 2, TankBlockEntity.class);
				if (tank == null) return;
				for (TurtleType t : List.of(TurtleTypes.RED, TurtleTypes.YELLOW, TurtleTypes.BLUE, TurtleTypes.PURPLE))
					tank.receive(Cargo.of(StoredTurtle.of(wild(s, t).withBred(true), false)));
				tank.match(0, 1);
				tank.match(2, 3);
				tank.setStack(0, new ItemStack(Items.SEAGRASS, 64));
			})
			.text("modifiers")
			.scene("build", s -> {
				s.give(new ItemStack(ModAutomation.TANK_FRAME, 64), new ItemStack(ModAutomation.TANK_GLASS, 64), new ItemStack(ModAutomation.TANK_GLASS, 64),
					new ItemStack(ModAutomation.TANK, 1), new ItemStack(Blocks.SAND, 64), new ItemStack(Items.WATER_BUCKET));
			})
			.register();

		Tutorial.builder(id("automation")).mods(Cheloniculture.MOD_ID).order(50).icon(() -> ModAutomation.SMALL_TUBE)
			.scene("chain", s -> {
				farm(s);
				s.view(2, 5, -9, 2, 0, 3);
				s.give(new ItemStack(ModAutomation.SMALL_TUBE, 32), new ItemStack(ModAutomation.LARGE_TUBE, 32), new ItemStack(Items.SEAGRASS, 64),
					new ItemStack(ModItems.GENOME_SCANNER));
			})
			.expect("the tank formed with its four turtles", s -> s.blockEntity(-6, 2, 3, TankBlockEntity.class) != null
				&& s.blockEntity(-6, 2, 3, TankBlockEntity.class).shape() != null && s.blockEntity(-6, 2, 3, TankBlockEntity.class).turtles().size() == 4)
			.expect("the incubator holds a clutch", s -> s.blockEntity(2, 0, 6, IncubatorBlockEntity.class) != null
				&& s.blockEntity(2, 0, 6, IncubatorBlockEntity.class).clutchCount() == 1)
			.expect("the nursery formed with four babies", s -> nursery(s, 5, 6) != null && nursery(s, 5, 6).formed())
			.expect("the tide gate is in water", s -> s.blockEntity(9, 0, -2, TideGateBlockEntity.class) != null
				&& s.blockEntity(9, 0, -2, TideGateBlockEntity.class).inWater())
			.action("skip", s -> {
				List<BlockPos> machines = new ArrayList<>();
				for (BlockPos p : BlockPos.iterate(s.pos(-8, -1, -4), s.pos(12, 4, 10))) {
					var be = s.world().getBlockEntity(p);
					if (be instanceof TubeBlockEntity || be instanceof MachineBlockEntity || be instanceof IncubatorBlockEntity) machines.add(p.toImmutable());
				}
				for (int i = 0; i < 6000; i++) ChelonicultureCommand.tickMachines(s.world(), machines); // five minutes
			})
			// the tank pairs may lay new clutches meanwhile, so look for the wooden one the scene started with
			.expect("the incubator's first clutch hatched and moved on", s -> s.blockEntity(2, 0, 6, IncubatorBlockEntity.class).clutches().stream()
				.noneMatch(c -> c.mother().type().equals(TurtleTypes.WOODEN.id())))
			.text("chain_how")
			.register();

		// the player-built tide gate: frame faces the player, bottom row standing on the ground (turtles step up into it),
		// prismarine in the corners and slabs in front
		Tutorial.builder(id("tidegate")).mods(Cheloniculture.MOD_ID).order(55).icon(() -> ModAutomation.TIDE_FRAME)
			.scene("gate", s -> {
				ChelonicultureCommand.tideGateSteps(s.world(), ChelonicultureCommand.buildTideGate(s.world(), s.pos(-1, 1, 4), Direction.Axis.X, 7, true));
				s.view(0, 0, -1, -0.5, 2, 4);
				s.give(ModItems.PEARL, 1);
			})
			.expect("seven of the eight sockets hold a pearl", s -> s.get(-1, 0, 4).isOf(ModAutomation.TIDE_FRAME) && !s.get(-1, 0, 4).get(TideFrameBlock.PEARLED)
				&& s.get(1, 2, 4).get(TideFrameBlock.PEARLED) && s.get(-2, 0, 4).isOf(Blocks.DARK_PRISMARINE))
			.action("open", s -> {
				TideFrameBlock.insertPearl(s.world(), s.pos(-1, 0, 4), new ItemStack(ModItems.PEARL), null);
				for (int i = 0; i < 3; i++) {
					TurtleEntity t = turtle(s, i == 1 ? TurtleTypes.NATURE : TurtleTypes.SOFT, i - 1.5, 0, false, false);
					TurtleHooks.setGenome(t, TurtleHooks.genomeOf(t).withBred(true));
				}
				TurtleEntity keeper = tagged(turtle(s, TurtleTypes.SOFT, 2.5, -1, false, false));
				TurtleHooks.setGenome(keeper, TurtleHooks.genomeOf(keeper).withBred(true));
			})
			.expect("the gate is open and turtles wait in front of it", s -> s.get(-1, 1, 4).isOf(ModAutomation.TIDE_PORTAL) && s.get(0, 2, 4).isOf(ModAutomation.TIDE_PORTAL)
				&& s.entities(TurtleEntity.class).size() == 4)
			.scene("build", s -> {
				s.view(0, 0, -1, 0, 1, 4);
				s.give(new ItemStack(ModAutomation.TIDE_FRAME, 8), new ItemStack(ModItems.PEARL, 8), new ItemStack(Items.WATER_BUCKET), new ItemStack(Blocks.DARK_PRISMARINE, 4));
			})
			.register();

		Tutorial.builder(id("fighters")).mods(Cheloniculture.MOD_ID).order(60).icon(() -> Items.SADDLE)
			.scene("team", s -> {
				s.fill(-8, -1, 0, 8, -1, 12, Blocks.SMOOTH_STONE);
				for (TurtleType t : List.of(TurtleTypes.KNIGHT, TurtleTypes.RANGER, TurtleTypes.WARRIOR)) {
					TurtleEntity f = turtle(s, t, t == TurtleTypes.KNIGHT ? -2 : t == TurtleTypes.RANGER ? 0 : 2, 2, false, false);
					Loyalty.tame(f, s.player().getUuid());
				}
				TurtleEntity mount = turtle(s, TurtleTypes.MOUNT, -3, 6, false, false), pegasus = turtle(s, TurtleTypes.PEGASUS, 3, 6, false, false);
				for (TurtleEntity m : List.of(mount, pegasus)) { Loyalty.tame(m, s.player().getUuid()); Saddles.set(m, true); }
				turtle(s, TurtleTypes.BARBARIAN, 0, 9, false, false);
				turtle(s, TurtleTypes.MOUNT, 5, 10, false, false);
				s.give(new ItemStack(Items.KELP, 32), new ItemStack(Items.LEAD, 2), new ItemStack(Items.SADDLE, 2), new ItemStack(Items.CHEST, 2), new ItemStack(Items.SHEARS));
			})
			.expect("three tamed fighters and two saddled mounts", s -> s.entities(TurtleEntity.class).stream().filter(t -> Loyalty.owner(t) != null).count() == 5
				&& s.entities(TurtleEntity.class).stream().filter(Saddles::isSaddled).count() == 2)
			.text("tame")
			.action("duel", s -> {
				turtle(s, TurtleTypes.KNIGHT, -3, 11, false, false);
				turtle(s, TurtleTypes.DIRT, 3, 11, false, false);
				s.give(new ItemStack(ModItems.GOADING_ROD));
			})
			.register();

		Tutorial.builder(id("hostiles")).mods(Cheloniculture.MOD_ID).order(62).icon(() -> Items.ROTTEN_FLESH)
			.scene("undead", s -> {
				// a shaded pen: Undead turtles burn in daylight like zombies, and the sandbox is always noon
				s.fill(-4, -1, 2, 4, -1, 10, Blocks.SMOOTH_STONE);
				s.fill(-4, 0, 2, 4, 2, 10, Blocks.GLASS);
				s.fill(-3, 0, 3, 3, 1, 9, Blocks.AIR);
				s.fill(-4, 3, 2, 4, 3, 10, Blocks.DARK_OAK_PLANKS);
				for (int i = 0; i < 2; i++) {
					var villager = net.minecraft.entity.EntityType.VILLAGER.create(s.world(), net.minecraft.entity.SpawnReason.COMMAND);
					if (villager == null) continue;
					var at = s.vec(i * 4 - 2, 0, 8);
					villager.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
					villager.setPersistent();
					s.world().spawnEntity(villager);
					s.adopt(villager);
				}
				turtle(s, TurtleTypes.UNDEAD, 0, 4, false, false);
			})
			.expect("an Undead turtle shut in a shaded pen with two villagers", s -> s.entities(TurtleEntity.class).size() == 1
				&& s.entities(net.minecraft.entity.passive.VillagerEntity.class).size() == 2 && s.get(0, 3, 6).isOf(Blocks.DARK_OAK_PLANKS))
			.scene("climb", s -> {
				s.fill(-4, 0, 6, 4, 3, 11, Blocks.STONE_BRICKS);
				var llama = net.minecraft.entity.EntityType.LLAMA.create(s.world(), net.minecraft.entity.SpawnReason.COMMAND);
				if (llama != null) {
					var at = s.vec(0, 4, 8);
					llama.refreshPositionAndAngles(at.x, at.y, at.z, 180, 0);
					llama.setPersistent();
					llama.setAiDisabled(true); // or it would wander off the wall
					s.world().spawnEntity(llama);
					s.adopt(llama);
				}
				turtle(s, TurtleTypes.ARTHROPOD, 0, 2, false, false);
			})
			.expect("an Arthropod turtle that minds its own business below a llama", s -> s.entities(TurtleEntity.class).size() == 1
				&& s.entities(net.minecraft.entity.passive.LlamaEntity.class).size() == 1 && s.entities(TurtleEntity.class).stream().allMatch(t -> TurtleBrain.pickTarget(t) == null))
			.action("provoke", s -> {
				for (var llama : s.entities(net.minecraft.entity.passive.LlamaEntity.class))
					for (TurtleEntity t : s.entities(TurtleEntity.class)) t.damage(s.world(), s.world().getDamageSources().mobAttack(llama), 1);
			})
			.expect("the turtle goes for the llama", s -> s.entities(TurtleEntity.class).stream().allMatch(t -> TurtleBrain.pickTarget(t) instanceof net.minecraft.entity.passive.LlamaEntity))
			.text("others")
			.register();

		Tutorial.builder(id("specialty")).mods(Cheloniculture.MOD_ID).order(65).icon(() -> Items.CHEST)
			.scene("meet", s -> {
				pen(s);
				turtle(s, TurtleTypes.STORAGE, 0, 3, false, false);
				turtle(s, TurtleTypes.BARREL, -3, 3, false, false);
				turtle(s, TurtleTypes.WOOL, -2.5, 6, false, false);
				turtle(s, TurtleTypes.STAINED_TERRACOTTA, 2.5, 6, false, false);
				turtle(s, TurtleTypes.WAREHOUSE, 3, 3, false, false);
				s.give(new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.OAK_LOG, 64), new ItemStack(ModItems.GENOME_SCANNER));
			})
			.expect("a storage, a barrel, a warehouse, a wool and a stained terracotta turtle", s -> s.entities(TurtleEntity.class).size() == 5
				&& s.entities(TurtleEntity.class).stream().filter(t -> TurtleHooks.genomeOf(t).turtleType() == TurtleTypes.STORAGE).count() == 1)
			.action("grow", s -> {
				for (int i = 0; i < 3; i++) {
					turtle(s, TurtleTypes.WOOL, -3 + i, 1, true, false);
					turtle(s, TurtleTypes.STAINED_TERRACOTTA, 1 + i, 1, true, false);
				}
			})
			.expect("six babies added", s -> s.entities(TurtleEntity.class).stream().filter(TurtleEntity::isBaby).count() == 6)
			.register();

		Tutorial.builder(id("mining")).mods(Cheloniculture.MOD_ID).order(70).icon(() -> Items.DIAMOND_PICKAXE)
			.scene("quarry", s -> {
				// Three layers of stone on the plot's bedrock (y -4). The miner stands on the north-east corner facing south, so
				// its 5x5 box (forward = south, right = west, then down) covers the stone and ends at bedrock. In its way: a
				// chest it must dig around, a water pocket on its right side and a lava pocket on its left. It unloads into the
				// chest behind it, which touches its start block.
				s.fill(-6, -3, 0, 2, -1, 8, Blocks.STONE);
				var r = s.random();
				for (int i = 0; i < 14; i++) {
					var ore = i < 6 ? Blocks.COAL_ORE : i < 10 ? Blocks.IRON_ORE : i < 12 ? Blocks.REDSTONE_ORE : Blocks.DIAMOND_ORE;
					s.set(-4 + r.nextInt(5), -3 + r.nextInt(3), 2 + r.nextInt(5), ore);
				}
				s.set(-2, -2, 4, Blocks.CHEST);
				s.set(-4, -1, 4, Blocks.WATER);
				s.set(0, -3, 6, Blocks.LAVA);
				TurtleEntity miner = turtle(s, TurtleTypes.MINING, 0, 2, false, false);
				MinerState state = Miner.state(miner);
				state.items.set(0, new ItemStack(Items.DIAMOND_PICKAXE));
				state.items.set(MinerState.CHEST_SLOT, new ItemStack(Items.CHEST));
				state.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP_BLOCK, 4));
				state.heading = Direction.SOUTH.getHorizontalQuarterTurns();
				state.width = 5;
				state.length = 5;
				state.depth = 4; // its own (empty) layer, then the three of stone
				miner.setYaw(Direction.SOUTH.getPositiveHorizontalDegrees());
				miner.setPersistent();
				s.set(0, 0, 1, Blocks.CHEST);
				s.view(5, 2, -3, -2, -1, 4);
				s.give(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.CHEST, 2), new ItemStack(Items.KELP, 64), new ItemStack(Items.SEAGRASS, 8));
			})
			.expect("the miner has its pickaxe and chest", s -> s.entities(TurtleEntity.class).stream().anyMatch(t -> Miner.isMiner(t) && Miner.equipped(t)))
			.expect("the plot keeps its bedrock under the stone", s -> s.get(-2, -4, 4).isOf(Blocks.BEDROCK))
			.action("start", s -> {
				for (TurtleEntity t : s.entities(TurtleEntity.class)) if (Miner.isMiner(t)) Miner.press(t, Miner.START);
			})
			.expect("it quarries around the chest, stops at bedrock and unloads into the chest behind it", s -> {
				TurtleEntity t = s.entities(TurtleEntity.class).stream().filter(Miner::isMiner).findFirst().orElse(null);
				if (t == null) return false;
				MinerState st = Miner.state(t);
				for (int i = 0; i < 60000 && st.phase != MinerState.IDLE; i++) Miner.work(t, s.world(), st, 1);
				var chest = s.blockEntity(0, 0, 1, net.minecraft.block.entity.ChestBlockEntity.class);
				int cobble = 0;
				for (int i = 0; chest != null && i < chest.size(); i++) if (chest.getStack(i).isOf(Items.COBBLESTONE)) cobble += chest.getStack(i).getCount();
				return (st.status == Miner.DONE || st.status == Miner.SKIPPED) && cobble > 30 && s.get(-3, -3, 3).isAir()
					&& s.get(-2, -2, 4).isOf(Blocks.CHEST) && s.get(-2, -4, 4).isOf(Blocks.BEDROCK) && t.getBlockPos().equals(s.pos(0, 0, 2));
			})
			.scene("breaker", s -> {
				// A cobblestone generator in front of a miner set to Block breaker, a chest behind it. Along z 3, east to west:
				// lava source (1), the gap where cobblestone forms (0, right in front of the miner), water falling into a hole
				// (-1), water source (-2). The falling water never spreads, so it only ever meets flowing lava: cobblestone.
				s.fill(-4, -1, 0, 3, -1, 5, Blocks.STONE);
				s.set(-1, -1, 3, Blocks.AIR);
				s.fill(-3, 0, 2, 2, 0, 2, Blocks.STONE).fill(-3, 0, 4, 2, 0, 4, Blocks.STONE);
				s.set(-3, 0, 3, Blocks.STONE).set(2, 0, 3, Blocks.STONE);
				s.set(0, 0, 2, Blocks.AIR); // the miner's spot
				s.set(1, 0, 3, Blocks.LAVA).set(-2, 0, 3, Blocks.WATER);
				s.set(0, 0, 3, Blocks.COBBLESTONE); // something to break right away
				TurtleEntity miner = turtle(s, TurtleTypes.MINING, 0, 2, false, false);
				MinerState state = Miner.state(miner);
				state.items.set(0, new ItemStack(Items.DIAMOND_PICKAXE));
				state.items.set(MinerState.CHEST_SLOT, new ItemStack(Items.CHEST));
				state.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP, 16));
				state.heading = Direction.SOUTH.getHorizontalQuarterTurns();
				miner.setYaw(Direction.SOUTH.getPositiveHorizontalDegrees());
				miner.setPersistent();
				s.set(0, 0, 1, Blocks.CHEST);
				s.view(4, 2, -3, 0, 0, 3);
				s.give(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.CHEST, 2), new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.WATER_BUCKET));
			})
			.expect("a cobblestone sits in front of an equipped miner", s -> s.get(0, 0, 3).isOf(Blocks.COBBLESTONE)
				&& s.entities(TurtleEntity.class).stream().anyMatch(t -> Miner.isMiner(t) && Miner.equipped(t)))
			.action("breaker_start", s -> {
				for (TurtleEntity t : s.entities(TurtleEntity.class)) if (Miner.isMiner(t)) {
					Miner.press(t, Miner.TASK + MinerTask.BREAKER.ordinal());
					Miner.press(t, Miner.START);
				}
			})
			.expect("it breaks the block in front and drops it in the chest behind", s -> {
				TurtleEntity t = s.entities(TurtleEntity.class).stream().filter(Miner::isMiner).findFirst().orElse(null);
				if (t == null) return false;
				MinerState st = Miner.state(t);
				if (st.task() != MinerTask.BREAKER || st.phase != MinerState.BREAK) return false;
				for (int i = 0; i < 400 && s.get(0, 0, 3).isOf(Blocks.COBBLESTONE); i++) Miner.work(t, s.world(), st, 1);
				var chest = s.blockEntity(0, 0, 1, net.minecraft.block.entity.ChestBlockEntity.class);
				boolean stored = false;
				for (int i = 0; chest != null && i < chest.size(); i++) stored |= chest.getStack(i).isOf(Items.COBBLESTONE);
				return !s.get(0, 0, 3).isOf(Blocks.COBBLESTONE) && stored && t.getBlockPos().equals(s.pos(0, 0, 2));
			})
			.scene("tunnel", s -> {
				// A wall of stone ahead of a miner set to Tunnel (1 wide, 2 high, 12 long). Its pickaxe has two uses left; the
				// chest behind it holds a spare iron pickaxe, so it fetches that when the first one breaks.
				s.fill(-4, -1, 0, 4, -1, 16, Blocks.STONE);
				s.fill(-3, 0, 3, 3, 3, 16, Blocks.STONE);
				TurtleEntity miner = turtle(s, TurtleTypes.MINING, 0, 2, false, false);
				MinerState state = Miner.state(miner);
				ItemStack worn = new ItemStack(Items.DIAMOND_PICKAXE);
				worn.setDamage(worn.getMaxDamage() - 2);
				state.items.set(0, worn);
				state.items.set(MinerState.CHEST_SLOT, new ItemStack(Items.CHEST));
				state.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.KELP, 32));
				state.heading = Direction.SOUTH.getHorizontalQuarterTurns();
				state.task = MinerTask.TUNNEL.ordinal();
				state.tunnelLength = 12;
				miner.setYaw(Direction.SOUTH.getPositiveHorizontalDegrees());
				miner.setPersistent();
				s.set(0, 0, 1, Blocks.CHEST);
				s.blockEntity(0, 0, 1, net.minecraft.block.entity.ChestBlockEntity.class).setStack(0, new ItemStack(Items.IRON_PICKAXE));
				s.view(3, 2, -3, 0, 1, 6);
				s.give(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.KELP, 64), new ItemStack(Items.DRIED_KELP_BLOCK, 4));
			})
			.expect("a miner set to Tunnel faces the stone, a spare pickaxe in the chest behind it", s -> s.get(0, 0, 3).isOf(Blocks.STONE)
				&& s.entities(TurtleEntity.class).stream().anyMatch(t -> Miner.isMiner(t) && Miner.state(t).task() == MinerTask.TUNNEL))
			.action("tunnel_start", s -> {
				for (TurtleEntity t : s.entities(TurtleEntity.class)) if (Miner.isMiner(t)) Miner.press(t, Miner.START);
			})
			.expect("it digs a 1x2 tunnel 12 long, swapping in the spare pickaxe, and unloads", s -> {
				TurtleEntity t = s.entities(TurtleEntity.class).stream().filter(Miner::isMiner).findFirst().orElse(null);
				if (t == null) return false;
				MinerState st = Miner.state(t);
				for (int i = 0; i < 60000 && st.phase != MinerState.IDLE; i++) Miner.work(t, s.world(), st, 1);
				var chest = s.blockEntity(0, 0, 1, net.minecraft.block.entity.ChestBlockEntity.class);
				return st.status == Miner.DONE && s.get(0, 0, 13).isAir() && s.get(0, 1, 13).isAir() && s.get(0, 0, 14).isOf(Blocks.STONE)
					&& s.get(1, 0, 8).isOf(Blocks.STONE) && st.items.get(0).isOf(Items.IRON_PICKAXE) && chest != null && chest.count(Items.COBBLESTONE) == 22
					&& t.getBlockPos().equals(s.pos(0, 0, 2));
			})
			.text("controls")
			.register();

		Tutorial.builder(id("farming")).mods(Cheloniculture.MOD_ID).order(71).icon(() -> Items.WHEAT)
			.scene("field", s -> {
				// A 7x7 field of farmland south of the farmer (its right is west, so the field runs x 0..-6, z 2..8), water in
				// the middle, about half the crops fully grown. The farmer stands on the near left corner, a chest behind it.
				FarmerCommands.buildField(s.world(), s.pos(0, 0, 2), Direction.SOUTH, 7, 7, 0.5f, s.random());
				s.set(0, 0, 1, Blocks.CHEST);
				TurtleEntity farmer = s.adopt(FarmerCommands.farmer(s.world(), s.pos(0, 0, 2), Direction.SOUTH));
				MinerState state = Miner.state(farmer);
				state.task = FarmerTask.FIELD.ordinal();
				state.fieldWidth = 7;
				state.fieldLength = 7;
				state.delay = 1;
				state.items.set(MinerState.CHEST_SLOT, new ItemStack(Items.CHEST));
				state.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP, 8));
				s.view(3, 3, -2, -3, 0, 5);
				s.give(new ItemStack(Items.IRON_HOE), new ItemStack(Items.KELP, 32), new ItemStack(Items.BONE_MEAL, 64), new ItemStack(Items.WHEAT_SEEDS, 16));
			})
			.expect("a farmer set to a 7x7 field stands on its corner, ripe and unripe crops ahead", s -> s.entities(TurtleEntity.class).stream()
				.anyMatch(t -> Farmer.isFarmer(t) && Miner.state(t).farmerTask() == FarmerTask.FIELD) && s.get(0, -1, 2).isOf(Blocks.FARMLAND))
			.action("field_start", s -> {
				for (TurtleEntity t : s.entities(TurtleEntity.class)) if (Farmer.isFarmer(t)) Farmer.press(t, Miner.START);
			})
			.expect("it harvests and replants every ripe crop, unloads into the chest and waits", s -> {
				TurtleEntity t = s.entities(TurtleEntity.class).stream().filter(Farmer::isFarmer).findFirst().orElse(null);
				if (t == null) return false;
				MinerState st = Miner.state(t);
				for (int i = 0; i < 4000 && st.phase != MinerState.WAIT && st.phase != MinerState.IDLE; i++) Farmer.work(t, s.world(), st);
				var chest = s.blockEntity(0, 0, 1, net.minecraft.block.entity.ChestBlockEntity.class);
				boolean ripeLeft = false;
				for (int x = 0; x >= -6; x--) for (int z = 2; z <= 8; z++) ripeLeft |= Harvest.ripe(s.get(x, 0, z));
				return st.phase == MinerState.WAIT && !ripeLeft && chest != null && !chest.isEmpty() && t.getBlockPos().equals(s.pos(0, 0, 2));
			})
			.scene("vines", s -> {
				// A wall of jungle logs east of the farmer's column hung with ripe peppercorn vines (Eat Everything), ripe sweet
				// berry bushes in the column west of it; the farmer's field is 2 wide, 6 long and 3 high, so it climbs the vines.
				boolean pepper = FarmerCommands.buildVineWall(s.world(), s.pos(0, 0, 2), Direction.SOUTH, 6, 3);
				s.set(0, 0, 1, Blocks.CHEST);
				TurtleEntity farmer = s.adopt(FarmerCommands.farmer(s.world(), s.pos(0, 0, 2), Direction.SOUTH));
				MinerState state = Miner.state(farmer);
				state.task = FarmerTask.FIELD.ordinal();
				state.fieldWidth = 2;
				state.fieldLength = 6;
				state.fieldHeight = pepper ? 3 : 1;
				state.delay = 1;
				s.view(-4, 3, 0, 0, 1, 5);
				s.give(new ItemStack(Items.BONE_MEAL, 64));
			})
			.expect("ripe berry bushes stand beside the farmer's column", s -> s.get(-1, 0, 2).isOf(Blocks.SWEET_BERRY_BUSH))
			.action("vines_start", s -> {
				for (TurtleEntity t : s.entities(TurtleEntity.class)) if (Farmer.isFarmer(t)) Farmer.press(t, Miner.START);
			})
			.expect("it picks every bush and vine, keeping the plants, and stores the berries", s -> {
				TurtleEntity t = s.entities(TurtleEntity.class).stream().filter(Farmer::isFarmer).findFirst().orElse(null);
				if (t == null) return false;
				MinerState st = Miner.state(t);
				for (int i = 0; i < 4000 && st.phase != MinerState.WAIT && st.phase != MinerState.IDLE; i++) Farmer.work(t, s.world(), st);
				var chest = s.blockEntity(0, 0, 1, net.minecraft.block.entity.ChestBlockEntity.class);
				boolean ripeLeft = false;
				for (int x = -1; x <= 0; x++) for (int y = 0; y < 3; y++) for (int z = 2; z <= 7; z++) ripeLeft |= Harvest.ripe(s.get(x, y, z));
				return st.phase == MinerState.WAIT && !ripeLeft && s.get(-1, 0, 2).isOf(Blocks.SWEET_BERRY_BUSH) && chest != null && chest.count(Items.SWEET_BERRIES) >= 12;
			})
			.text("controls")
			.register();

		Tutorial.builder(id("climate")).mods(Cheloniculture.MOD_ID).order(80).icon(() -> ModItems.BIOME_SAMPLE)
			.scene("machines", s -> {
				s.fill(-6, -1, 1, 6, -1, 7, Blocks.SMOOTH_STONE);
				s.set(3, 0, 4, ModBlocks.INCUBATOR);
				ChelonicultureCommand.buildNursery(s.world(), s.pos(-3, 0, 3));
				s.give(new ItemStack(ModItems.INCUBATOR_CLIMATE_KIT), new ItemStack(ModItems.NURSERY_CLIMATE_KIT), new ItemStack(ModItems.BIOME_SAMPLE));
				for (String biome : List.of("desert", "snowy_plains", "nether_wastes", "the_end", "badlands")) s.give(sample(biome));
				s.give(new ItemStack(Items.CYAN_DYE, 4), new ItemStack(Items.MAGENTA_DYE, 4), new ItemStack(Items.LIME_DYE, 4), new ItemStack(Items.ORANGE_DYE, 4));
			})
			.expect("incubator and formed nursery", s -> s.blockEntity(3, 0, 4, IncubatorBlockEntity.class) != null && nursery(s) != null)
			.text("record")
			.action("dress", s -> {
				BlockPos p = s.pos(3, 0, 4);
				s.world().setBlockState(p, s.world().getBlockState(p).with(Climate.CLIMATE, true));
				IncubatorBlockEntity inc = s.blockEntity(3, 0, 4, IncubatorBlockEntity.class);
				if (inc != null) {
					inc.setStack(IncubatorBlockEntity.SLOT_BIOME, sample("desert"));
					inc.setStack(IncubatorBlockEntity.SLOT_LAMP, new ItemStack(Items.ORANGE_DYE));
					inc.syncLook();
				}
				NurseryBlockEntity n = nursery(s);
				if (n != null) {
					n.upgrade();
					n.setStack(NurseryBlockEntity.SLOT_BIOME, sample("snowy_plains"));
					n.setStack(NurseryBlockEntity.SLOT_LAMP, new ItemStack(Items.CYAN_DYE));
					n.syncLook();
					n.setStack(NurseryBlockEntity.SLOT_FOOD, new ItemStack(Items.SEAGRASS, 16));
					for (TurtleType t : List.of(TurtleTypes.RED, TurtleTypes.BLUE)) n.receive(Cargo.of(StoredTurtle.of(wild(s, t).withBred(true), true)));
				}
			})
			.expect("both machines are climate machines", s -> s.blockEntity(3, 0, 4, IncubatorBlockEntity.class).isClimate() && nursery(s).isClimate())
			.register();

		Tutorial.builder(id("habitats")).mods(Cheloniculture.MOD_ID).order(85).icon(() -> Items.MAGENTA_STAINED_GLASS)
			.scene("habitats", s -> {
				s.fill(-7, -1, 1, 7, -1, 11, Blocks.SMOOTH_STONE);
				s.fill(-1, 3, 7, 1, 3, 9, Blocks.MAGENTA_STAINED_GLASS); // colored light over the middle
				tagged(turtle(s, TurtleTypes.ICE, -4, 4, false, false));
				tagged(turtle(s, TurtleTypes.GOLD, -2, 4, false, false));
				tagged(turtle(s, TurtleTypes.WOODEN, 2, 4, false, false));
				ChelonicultureCommand.buildNursery(s.world(), s.pos(5, 0, 8)); // x 5..6, z 8..9
				NurseryBlockEntity n = nursery(s, 5, 8);
				if (n != null) n.upgrade();
				s.give(new ItemStack(ModItems.GENOME_SCANNER), sample("birch_forest"), sample("snowy_plains"), sample("nether_wastes"),
					new ItemStack(Items.RED_STAINED_GLASS, 8), new ItemStack(Items.LIME_STAINED_GLASS, 8), new ItemStack(Items.BLUE_DYE, 2));
			})
			.expect("a climate nursery and three turtles to scan", s -> nursery(s, 5, 8) != null && nursery(s, 5, 8).isClimate()
				&& s.entities(TurtleEntity.class).size() >= 3)
			.action("light", s -> {
				for (int i = 0; i < 3; i++) {
					TurtleEntity baby = turtle(s, TurtleTypes.RAINBOW, i - 1, 8, true, false);
					baby.setBreedingAge(0); // grows up under the magenta glass
				}
			})
			.expect("rainbow turtles under magenta glass drop magenta dye", s -> {
				var items = s.entities(net.minecraft.entity.ItemEntity.class).stream().map(e -> e.getStack()).filter(st -> st.getItem() instanceof net.minecraft.item.DyeItem).toList();
				return !items.isEmpty() && items.stream().allMatch(st -> st.isOf(Items.MAGENTA_DYE));
			})
			.action("wood", s -> {
				NurseryBlockEntity n = nursery(s, 5, 8);
				if (n == null) return;
				n.setStack(NurseryBlockEntity.SLOT_BIOME, sample("birch_forest"));
				n.syncLook();
				for (int i = 0; i < 3; i++) n.receive(Cargo.of(StoredTurtle.of(wild(s, TurtleTypes.WOODEN).withBred(true), true).withAge(-1)));
				for (int i = 0; i < 3; i++) n.serverTick(s.world());
			})
			.expect("wooden turtles grown with a birch forest sample give birch logs", s -> {
				NurseryBlockEntity n = nursery(s, 5, 8);
				return n != null && n.count(Items.BIRCH_LOG) > 0 && n.count(Items.OAK_LOG) == 0;
			})
			.text("climates")
			.register();

		Tutorial.builder(id("dimensions")).mods(Cheloniculture.MOD_ID).order(87).icon(() -> Items.SOUL_SAND)
			.scene("realms", s -> {
				s.fill(-8, -1, 2, 7, -1, 8, Blocks.SMOOTH_STONE);
				for (NurseryRealm realm : NurseryRealm.values()) {
					int x = realmX(realm);
					ChelonicultureCommand.buildNursery(s.world(), s.pos(x, 0, 4), realm);
					NurseryBlockEntity n = nursery(s, x, 4);
					if (n == null) continue;
					n.setStack(NurseryBlockEntity.SLOT_FOOD, new ItemStack(Items.SEAGRASS, 64));
					for (NurseryRealm home : NurseryRealm.values())
						n.receive(Cargo.of(StoredTurtle.of(wild(s, ChelonicultureCommand.realmType(home)).withBred(true), true)));
				}
				s.give(new ItemStack(ModAutomation.NURSERY_FLOOR, 8), new ItemStack(Items.SOUL_SAND, 4), new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.LAVA_BUCKET), new ItemStack(Items.END_STONE, 8));
			})
			.expect("an Overworld, a Nether and an End nursery, each with one baby from every dimension", s -> {
				for (NurseryRealm realm : NurseryRealm.values()) {
					NurseryBlockEntity n = nursery(s, realmX(realm), 4);
					if (n == null || n.realm() != realm || n.occupants().size() != 3) return false;
				}
				return true;
			})
			.action("grow", s -> {
				for (int i = 0; i < 600; i++) for (NurseryRealm realm : NurseryRealm.values()) {
					NurseryBlockEntity n = nursery(s, realmX(realm), 4);
					if (n != null) n.serverTick(s.world());
				}
			})
			.expect("each nursery grew its own dimension's baby; Nether and End babies away from home did not grow", s -> {
				for (NurseryRealm realm : NurseryRealm.values()) {
					NurseryBlockEntity n = nursery(s, realmX(realm), 4);
					if (n == null) return false;
					for (StoredTurtle t : n.occupants()) {
						int grown = StoredTurtle.growTicks(t.genome()) + t.age();
						NurseryRealm home = NurseryRealm.home(t.genome().turtleType());
						if (realm.growth(home) == 0 ? grown != 0 : grown <= 0) return false;
					}
				}
				return true;
			})
			.text("rules")
			.scene("machines", s -> {
				s.fill(-8, -1, 1, 7, -1, 8, Blocks.SMOOTH_STONE);
				BlockPos controller = ChelonicultureCommand.buildTank(s.world(), s.pos(-6, 0, 3), 4, 4, NurseryRealm.NETHER); // shell x -7..-2, z 2..7
				if (s.world().getBlockEntity(controller) instanceof TankBlockEntity tank) {
					tank.validate();
					for (int i = 0; i < 2; i++) tank.receive(Cargo.of(StoredTurtle.of(wild(s, ChelonicultureCommand.realmType(NurseryRealm.NETHER)).withBred(true), false)));
					tank.match(0, 1);
					tank.setStack(0, new ItemStack(Items.SEAGRASS, 64));
				}
				Genome hot = wild(s, ChelonicultureCommand.realmType(NurseryRealm.NETHER));
				s.set(0, 0, 4, ModBlocks.INCUBATOR.getDefaultState().with(Climate.CLIMATE, true));
				s.set(6, 0, 4, ModBlocks.INCUBATOR); // more than ABSORB_RADIUS apart, so each takes its own clutch
				IncubatorBlockEntity climate = s.blockEntity(0, 0, 4, IncubatorBlockEntity.class), basic = s.blockEntity(6, 0, 4, IncubatorBlockEntity.class);
				if (climate != null) { climate.setStack(IncubatorBlockEntity.SLOT_BIOME, sample("nether_wastes")); climate.syncLook(); }
				for (IncubatorBlockEntity inc : java.util.Arrays.asList(climate, basic)) {
					if (inc == null) continue;
					inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 16));
					IncubatorBlockEntity.tryAbsorb(s.world(), inc.getPos(), hot, hot, 2);
				}
				s.give(carrier(s, ChelonicultureCommand.realmType(NurseryRealm.END), false), carrier(s, ChelonicultureCommand.realmType(NurseryRealm.OVERWORLD), false),
					new ItemStack(Items.END_STONE, 16), new ItemStack(ModItems.TURTLE_CARRIER, 2));
			})
			.expect("a Nether tank with a pair, and two incubators each holding a Nether clutch", s -> {
				TankBlockEntity tank = s.blockEntity(-7, 1, 3, TankBlockEntity.class);
				IncubatorBlockEntity climate = s.blockEntity(0, 0, 4, IncubatorBlockEntity.class), basic = s.blockEntity(6, 0, 4, IncubatorBlockEntity.class);
				return tank != null && tank.shape() != null && tank.shape().realm() == NurseryRealm.NETHER && tank.turtles().size() == 2
					&& climate != null && climate.clutchCount() == 1 && basic != null && basic.clutchCount() == 1;
			})
			.action("hatch", s -> {
				IncubatorBlockEntity climate = s.blockEntity(0, 0, 4, IncubatorBlockEntity.class), basic = s.blockEntity(6, 0, 4, IncubatorBlockEntity.class);
				if (climate == null || basic == null) return;
				for (int i = 0; i < 12000 && climate.clutchCount() > 0; i++) {
					IncubatorBlockEntity.tick(s.world(), climate.getPos(), climate.getCachedState(), climate);
					IncubatorBlockEntity.tick(s.world(), basic.getPos(), basic.getCachedState(), basic);
				}
			})
			.expect("the Nether-sample incubator hatched its clutch; the plain one's has not moved", s -> {
				IncubatorBlockEntity climate = s.blockEntity(0, 0, 4, IncubatorBlockEntity.class), basic = s.blockEntity(6, 0, 4, IncubatorBlockEntity.class);
				return climate.clutchCount() == 0 && basic.clutchCount() == 1 && basic.clutches().get(0).progress() == 0;
			})
			.register();
	}

	// ---- helpers -----------------------------------------------------------------------------------------------------

	private static TurtleEntity turtle(Scene s, TurtleType type, double x, double z, boolean baby, boolean inLove) {
		TurtleEntity t = ChelonicultureCommand.spawnTurtle(s.world(), s.vec(x, 0, z), type, baby, inLove);
		if (t == null) throw new IllegalStateException("could not spawn a " + type.id() + " turtle");
		TurtleHooks.setGenome(t, TurtleHooks.ensureGenome(t)); // size and gene attributes
		t.setPersistent();
		return s.adopt(t);
	}

	/** An ear tag keeps a turtle that is yours from swimming off once it reaches water. */
	private static TurtleEntity tagged(TurtleEntity t) {
		TurtleHooks.applyTag(t, "left", new ItemStack(Items.NAME_TAG));
		return t;
	}

	private static Genome wild(Scene s, TurtleType type) { return Genetics.wild(type, s.random()); }

	private static ItemStack carrier(Scene s, TurtleType type, boolean baby) {
		ItemStack stack = new ItemStack(ModItems.TURTLE_CARRIER);
		org.devines.cheloniculture.item.TurtleCarrierItem.set(stack, StoredTurtle.of(wild(s, type).withBred(true), baby));
		return stack;
	}

	private static ItemStack sample(String biome) {
		ItemStack stack = new ItemStack(ModItems.BIOME_SAMPLE);
		stack.set(ModComponents.BIOME, Identifier.ofVanilla(biome));
		return stack;
	}

	/** Where the dimensions tutorial puts each realm's nursery: Overworld on the left, Nether in the middle, End on the right. */
	private static int realmX(NurseryRealm realm) { return switch (realm) { case OVERWORLD -> 4; case NETHER -> -1; case END -> -6; }; }

	private static NurseryBlockEntity nursery(Scene s, int x, int z) {
		return s.blockEntity(x, 0, z, NurseryBlockEntity.class);
	}

	/**
	 * The automated farm, everything standing on the ground (a smooth-stone floor at y -1), seen from the north:
	 * tank (west) -> small tube -> incubator -> small tube -> nursery (east). The nursery's large tube splits at (5, 3):
	 * the short way west to the tank, the long way north and east to the tide gate by its pool, so grown turtles go home
	 * while the tank has room and are released when it is full.
	 */
	private static void farm(Scene s) {
		var r = s.random();
		s.fill(-8, -1, -4, 12, -1, 10, Blocks.SMOOTH_STONE);
		BlockPos controller = ChelonicultureCommand.buildTank(s.world(), s.pos(-5, 1, 3), 4, 4); // shell x -6..-1, z 2..7, y 0..3
		s.set(0, 0, 6, ModAutomation.SMALL_TUBE).set(1, 0, 6, ModAutomation.SMALL_TUBE);
		s.set(2, 0, 6, ModBlocks.INCUBATOR);
		s.set(3, 0, 6, ModAutomation.SMALL_TUBE).set(4, 0, 6, ModAutomation.SMALL_TUBE);
		ChelonicultureCommand.buildNursery(s.world(), s.pos(5, 0, 6)); // x 5..6, z 6..7, y 0..1
		for (int z = 3; z <= 5; z++) s.set(5, 0, z, ModAutomation.LARGE_TUBE);
		for (int x = 0; x <= 4; x++) s.set(x, 0, 3, ModAutomation.LARGE_TUBE); // short branch: ends against the tank wall
		for (int z = -2; z <= 2; z++) s.set(5, 0, z, ModAutomation.LARGE_TUBE); // long branch
		for (int x = 6; x <= 8; x++) s.set(x, 0, -2, ModAutomation.LARGE_TUBE);
		s.set(9, 0, -2, ModAutomation.TIDE_GATE);
		for (int[] w : new int[][] {{10, -1, -2}, {11, 0, -2}, {10, 0, -3}, {10, 0, -1}}) s.set(w[0], w[1], w[2], ModAutomation.TANK_GLASS);
		s.set(10, 0, -2, Blocks.WATER);

		if (s.world().getBlockEntity(controller) instanceof TankBlockEntity tank) {
			tank.validate();
			for (TurtleType t : List.of(TurtleTypes.LARGE, TurtleTypes.SMALL, TurtleTypes.RAINBOW, TurtleTypes.DIAMOND))
				tank.receive(Cargo.of(StoredTurtle.of(Genetics.wild(t, r).withBred(true), false)));
			tank.match(0, 1);
			tank.match(2, 3);
			tank.setStack(0, new ItemStack(Items.SEAGRASS, 64));
		}
		IncubatorBlockEntity inc = s.blockEntity(2, 0, 6, IncubatorBlockEntity.class);
		if (inc != null) {
			inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 16));
			Genome wooden = Genetics.wild(TurtleTypes.WOODEN, r);
			IncubatorBlockEntity.tryAbsorb(s.world(), s.pos(2, 0, 6), wooden, wooden, 2);
		}
		NurseryBlockEntity nursery = nursery(s, 5, 6);
		if (nursery != null) {
			nursery.setStack(NurseryBlockEntity.SLOT_FOOD, new ItemStack(Items.SEAGRASS, 16));
			for (TurtleType t : List.of(TurtleTypes.RAINBOW, TurtleTypes.COAL, TurtleTypes.LARGE, TurtleTypes.WORLD))
				nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(t, r).withBred(true), true)));
		}
	}

	private static NurseryBlockEntity nursery(Scene s) {
		for (BlockPos p : BlockPos.iterate(s.pos(-4, 0, 2), s.pos(-1, 1, 5)))
			if (s.world().getBlockEntity(p) instanceof NurseryBlockEntity n && n.formed()) return n;
		return null;
	}

	/** A fenced sandy pen, gate toward the player. No water: untagged turtles that are yours would swim off. */
	private static void pen(Scene s) {
		s.fill(-5, -1, 0, 5, -1, 8, Blocks.SAND);
		for (int x = -6; x <= 6; x++) { s.set(x, 0, -1, Blocks.OAK_FENCE); s.set(x, 0, 9, Blocks.OAK_FENCE); }
		for (int z = -1; z <= 9; z++) { s.set(-6, 0, z, Blocks.OAK_FENCE); s.set(6, 0, z, Blocks.OAK_FENCE); }
		s.set(0, 0, -1, Blocks.OAK_FENCE_GATE.getDefaultState().with(FenceGateBlock.FACING, Direction.NORTH));
		for (int x = -6; x <= 6; x++) for (int z = -1; z <= 9; z++) { // let the fences join up
			BlockPos p = s.pos(x, 0, z);
			s.world().setBlockState(p, net.minecraft.block.Block.postProcessState(s.world().getBlockState(p), s.world(), p));
		}
	}

	/** Sand down to the sea: a strip of beach, then water two deep. */
	private static void beach(Scene s) {
		s.fill(-8, -1, 0, 8, -1, 7, Blocks.SAND);
		s.fill(-8, -3, 8, 8, -1, 14, Blocks.SAND);
		s.fill(-8, -2, 8, 8, -1, 14, Blocks.WATER);
		s.fill(-9, -2, 7, -9, 0, 15, Blocks.SAND);
		s.fill(9, -2, 7, 9, 0, 15, Blocks.SAND);
		s.fill(-8, -2, 15, 8, 0, 15, Blocks.SAND);
	}
	/** Builds a wild nest exactly as worldgen does, with its 5x5 mound starting at (x, 0, 2). */
	private static void nest(Scene s, org.devines.cheloniculture.world.RuinStructure.Kind kind, int x) {
		BlockPos origin = s.pos(x, -1, 2);
		var piece = new org.devines.cheloniculture.world.RuinPiece(kind, origin, net.minecraft.util.BlockRotation.NONE, s.random().nextLong());
		var box = piece.getBoundingBox();
		piece.generate(s.world(), s.world().getStructureAccessor(), s.world().getChunkManager().getChunkGenerator(), s.random(),
			new net.minecraft.util.math.BlockBox(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ()),
			new net.minecraft.util.math.ChunkPos(origin), origin);
	}

	private static int count(Scene s, net.minecraft.block.Block block) {
		int n = 0;
		for (int x = -9; x <= 9; x++) for (int z = 0; z <= 8; z++) for (int y = -2; y <= 2; y++) if (s.get(x, y, z).isOf(block)) n++;
		return n;
	}
}
