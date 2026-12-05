package org.devines.cheloniculture.command;

import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.Biome;
import org.devines.cheloniculture.ModBlocks;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.automation.Cargo;
import org.devines.cheloniculture.automation.NurseryBlockEntity;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.climate.Climate;
import org.devines.cheloniculture.climate.ClimateFamily;
import org.devines.cheloniculture.climate.Conditions;
import org.devines.cheloniculture.climate.Habitat;
import org.devines.cheloniculture.climate.Production;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Selftest for where turtles live: climate multipliers (wild, incubator, nursery), the biome's log and the light's color. */
final class HabitatChecks {
	static void run(ServerWorld world, BlockPos o, Random r, BiConsumer<Boolean, String> check) {
		climates(r, check);
		logs(world, r, check);
		light(world, o, r, check);
		machines(world, o.add(6, 0, 0), r, check);
	}

	private static void climates(Random r, BiConsumer<Boolean, String> check) {
		for (TurtleType t : TurtleTypes.all()) {
			Habitat.Prefs p = Habitat.climate(t);
			check.accept(!p.ideal().isEmpty() && !p.disliked().isEmpty(), t.id() + " has an ideal and a disliked climate");
			check.accept(p.ideal().stream().noneMatch(p.disliked()::contains), t.id() + ": ideal and disliked overlap");
			check.accept(!p.ideal().contains(ClimateFamily.NONE) && !p.disliked().contains(ClimateFamily.NONE), t.id() + ": 'anywhere' is not a climate");
		}
		check.accept(Habitat.climateFactor(TurtleTypes.ICE, ClimateFamily.SNOW) == Habitat.IDEAL
			&& Habitat.climateFactor(TurtleTypes.ICE, ClimateFamily.NETHER) == Habitat.DISLIKED
			&& Habitat.climateFactor(TurtleTypes.ICE, ClimateFamily.GRASS) == Habitat.NEUTRAL
			&& Habitat.climateFactor(TurtleTypes.ICE, ClimateFamily.NONE) == Habitat.NEUTRAL, "ice: ideal snow, dislikes the Nether");
		check.accept(Habitat.IDEAL > 1 && Habitat.DISLIKED < 1, "ideal speeds up, disliked slows down");
		check.accept(Habitat.factor(TurtleTypes.NETHER, ClimateFamily.NETHER) == Habitat.IDEAL && Habitat.factor(TurtleTypes.NETHER, ClimateFamily.SNOW) == Habitat.DISLIKED,
			"nether turtles: ideal Nether, dislike snow");
		check.accept(Habitat.scale(4, 0.5, r) == 2 && Habitat.scale(2, 1.5, r) == 3 && Habitat.scale(0, 1.5, r) == 0, "whole drop counts scale exactly");
		int sum = 0;
		for (int i = 0; i < 4000; i++) sum += Habitat.scale(3, 0.5, r);
		check.accept(Math.abs(sum / 4000.0 - 1.5) < 0.08, "fractional drops are rolled fairly (" + sum / 4000.0 + ")");
	}

	private static RegistryEntry<Biome> biome(ServerWorld world, String id) {
		return world.getRegistryManager().getOrThrow(RegistryKeys.BIOME).getEntry(Identifier.ofVanilla(id)).orElseThrow();
	}

	private static void logs(ServerWorld world, Random r, BiConsumer<Boolean, String> check) {
		Map<String, String> expect = Map.ofEntries(Map.entry("birch_forest", "birch_log"), Map.entry("old_growth_birch_forest", "birch_log"),
			Map.entry("jungle", "jungle_log"), Map.entry("bamboo_jungle", "jungle_log"), Map.entry("savanna", "acacia_log"),
			Map.entry("dark_forest", "dark_oak_log"), Map.entry("pale_garden", "pale_oak_log"), Map.entry("cherry_grove", "cherry_log"),
			Map.entry("mangrove_swamp", "mangrove_log"), Map.entry("taiga", "spruce_log"), Map.entry("snowy_taiga", "spruce_log"),
			Map.entry("grove", "spruce_log"), Map.entry("forest", "oak_log"), Map.entry("plains", "oak_log"),
			Map.entry("crimson_forest", "crimson_stem"), Map.entry("warped_forest", "warped_stem"));
		for (var e : expect.entrySet()) {
			Conditions c = Conditions.of(biome(world, e.getKey()), null);
			boolean ok = true;
			for (int i = 0; i < 10; i++) ok &= Registries.ITEM.getId(Production.pick(TurtleTypes.WOODEN, c, r)).getPath().equals(e.getValue());
			check.accept(ok, "a wooden turtle in " + e.getKey() + " drops " + e.getValue());
		}
		Conditions wastes = Conditions.of(biome(world, "nether_wastes"), null);
		boolean stems = true;
		for (int i = 0; i < 20; i++) stems &= Registries.ITEM.getId(Production.pick(TurtleTypes.WOODEN, wastes, r)).getPath().endsWith("_stem");
		check.accept(stems, "a wooden turtle anywhere in the Nether drops stems");
		Conditions plains = Conditions.of(biome(world, "plains"), null), warped = Conditions.of(biome(world, "warped_forest"), null);
		boolean onlyStems = true;
		for (int i = 0; i < 20; i++) onlyStems &= Registries.ITEM.getId(Production.pick(TurtleTypes.NETHER_WOOD, plains, r)).getPath().endsWith("_stem");
		check.accept(onlyStems, "a nether stem turtle never drops overworld logs");
		check.accept(Production.pick(TurtleTypes.NETHER_WOOD, warped, r) == Items.WARPED_STEM, "a nether stem turtle in a warped forest drops warped stems");
		check.accept(TurtleTypes.WOODEN.drops().contains(Registries.ITEM.getId(Production.pick(TurtleTypes.WOODEN, Conditions.of(null, null), r))),
			"with no biome, a wooden turtle drops any of its logs");
	}

	private static void light(ServerWorld world, BlockPos o, Random r, BiConsumer<Boolean, String> check) {
		for (DyeColor color : DyeColor.values()) {
			Conditions lit = new Conditions(null, ClimateFamily.NONE, false, color);
			boolean ok = true;
			for (int i = 0; i < 8; i++) ok &= Registries.ITEM.getId(Production.pick(TurtleTypes.RAINBOW, lit, r)).getPath().equals(color.getName() + "_dye");
			check.accept(ok, "rainbow under " + color.getName() + " light drops " + color.getName() + " dye");
		}
		List<Identifier> wool = java.util.Arrays.stream(DyeColor.values()).map(d -> Identifier.ofVanilla(d.getName() + "_wool")).toList();
		check.accept(Production.colored(wool, DyeColor.BLUE).equals(List.of(Identifier.ofVanilla("blue_wool")))
			&& Production.colored(wool, DyeColor.GRAY).equals(List.of(Identifier.ofVanilla("gray_wool"))), "light picks the one matching color (blue is not light blue)");
		check.accept(Production.multicolor(TurtleTypes.RAINBOW) && !Production.multicolor(TurtleTypes.WOODEN) && !Production.multicolor(TurtleTypes.DIAMOND), "rainbow is multicolor");
		check.accept(Production.pick(TurtleTypes.DIAMOND, new Conditions(null, ClimateFamily.NONE, false, DyeColor.RED), r) == Items.DIAMOND, "light leaves single drops alone");
		for (TurtleType t : TurtleTypes.all()) if (Production.multicolor(t)) {
			for (DyeColor d : DyeColor.values()) {
				Item item = Production.pick(t, new Conditions(null, ClimateFamily.NONE, false, d), r);
				check.accept(item != null && (Production.colored(t.drops(), d).isEmpty() || Registries.ITEM.getId(item).getPath().startsWith(d.getName() + "_")),
					t.id() + " follows " + d.getName() + " light");
			}
		}

		// in the world: the first block overhead decides
		BlockPos at = o.add(0, 1, 0);
		ChelonicultureCommand.clearBox(world, at, at.up(6));
		world.setBlockState(at.up(4), Blocks.RED_STAINED_GLASS.getDefaultState());
		check.accept(Conditions.lightAbove(world, at) == DyeColor.RED, "red stained glass overhead makes red light");
		world.setBlockState(at.up(2), Blocks.LIME_STAINED_GLASS_PANE.getDefaultState());
		check.accept(Conditions.lightAbove(world, at) == DyeColor.LIME, "the nearest glass wins, panes count");
		world.setBlockState(at.up(1), Blocks.STONE.getDefaultState());
		check.accept(Conditions.lightAbove(world, at) == null, "a solid roof blocks the light");
		ChelonicultureCommand.clearBox(world, at, at.up(6));
	}

	private static ItemStack sample(String biome) {
		ItemStack s = new ItemStack(ModItems.BIOME_SAMPLE);
		s.set(ModComponents.BIOME, Identifier.ofVanilla(biome));
		return s;
	}

	private static void machines(ServerWorld world, BlockPos o, Random r, BiConsumer<Boolean, String> check) {
		// incubator: a clutch hatches faster in its parents' ideal climate, slower in one they dislike
		BlockPos inc = o.add(0, 1, 0);
		ChelonicultureCommand.clearBox(world, inc.add(-1, -1, -1), inc.add(1, 1, 1));
		world.setBlockState(inc, ModBlocks.INCUBATOR.getDefaultState().with(Climate.CLIMATE, true));
		if (world.getBlockEntity(inc) instanceof IncubatorBlockEntity be) {
			be.setStack(IncubatorBlockEntity.SLOT_BIOME, sample("snowy_plains"));
			Genome ice = Genetics.wild(TurtleTypes.ICE, r), gold = Genetics.wild(TurtleTypes.GOLD, r);
			IncubatorBlockEntity.tryAbsorb(world, inc, ice, ice, 1);
			IncubatorBlockEntity.tryAbsorb(world, inc, gold, gold, 1);
			for (int i = 0; i < 200; i++) IncubatorBlockEntity.tick(world, inc, world.getBlockState(inc), be);
			int icy = be.clutches().get(0).progress(), golden = be.clutches().get(1).progress();
			check.accept(icy > 250 && icy < 350 && golden > 60 && golden < 140, "snowy incubator: ice clutch x1.5 (" + icy + "/200), gold clutch x0.5 (" + golden + "/200)");
			check.accept(IncubatorBlockEntity.hatchFactor(be.clutches().get(0), be.conditions()) == Habitat.IDEAL, "hatch factor follows the sample");
			// dimensions, as in the nursery: Nether/End eggs only hatch in their own realm's climate, Overworld eggs are stunted elsewhere
			be.clear();
			Genome hot = Genetics.wild(ChelonicultureCommand.realmType(org.devines.cheloniculture.automation.NurseryRealm.NETHER), r);
			Genome far = Genetics.wild(ChelonicultureCommand.realmType(org.devines.cheloniculture.automation.NurseryRealm.END), r);
			var netherClutch = new org.devines.cheloniculture.block.IncubatorClutch(hot, ice, 1, 0);
			var endClutch = new org.devines.cheloniculture.block.IncubatorClutch(far, hot, 1, 0);
			var iceClutch = new org.devines.cheloniculture.block.IncubatorClutch(ice, ice, 1, 0);
			check.accept(IncubatorBlockEntity.realmFactor(netherClutch, be.conditions()) == 0 && IncubatorBlockEntity.realmFactor(endClutch, be.conditions()) == 0
				&& IncubatorBlockEntity.realmFactor(iceClutch, be.conditions()) == 1, "Overworld incubator: Nether and End clutches (either parent) never hatch");
			be.setStack(IncubatorBlockEntity.SLOT_BIOME, sample("nether_wastes"));
			check.accept(IncubatorBlockEntity.realmFactor(netherClutch, be.conditions()) == 1 && IncubatorBlockEntity.realmFactor(endClutch, be.conditions()) == 0
				&& IncubatorBlockEntity.realmFactor(iceClutch, be.conditions()) == org.devines.cheloniculture.automation.NurseryRealm.STUNTED, "Nether sample: Nether clutch hatches, End clutch frozen, Overworld clutch stunted");
			be.setStack(IncubatorBlockEntity.SLOT_BIOME, sample("the_end"));
			check.accept(IncubatorBlockEntity.realmFactor(endClutch, be.conditions()) == 1 && IncubatorBlockEntity.realmFactor(netherClutch, be.conditions()) == 0, "End sample: End clutch hatches");
			IncubatorBlockEntity.tryAbsorb(world, inc, hot, hot, 1);
			be.setStack(IncubatorBlockEntity.SLOT_BIOME, sample("snowy_plains"));
			for (int i = 0; i < 50; i++) IncubatorBlockEntity.tick(world, inc, world.getBlockState(inc), be);
			var last = be.clutches().get(be.clutches().size() - 1);
			check.accept(last.mother().turtleType() == hot.turtleType() && last.progress() == 0, "a Nether clutch in a snowy incubator makes no progress");
			be.clear();
		} else check.accept(false, "habitat incubator placed");
		ChelonicultureCommand.clearBox(world, inc.add(-1, -1, -1), inc.add(1, 1, 1));

		// nursery: ideal climate grows faster, lamp color picks rainbow dye, sample biome picks the log
		BlockPos n = o.add(4, 0, 0);
		ChelonicultureCommand.buildNursery(world, n);
		if (world.getBlockEntity(n) instanceof NurseryBlockEntity nursery && nursery.upgrade()) {
			nursery.setStack(NurseryBlockEntity.SLOT_BIOME, sample("snowy_plains"));
			nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.ICE, r), true)));
			nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.GOLD, r), true)));
			int ice = nursery.occupants().get(0).age(), gold = nursery.occupants().get(1).age();
			nursery.serverTick(world);
			int iceStep = nursery.occupants().get(0).age() - ice, goldStep = nursery.occupants().get(1).age() - gold;
			check.accept(iceStep > NurseryBlockEntity.SPEED && goldStep < NurseryBlockEntity.SPEED, "snow: ice grows faster (" + iceStep + "), gold slower (" + goldStep + ")");
			nursery.clear();
			nursery.takeTurtle(); nursery.takeTurtle();

			nursery.setStack(NurseryBlockEntity.SLOT_BIOME, sample("birch_forest"));
			nursery.setStack(NurseryBlockEntity.SLOT_LAMP, new ItemStack(Items.MAGENTA_DYE));
			for (int i = 0; i < 4; i++) {
				nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.RAINBOW, r), false).withAge(-1)));
				nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.WOODEN, r), false).withAge(-1)));
				nursery.serverTick(world);
			}
			long otherDyes = TurtleHooks.dropItems(TurtleTypes.RAINBOW).stream().filter(d -> d != Items.MAGENTA_DYE && nursery.count(d) > 0).count();
			check.accept(nursery.count(Items.MAGENTA_DYE) > 0 && otherDyes == 0, "a magenta lamp makes rainbow turtles drop only magenta dye");
			long otherLogs = TurtleHooks.dropItems(TurtleTypes.WOODEN).stream().filter(l -> l != Items.BIRCH_LOG && nursery.count(l) > 0).count();
			check.accept(nursery.count(Items.BIRCH_LOG) > 0 && otherLogs == 0, "a birch forest sample makes wooden turtles drop birch logs");
			nursery.clear();
			while (nursery.takeTurtle() != null) {}
		} else check.accept(false, "habitat nursery built and upgraded");
		ChelonicultureCommand.clearBox(world, n.add(-1, -1, -1), n.add(3, 3, 3));
		for (var e : world.getEntitiesByClass(net.minecraft.entity.Entity.class, new net.minecraft.util.math.Box(o).expand(12),
				e -> e instanceof net.minecraft.entity.ItemEntity || e instanceof net.minecraft.entity.passive.TurtleEntity)) e.discard();
	}

	private HabitatChecks() {}
}
