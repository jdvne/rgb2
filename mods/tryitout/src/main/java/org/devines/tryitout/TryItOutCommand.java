package org.devines.tryitout;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.Language;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

import java.util.ArrayList;
import java.util.List;

/** {@code /tryitout} [list | run <tutorial> [step] | leave | selftest]. The menu (H) is the normal way in. */
final class TryItOutCommand {
	private TryItOutCommand() {}

	static void register(CommandDispatcher<ServerCommandSource> d) {
		d.register(CommandManager.literal("tryitout")
			.executes(c -> { c.getSource().sendFeedback(() -> Text.translatable("tryitout.msg.howto"), false); return 1; })
			.then(CommandManager.literal("list").executes(TryItOutCommand::list))
			.then(CommandManager.literal("leave").executes(c -> { Sandbox.leave(c.getSource().getPlayerOrThrow()); return 1; }))
			.then(CommandManager.literal("run").then(CommandManager.argument("tutorial", IdentifierArgumentType.identifier())
				.suggests((c, b) -> CommandSource.suggestIdentifiers(TryItOut.ids(), b))
				.executes(c -> run(c, 0))
				.then(CommandManager.argument("step", IntegerArgumentType.integer(1)).executes(c -> run(c, IntegerArgumentType.getInteger(c, "step") - 1)))))
			.then(CommandManager.literal("selftest").requires(s -> s.hasPermissionLevel(2)).executes(TryItOutCommand::selftest)));
	}

	private static int list(CommandContext<ServerCommandSource> c) {
		for (Tutorial t : TryItOut.all()) {
			c.getSource().sendFeedback(() -> Text.literal(t.id() + " (" + t.steps().size() + " steps, " + String.join(" + ", t.mods()) + ")"), false);
		}
		return TryItOut.all().size();
	}

	private static int run(CommandContext<ServerCommandSource> c, int step) throws CommandSyntaxException {
		Identifier id = IdentifierArgumentType.getIdentifier(c, "tutorial");
		return TryItOut.run(c.getSource().getPlayerOrThrow(), id, step) ? 1 : 0;
	}

	/**
	 * Runs every scene and action of every tutorial with a fake player on a scratch plot in the sky above overworld spawn
	 * (spawn chunks are always loaded, unlike a sandbox plot), checks each step's expectations and that its text exists,
	 * then wipes the plot. Prints TRYITOUT_SELFTEST PASS/FAIL for ./dev smoke.
	 */
	private static int selftest(CommandContext<ServerCommandSource> c) {
		ServerWorld world = c.getSource().getServer().getOverworld();
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		var check = (java.util.function.BiConsumer<Boolean, String>) (ok, what) -> { checks[0]++; if (!ok) failures.add(what); };

		check.accept(Sandbox.world(c.getSource().getServer()) != null, "the sandbox dimension is loaded");
		BlockPos spawn = world.getSpawnPos();
		BlockPos origin = new BlockPos(spawn.getX(), Math.min(world.getTopYInclusive() - Sandbox.HEIGHT - 4, 250), spawn.getZ());
		FakePlayer player = FakePlayer.get(world);
		Language lang = Language.getInstance();
		boolean langLoaded = lang.hasTranslation("tryitout.key.open"); // mod lang is on the server only with Fabric's loader

		// going in puts the inventory away; coming out gives exactly it back
		player.getInventory().clear();
		player.getInventory().offerOrDrop(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND, 7));
		player.removeAttached(TryItOut.SESSION);
		player.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
		player.getEnderChestInventory().clear();
		player.getEnderChestInventory().setStack(3, new net.minecraft.item.ItemStack(net.minecraft.item.Items.EMERALD, 5));
		player.experienceLevel = 12; player.totalExperience = 300; player.experienceProgress = 0.25f;
		Sandbox.enter(player);
		check.accept(player.getInventory().isEmpty() && Sandbox.session(player) != null, "entering stores the inventory");
		check.accept(player.isCreative(), "everyone is in creative inside the sandbox");
		// try to smuggle: fill the ender chest, gain levels, grab items
		player.getEnderChestInventory().setStack(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_BLOCK, 64));
		player.getInventory().offerOrDrop(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_BLOCK, 64));
		player.experienceLevel = 99;
		Sandbox.setActive(player, TryItOut.id("probe"));
		check.accept(TryItOut.id("probe").equals(Sandbox.activeTutorial(player)), "the active tutorial is remembered");
		Sandbox.restore(player);
		check.accept(player.getInventory().count(net.minecraft.item.Items.DIAMOND) == 7 && Sandbox.session(player) == null
			&& player.getInventory().count(net.minecraft.item.Items.DIAMOND_BLOCK) == 0, "leaving gives exactly the old inventory back");
		check.accept(!player.isCreative(), "leaving restores the game mode");
		check.accept(player.getEnderChestInventory().getStack(0).isEmpty() && player.getEnderChestInventory().getStack(3).getCount() == 5, "leaving restores the ender chest");
		check.accept(player.experienceLevel == 12 && player.totalExperience == 300, "leaving restores XP");
		Sandbox.restore(player);
		check.accept(player.getInventory().count(net.minecraft.item.Items.DIAMOND) == 7, "restoring twice changes nothing");

		// whatever they came in as, every way out of a survival scene puts it back
		ServerWorld sandbox = Sandbox.world(c.getSource().getServer());
		for (GameMode was : new GameMode[]{GameMode.SURVIVAL, GameMode.CREATIVE, GameMode.ADVENTURE}) for (String way : List.of("leave", "portal", "death")) {
			player.changeGameMode(was);
			player.setHealth(7);
			Sandbox.enter(player);
			Sandbox.play(player, true);
			check.accept(player.interactionManager.getGameMode() == GameMode.SURVIVAL && player.getHealth() == player.getMaxHealth(), "a survival scene is played in survival, in good health");
			player.getInventory().clear();
			player.getInventory().offerOrDrop(new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_BLOCK));
			switch (way) {
				case "leave" -> Sandbox.restore(player);
				case "portal" -> ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.invoker().afterChangeWorld(player, sandbox, world);
				default -> ServerPlayerEvents.AFTER_RESPAWN.invoker().afterRespawn(player, player, false);
			}
			check.accept(player.interactionManager.getGameMode() == was && player.getHealth() == 7 && Sandbox.session(player) == null && player.getInventory().count(net.minecraft.item.Items.DIAMOND) == 7
				&& player.getInventory().count(net.minecraft.item.Items.DIAMOND_BLOCK) == 0, "out of a survival scene by " + way + ", a " + was.asString() + " player has their mode, health and inventory back");
		}

		List<Tutorial> all = TryItOut.all();
		check.accept(!all.isEmpty(), "at least one tutorial is registered");
		for (Tutorial t : all) {
			if (langLoaded) {
				check.accept(lang.hasTranslation(t.key()) && lang.hasTranslation(t.key() + ".summary"), t.id() + ": title and summary text");
				check.accept(!t.summary().getString().contains("%s"), t.id() + ": the summary has all its values");
			}
			boolean sceneUp = false;
			for (int i = 0; i < t.steps().size(); i++) {
				Tutorial.Step step = t.steps().get(i);
				String name = t.id() + " / " + step.id();
				if (langLoaded) check.accept(lang.hasTranslation(t.key() + "." + step.id()) && lang.hasTranslation(t.key() + "." + step.id() + ".text"), name + ": text");
				if (langLoaded) check.accept(!t.stepText(i).getString().contains("%s"), name + ": the text has all its values");
				if (step.kind() == Tutorial.Kind.TEXT) continue;
				if (step.kind() == Tutorial.Kind.SCENE) {
					player.getInventory().clear();
					Sandbox.clear(world, origin);
					Sandbox.play(player, step.survival());
					check.accept(player.isCreative() != step.survival(), name + ": the right game mode");
					sceneUp = true;
				}
				check.accept(sceneUp, name + ": an action comes after a scene");
				Scene s = new Scene(world, player, origin);
				try {
					step.run().accept(s);
				} catch (RuntimeException e) {
					TryItOut.LOGGER.error("selftest: {} threw", name, e);
					check.accept(false, name + " threw " + e);
					continue;
				}
				for (Tutorial.Check x : step.checks()) {
					boolean ok;
					try { ok = x.test().test(s); } catch (RuntimeException e) { ok = false; TryItOut.LOGGER.error("selftest: check threw", e); }
					check.accept(ok, name + ": " + x.what());
				}
			}
		}
		player.changeGameMode(GameMode.SURVIVAL); // as every other mod's self-test expects its player
		Sandbox.clear(world, origin);
		// deeper than the plot: there is no bedrock under it up here, so what a scene sinks into the ground can go further down
		for (BlockPos p : BlockPos.iterate(origin.add(-Sandbox.RADIUS, -12, -Sandbox.RADIUS), origin.add(Sandbox.RADIUS, -1, Sandbox.RADIUS)))
			world.setBlockState(p, net.minecraft.block.Blocks.AIR.getDefaultState());
		player.getInventory().clear();

		String result = failures.isEmpty()
			? "TRYITOUT_SELFTEST PASS (" + checks[0] + " checks, " + all.size() + " tutorials" + (langLoaded ? "" : ", text not checked") + ")"
			: "TRYITOUT_SELFTEST FAIL " + failures.size() + "/" + checks[0] + ": " + String.join("; ", failures);
		TryItOut.LOGGER.info(result);
		c.getSource().sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}
}
