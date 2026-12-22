package org.devines.syn_cheloniculture_eateverything;

import net.fabricmc.api.ModInitializer;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.Item;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.loot.context.LootWorldContext;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.command.ChelonicultureCommand;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.eateverything.EatCommand;
import org.devines.eateverything.ModFoods;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * Bred turtles skip the turtle loot table when they die, so this hands out its raw turtle (soup if it died burning) and
 * nothing else from it. Meat turtles also get every raw meat Eat Everything adds.
 */
public class SynChelonicultureEateverything implements ModInitializer {
	public static final String MOD_ID = "syn_cheloniculture_eateverything";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		TurtleTypes.addDrops(TurtleTypes.MEAT, ModFoods.rawMeats().stream().map(Registries.ITEM::getId).toList());
		TurtleHooks.DEATH_DROPS.add(SynChelonicultureEateverything::dropMeat);
		EatCommand.EXTRA_CHECKS.add(SynChelonicultureEateverything::selftest);
		LOGGER.info("Synergy: cheloniculture + eateverything loaded");
	}

	/** Rolls the turtle loot table itself, so Looting and cooking by fire work as they do for any animal. */
	private static void dropMeat(ServerWorld world, TurtleEntity turtle, DamageSource source) {
		var key = turtle.getLootTableKey();
		if (key.isEmpty()) return;
		LootWorldContext context = new LootWorldContext.Builder(world)
			.add(LootContextParameters.THIS_ENTITY, turtle)
			.add(LootContextParameters.ORIGIN, turtle.getPos())
			.add(LootContextParameters.DAMAGE_SOURCE, source)
			.addOptional(LootContextParameters.ATTACKING_ENTITY, source.getAttacker())
			.addOptional(LootContextParameters.DIRECT_ATTACKING_ENTITY, source.getSource())
			.build(LootContextTypes.ENTITY);
		world.getServer().getReloadableRegistries().getLootTable(key.get()).generateLoot(context, stack -> {
			if (stack.isOf(ModFoods.RAW_TURTLE) || stack.isOf(ModFoods.TURTLE_SOUP)) turtle.dropStack(world, stack);
		});
	}

	private static void selftest(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		for (TurtleType type : TurtleTypes.all()) {
			int raw = kill(world, at, type, false, false, ModFoods.RAW_TURTLE);
			check.accept(raw >= 1 && raw <= 2, "a killed " + type.id() + " turtle drops 1-2 raw turtle, got " + raw);
		}
		check.accept(kill(world, at, TurtleTypes.MEAT, true, false, ModFoods.RAW_TURTLE) == 0, "a baby turtle drops no meat");
		check.accept(kill(world, at, TurtleTypes.MEAT, false, true, ModFoods.TURTLE_SOUP) >= 1, "a burning turtle drops turtle soup");
		List<Item> made = TurtleHooks.dropItems(TurtleTypes.MEAT);
		for (Item meat : ModFoods.rawMeats()) check.accept(made.contains(meat), "meat turtles produce " + meat);
	}

	/** Kills one turtle and counts the {@code item}s it leaves. */
	private static int kill(ServerWorld world, BlockPos at, TurtleType type, boolean baby, boolean burning, Item item) {
		TurtleEntity turtle = ChelonicultureCommand.spawnTurtle(world, Vec3d.ofBottomCenter(at), type, baby, false);
		if (burning) turtle.setOnFireFor(5);
		turtle.kill(world);
		int n = 0;
		for (ItemEntity e : world.getEntitiesByClass(ItemEntity.class, new Box(at).expand(4), e -> true)) {
			if (e.getStack().isOf(item)) n += e.getStack().getCount();
			e.discard();
		}
		turtle.discard();
		return n;
	}
}
