package org.devines.paratech.command;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.advancement.Advancement;
import net.minecraft.advancement.AdvancementDisplay;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.advancement.AdvancementRewards;
import net.minecraft.advancement.PlacedAdvancement;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.util.Language;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.Feat;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.memetic.AmnesiaEssenceItem;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.thaumaturgy.ThaumaturgyExperimentBlockEntity;
import org.devines.paratech.world.Drones;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for the advancements tab: what is in it, and that each is earned by what it is for and nothing before that. */
final class AdvancementChecks {
	private final Rig r;
	private final ServerWorld world;
	private final BiConsumer<Boolean, String> check;
	private final ServerPlayerEntity player;
	private final List<AdvancementEntry> all;
	/** What the player should have by now. */
	private final Set<String> due = new TreeSet<>();

	static void run(Rig rig, BiConsumer<Boolean, String> check) {
		ServerWorld world = rig.world;
		// fake players achieve nothing, so this is a real one, but for its connection
		ServerPlayerEntity player = new ServerPlayerEntity(world.getServer(), world, new GameProfile(UUID.nameUUIDFromBytes(new byte[]{75}), "[achiever]"), SyncedClientOptions.createDefault());
		player.networkHandler = FakePlayer.get(world, new GameProfile(UUID.nameUUIDFromBytes(new byte[]{75, 1}), "[connection]")).networkHandler;
		world.getPlayers().add(player);
		try {
			AdvancementChecks checks = new AdvancementChecks(rig, player, check);
			checks.tab();
			checks.things();
			checks.hazards();
			checks.experiments();
			check.accept(checks.due.size() == checks.all.size(), "every advancement is earned here; a new one needs its check. Only " + checks.due);
		} finally {
			world.getPlayers().remove(player);
			player.getAdvancementTracker().clearCriteria();
		}
	}

	private AdvancementChecks(Rig r, ServerPlayerEntity player, BiConsumer<Boolean, String> check) {
		this.r = r;
		this.world = r.world;
		this.player = player;
		this.check = check;
		all = world.getServer().getAdvancementLoader().getAdvancements().stream().filter(a -> a.id().getNamespace().equals(Paratech.MOD_ID) && a.value().display().isPresent()).toList();
	}

	// ---- the tab ------------------------------------------------------------------------------------------------------

	private void tab() {
		ModContainer mod = FabricLoader.getInstance().getModContainer(Paratech.MOD_ID).orElseThrow();
		List<Path> files;
		try (var dir = Files.list(mod.findPath("data/paratech/advancement").orElseThrow())) { files = dir.filter(p -> !p.endsWith("unlock_recipes.json")).toList(); }
		catch (IOException e) { throw new UncheckedIOException(e); }
		check.accept(all.size() >= 11 && all.size() == files.size(), "all " + files.size() + " advancements load, got " + all.size());
		for (Path file : files) {
			try { check.accept(Files.readString(file).contains("\"packcore:mods_enabled\""), file.getFileName() + " goes when Paratech is switched off"); }
			catch (IOException e) { throw new UncheckedIOException(e); }
		}
		AdvancementDisplay root = entry("root").value().display().orElseThrow();
		check.accept(!root.shouldShowToast() && !root.shouldAnnounceToChat() && root.getDescription().getString().equals("Welcome to the world of the anomalous."), "the root comes without a popup or a chat message, as vanilla's do, and welcomes: " + root.getDescription().getString());
		for (AdvancementEntry entry : all) {
			Advancement a = entry.value();
			AdvancementDisplay shown = a.display().orElseThrow();
			String id = entry.id().getPath();
			check.accept(known(shown.getTitle()) && known(shown.getDescription()), id + " has a title and a description");
			check.accept(Registries.ITEM.getId(shown.getIcon().getItem()).getNamespace().equals(Paratech.MOD_ID), id + " has an icon of ours, got " + shown.getIcon());
			check.accept(a.rewards().equals(AdvancementRewards.NONE), id + " gives nothing");
			PlacedAdvancement placed = world.getServer().getAdvancementLoader().getManager().get(entry);
			check.accept(placed != null && placed.getRoot().getAdvancementEntry().id().equals(Paratech.id("root")), id + " hangs on the root");
			check.accept(shown.getBackground().isPresent() == a.isRoot() && shown.getBackground().stream().allMatch(b -> mod.findPath("assets/" + b.getNamespace() + "/" + b.getPath()).isPresent()), id + ": the root, and only that, has a background, and it exists");
		}
	}

	private static boolean known(Text text) { return text.getContent() instanceof TranslatableTextContent t && Language.getInstance().hasTranslation(t.getKey()); }

	// ---- earning them -------------------------------------------------------------------------------------------------

	private AdvancementEntry entry(String id) { return world.getServer().getAdvancementLoader().get(Paratech.id(id)); }

	private Set<String> earned(ServerPlayerEntity who) {
		Set<String> ids = new TreeSet<>();
		for (AdvancementEntry a : all) if (who.getAdvancementTracker().getProgress(a).isDone()) ids.add(a.id().getPath());
		return ids;
	}

	/** Nothing new came of this. */
	private void nothing(String what) { check.accept(earned(player).equals(due), what + " earns nothing: has " + earned(player) + ", not " + due); }

	/** Just this one did. */
	private void earns(String id, String what) {
		due.add(id);
		check.accept(earned(player).equals(due), what + " earns " + id + ": has " + earned(player) + ", not " + due);
	}

	/** To be earned again in another way. */
	private void again(String id) {
		AdvancementEntry a = entry(id);
		for (String criterion : a.value().criteria().keySet()) player.getAdvancementTracker().revokeCriterion(a, criterion);
		due.remove(id);
	}

	private void breakBlock(ServerPlayerEntity who, Block block) {
		r.set(2, 0, 0, block);
		who.interactionManager.tryBreakBlock(r.at(2, 0, 0));
	}

	private void have(ItemConvertible item) {
		player.getInventory().setStack(0, new ItemStack(item));
		player.playerScreenHandler.sendContentUpdates();
	}

	private void things() {
		FakePlayer fake = FakePlayer.get(world);
		breakBlock(fake, ModBlocks.DRONE_SHELL);
		for (Feat feat : Feat.values()) feat.by(fake);
		check.accept(earned(fake).isEmpty() && !Feat.HAZARD_SEEN.awaited(fake), "fake players earn nothing, got " + earned(fake));

		breakBlock(player, ModBlocks.SCRANTONUM_BLOCK);
		nothing("breaking other blocks");
		List<Block> scrap = Registries.BLOCK.stream().filter(b -> Drones.isDrone(b.getDefaultState())).toList();
		check.accept(scrap.size() >= 9, "drone scrap to break, got " + scrap);
		for (Block b : scrap) {
			again("root");
			breakBlock(player, b);
			earns("root", "breaking " + b);
		}

		player.onSpawn(); // from here on its inventory is watched
		for (ItemConvertible other : new ItemConvertible[]{ModItems.SCRANTONUM_NUGGET, ModItems.LINKING_TOOL, ModBlocks.PERPETUAL_MOTION_GENERATOR_2}) have(other);
		nothing("having other things");
		have(ModItems.SCRANTONUM_INGOT);
		earns("reality_shielded", "a Scrantonum ingot");
		have(ModItems.ANOMALOUS_DATA_TOOL);
		earns("yeah_science", "a data tool");
		have(ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
		earns("perpetuity", "a generator");
		player.getInventory().clear();
	}

	/** Toward the glyph, or away from it. */
	private void look(boolean at) {
		var stand = r.at(1, -3, 0).toBottomCenterPos();
		player.refreshPositionAndAngles(stand.x, stand.y, stand.z, r.forward.getPositiveHorizontalDegrees() + (at ? 0 : 180), 0);
		player.setHeadYaw(player.getYaw());
		Cognitohazards.look(world, player);
	}

	private void hazards() {
		r.set(6, -3, 1, Blocks.STONE);
		r.set(5, -3, 1, ModBlocks.GLYPHS.getFirst());
		look(false);
		Cognitohazards.give(player, Cognitohazard.HUNGER);
		nothing("a hazard from elsewhere, and a glyph behind you");
		look(true);
		earns("death_perception", "a look at a glyph");
		check.accept(Cognitohazards.of(player).size() == 2, "and it has its effect, has " + Cognitohazards.of(player));
		again("death_perception");
		look(true);
		earns("death_perception", "a look at one whose hazard you have");
		again("death_perception");
		Cognitohazards.clearAll(player);
		Cognitohazards.block(player, true);
		look(true);
		earns("death_perception", "a look with a blocker");
		check.accept(Cognitohazards.of(player).isEmpty(), "which still blocks");
		Cognitohazards.block(player, false);

		Cognitohazards.give(player, Cognitohazard.HUNGER);
		Cognitohazards.lay(player);
		check.accept(Cognitohazards.of(player).isEmpty(), "a bed clears Hunger");
		nothing("a bed");
		drink(ModItems.CLASS_E_AMNESTICS);
		drink(ModItems.CREATIVE_AMNESTICS);
		Cognitohazards.give(player, Cognitohazard.GROUNDED);
		drink(ModItems.CLASS_F_AMNESTICS);
		nothing("a drink that clears nothing");
		for (Item drug : new Item[]{ModItems.CLASS_F_AMNESTICS, ModItems.CLASS_E_AMNESTICS, ModItems.CREATIVE_AMNESTICS}) {
			again("forgetful");
			Cognitohazards.give(player, Cognitohazard.HUNGER);
			drink(drug);
			earns("forgetful", drug.toString());
		}
		again("forgetful");
		Cognitohazards.clearAll(player);
		Cognitohazards.give(player, Cognitohazard.HUNGER);
		for (int i = 0; i < 200 && Cognitohazards.has(player, Cognitohazard.HUNGER); i++) {
			nothing("worm essence that didn't work");
			AmnesiaEssenceItem.drink(world, player);
			player.setHealth(20);
			player.timeUntilRegen = 0;
		}
		earns("forgetful", "worm essence that worked");

		Cognitohazard last = Cognitohazard.values()[Cognitohazard.values().length - 1];
		for (Cognitohazard h : Cognitohazard.values()) if (h != last) Cognitohazards.give(player, h);
		Cognitohazards.block(player, true);
		Cognitohazards.give(player, last);
		Cognitohazards.block(player, false);
		nothing("all hazards but one");
		Cognitohazards.give(player, last);
		earns("brain_melt", "the last hazard");
		Cognitohazards.clearAll(player);
	}

	private void drink(Item drug) { new ItemStack(drug).finishUsing(world, player); }

	private void use(int f, int right) {
		BlockPos pos = r.at(f, right, 0);
		world.getBlockState(pos).onUse(world, player, new BlockHitResult(pos.toCenterPos(), r.forward.getOpposite(), pos, false));
	}

	private void experiments() {
		ProcessingExperimentBlockEntity processing = (ProcessingExperimentBlockEntity) r.machine(3, 2, 0, ModBlocks.PROCESSING_EXPERIMENT, Rf.EXPERIMENT_MAX, new ItemStack(ModItems.IRON_COG));
		processing.serverTick(world);
		use(3, 2);
		nothing("a Processing Experiment at work");
		processing.setProcessed(Processed.ALL);
		var far = r.at(3, 2, 0).toCenterPos().offset(r.forward, -Feat.NEAR - 1);
		player.setPosition(far);
		processing.serverTick(world);
		nothing("one that powers up " + (Feat.NEAR + 1) + " blocks away");
		processing.createMenu(0, player.getInventory(), player);
		earns("naturally_occurring_gears", "opening one that is powered up");
		again("naturally_occurring_gears");
		processing.setEnergy(0);
		for (int i = 0; i < 2 * Rf.PULSE; i++) processing.serverTick(world);
		player.setPosition(far.offset(r.forward, 2));
		nothing("one without power");
		processing.setEnergy(Rf.EXPERIMENT_MAX);
		processing.serverTick(world);
		earns("naturally_occurring_gears", "one that powers up " + (Feat.NEAR - 1) + " blocks away");

		var gateway = r.be(3, 0, 0, org.devines.paratech.machine.MachineBlockEntity.class);
		gateway.setEnergy(Rf.GATEWAY_COST - 1);
		use(3, 0);
		nothing("a gateway short of power");
		gateway.setEnergy(Rf.GATEWAY_COST);
		use(3, 0);
		earns("a_cold_reception", "using a gateway");

		r.set(3, -2, 0, ModBlocks.THAUMATURGY_EXPERIMENT);
		player.experienceLevel = 0;
		use(3, -2);
		nothing("a Thaumaturgy Experiment without the levels");
		for (int i = 0; i < 20; i++) r.be(3, -2, 0, ThaumaturgyExperimentBlockEntity.class).serverTick(world); // lets the button go
		player.experienceLevel = Tuning.THAUMATURGY_LEVELS;
		use(3, -2);
		earns("unfriendly_visit", "starting one");

		r.machine(5, 2, 0, ModBlocks.THAUMATURGY_EXPERIMENT_2, Rf.THAUMATURGY_2_COST);
		player.experienceLevel = 0;
		use(5, 2);
		nothing("a Thaumaturgy Experiment 2 without the levels");
		player.experienceLevel = Tuning.THAUMATURGY_2_LEVELS;
		use(5, 2);
		earns("accidents_happen", "starting one");
	}
}
