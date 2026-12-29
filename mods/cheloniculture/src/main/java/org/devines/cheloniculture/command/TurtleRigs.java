package org.devines.cheloniculture.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.ModPotions;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.automation.TankBlockEntity;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.List;
import java.util.Map;

/** {@code /cheloniculture rig <name>}: situations for a tester that take a while to set up by hand. The self-test runs them too. */
final class TurtleRigs {
	static LiteralArgumentBuilder<ServerCommandSource> command() {
		return CommandManager.literal("rig")
			.then(CommandManager.literal("llama").executes(c -> {
				llama(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()).south(8));
				return done(c, "South of you: a glass pen with an Undead turtle, a Wandering Trader and his llama. Needs a difficulty above Peaceful.");
			}))
			.then(CommandManager.literal("climb").executes(c -> {
				BlockPos top = climb(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()).south(8));
				var player = c.getSource().getPlayer();
				if (player != null) player.teleport(c.getSource().getWorld(), top.getX() + 0.5, top.getY(), top.getZ() + 0.5, java.util.Set.of(), 0, 30, true);
				return done(c, "You are on a 4 block high wall with an Arthropod turtle at its foot, south of you. Needs survival mode, a difficulty above Peaceful, and night: by day it leaves you alone until you hit it.");
			}))
			.then(CommandManager.literal("oldbarrel").executes(c -> {
				oldBarrel(c.getSource().getWorld(), c.getSource().getPosition().add(0, 0, 2));
				return done(c, "South of you: a Barrel turtle from before barrels held one item, with 94 oak logs, 7 diamonds and a pickaxe in it");
			}))
			.then(CommandManager.literal("tankpotion").executes(c -> {
				tankPotion(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()).add(9, 1, 5));
				return done(c, "South-east of you: a tank with a Gene Catalyst loaded, about to breed in 30 and 60 seconds, a hopper with a Genetic Stabilizer on its roof, and an incubator with a plain clutch");
			}).then(CommandManager.literal("bred").executes(c -> {
				tankPotionBred(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()).add(9, 1, 5));
				return done(c, "South-east of you: a tank, and an incubator holding a plain, a Gene Catalyst and a Genetic Stabilizer clutch");
			})))
			.then(CommandManager.literal("oldincubator").executes(c -> {
				oldIncubator(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()).south(2));
				return done(c, "South of you: a climate incubator from before the potions moved to the tank, with a Gene Catalyst still in it");
			}));
	}

	private static int done(CommandContext<ServerCommandSource> c, String text) {
		c.getSource().sendFeedback(() -> Text.literal(text), false);
		return 1;
	}

	/** Issue #20: the undead turtle hunts the trader, whose llama spits back. Roofed, so the turtle doesn't burn. */
	static void llama(ServerWorld world, BlockPos at) {
		for (BlockPos p : BlockPos.iterate(at.add(-5, -1, -5), at.add(5, 4, 5))) {
			int x = Math.abs(p.getX() - at.getX()), y = p.getY() - at.getY(), z = Math.abs(p.getZ() - at.getZ());
			world.setBlockState(p, (y == -1 ? Blocks.SMOOTH_STONE : y == 4 ? Blocks.OAK_PLANKS : x == 5 || z == 5 ? Blocks.GLASS : Blocks.AIR).getDefaultState());
		}
		var trader = place(world, EntityType.WANDERING_TRADER, at.add(-2, 0, 2));
		var llama = place(world, EntityType.TRADER_LLAMA, at.add(3, 0, 3));
		trader.setDespawnDelay(48000); // the llama leaves when its trader's time is up
		llama.attachLeash(trader, true); // it only stands up for the trader who leads it
		turtle(world, TurtleTypes.UNDEAD, Vec3d.ofBottomCenter(at.add(-2, 0, -3)));
	}

	/** Issue #14: a wall with an arthropod turtle at its foot. Returns the spot on top, facing it. */
	static BlockPos climb(ServerWorld world, BlockPos at) {
		for (BlockPos p : BlockPos.iterate(at.add(-4, 0, -4), at.add(4, 7, 6))) world.setBlockState(p, Blocks.AIR.getDefaultState());
		for (BlockPos p : BlockPos.iterate(at.add(-4, -1, -4), at.add(4, -1, 6))) world.setBlockState(p, Blocks.SMOOTH_STONE.getDefaultState());
		for (BlockPos p : BlockPos.iterate(at.add(-4, 0, -4), at.add(4, 3, -1))) world.setBlockState(p, Blocks.STONE_BRICKS.getDefaultState());
		turtle(world, TurtleTypes.ARTHROPOD, Vec3d.ofBottomCenter(at.add(0, 0, 4)));
		return at.add(0, 4, -1);
	}

	/** What a barrel turtle saved by 0.20.0 or earlier looks like: 54 slots of anything. */
	static TurtleEntity oldBarrel(ServerWorld world, Vec3d at) {
		TurtleEntity t = turtle(world, TurtleTypes.BARREL, at);
		var old = DefaultedList.ofSize(54, ItemStack.EMPTY);
		old.set(0, new ItemStack(Items.DIAMOND, 7));
		old.set(20, new ItemStack(Items.OAK_LOG, 64));
		old.set(21, new ItemStack(Items.OAK_LOG, 30));
		old.set(53, new ItemStack(Items.DIAMOND_PICKAXE));
		t.setAttached(ModAttachments.STORAGE, old);
		return t;
	}

	/** Issue #44: the demo chain with both pairs close to breeding, a potion loaded and the next one waiting in a hopper. */
	static void tankPotion(ServerWorld world, BlockPos o) {
		ChelonicultureCommand.buildDemo(world, o);
		if (!(world.getBlockEntity(o.add(-1, 1, 0)) instanceof TankBlockEntity tank)) return;
		tank.setStack(TankBlockEntity.SLOT_MODIFIER, ModPotions.stack(ModPotions.GENE_CATALYST));
		for (int i = 0; i < tank.pairs().size(); i++) {
			var pair = tank.pairs().get(i);
			tank.pairs().set(i, pair.withProgress(tank.breedTicks(pair) - 600 * (i + 1)));
		}
		if (world.getBlockEntity(o.add(-3, 0, 2)) instanceof IncubatorBlockEntity inc) inc.setStack(IncubatorBlockEntity.SLOT_FUEL, ItemStack.EMPTY); // its plain clutch should still be there then
		BlockPos top = o.add(1, 3, 1);
		world.setBlockState(top, Blocks.HOPPER.getDefaultState());
		if (world.getBlockEntity(top) instanceof net.minecraft.block.entity.HopperBlockEntity h) h.setStack(0, ModPotions.stack(ModPotions.GENETIC_STABILIZER));
	}

	/** The same a minute later, both clutches in the incubator. */
	static void tankPotionBred(ServerWorld world, BlockPos o) {
		tankPotion(world, o);
		List<BlockPos> parts = List.of(o.add(-1, 1, 0), o.add(-2, 0, 2), o.add(-3, 0, 2)); // tank, tube, incubator
		for (int i = 0; i < 700; i++) ChelonicultureCommand.tickMachines(world, parts);
		if (world.getBlockEntity(parts.get(0)) instanceof TankBlockEntity tank) tank.setStack(TankBlockEntity.SLOT_MODIFIER, ModPotions.stack(ModPotions.GENETIC_STABILIZER));
		if (world.getBlockEntity(o.add(1, 3, 1)) instanceof net.minecraft.inventory.Inventory hopper) hopper.clear();
		for (int i = 0; i < 600; i++) ChelonicultureCommand.tickMachines(world, parts);
	}

	/** A climate incubator saved while it still had a modifier slot: something in every slot. */
	static void oldIncubator(ServerWorld world, BlockPos at) {
		world.setBlockState(at, ModBlocks.INCUBATOR.getDefaultState().with(Climate.CLIMATE, true));
		if (!(world.getBlockEntity(at) instanceof IncubatorBlockEntity inc)) return;
		ItemStack sample = new ItemStack(ModItems.BIOME_SAMPLE);
		sample.set(ModComponents.BIOME, net.minecraft.util.Identifier.ofVanilla("desert"));
		inc.setStack(IncubatorBlockEntity.SLOT_TAGS, new ItemStack(Items.NAME_TAG, 4));
		inc.setStack(IncubatorBlockEntity.SLOT_OLD_MODIFIER, ModPotions.stack(ModPotions.GENE_CATALYST));
		inc.setStack(IncubatorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 16));
		inc.setStack(IncubatorBlockEntity.SLOT_BIOME, sample);
		inc.setStack(IncubatorBlockEntity.SLOT_LAMP, new ItemStack(Items.RED_DYE));
	}

	/** An adult with no slot genes, so no Passive or Safe one spoils the test. */
	private static TurtleEntity turtle(ServerWorld world, TurtleType type, Vec3d at) {
		TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, at, type, false, false);
		TurtleHooks.setGenome(t, Genome.of(type, List.of(), Map.of(), false));
		t.setPersistent();
		return t;
	}

	private static <T extends MobEntity> T place(ServerWorld world, EntityType<T> type, BlockPos at) {
		T e = type.create(world, SpawnReason.COMMAND);
		Vec3d v = Vec3d.ofBottomCenter(at);
		e.refreshPositionAndAngles(v.x, v.y, v.z, 0, 0);
		e.setPersistent();
		world.spawnEntity(e);
		return e;
	}

	private TurtleRigs() {}
}
