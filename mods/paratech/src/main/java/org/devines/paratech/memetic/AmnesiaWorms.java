package org.devines.paratech.memetic;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootPool;
import net.minecraft.loot.condition.MatchToolLootCondition;
import net.minecraft.loot.condition.RandomChanceLootCondition;
import net.minecraft.loot.condition.SurvivesExplosionLootCondition;
import net.minecraft.loot.entry.ItemEntry;
import net.minecraft.predicate.NumberRange;
import net.minecraft.predicate.item.EnchantmentPredicate;
import net.minecraft.predicate.item.EnchantmentsPredicate;
import net.minecraft.predicate.item.ItemPredicate;
import net.minecraft.predicate.item.ItemSubPredicateTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Tuning;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Amnesia worms don't stay: a stack is gone after half a minute on a player, or ten seconds on the ground. Nothing shows it. The
 * clocks are kept here and not on the items, so worms always stack and there is nothing to read. A clock belongs to one stack in one
 * place: moved to another slot, a container or the ground, or with more worms put to it, it starts over. Shuffling them is meant to work.
 */
public final class AmnesiaWorms {
	/** Lifetimes in ticks. */
	public static final int CARRIED = Tuning.WORM_CARRIED * 20, DROPPED = Tuning.WORM_DROPPED * 20;
	/** Places of a player's that are no inventory slots; crafting slots count down from the last. A bundle's worms go by its slot, this much on. */
	private static final int CURSOR = -1, GRID = -2, BUNDLE = 1_000;

	/** A stack that sits somewhere since a moment (world time), and how many worms it has. */
	private record Clock(ItemStack stack, int count, long since) {
		/** The clock of what is there now: this one, if nothing was moved or added. */
		static Clock of(@Nullable Clock was, ItemStack stack, int count, long now) { return new Clock(stack, count, was != null && was.stack == stack && count <= was.count ? was.since : now); }
		Clock older(int ticks) { return new Clock(stack, count, since - ticks); }
	}

	private static final Map<PlayerEntity, Map<Integer, Clock>> ON_PLAYERS = new WeakHashMap<>();
	private static final Map<ItemEntity, Clock> ON_GROUND = new WeakHashMap<>();

	public static boolean is(ItemStack stack) { return stack.isOf(ModItems.AMNESIA_WORM); }

	/** Looks at everything on a player: every slot, the cursor, a crafting grid, and bundles. Done every tick, so no move goes unseen. */
	public static void carried(PlayerEntity player, long now) {
		Map<Integer, Clock> were = ON_PLAYERS.getOrDefault(player, Map.of()), are = new HashMap<>();
		boolean gone = false;
		for (int i = 0; i < player.getInventory().size(); i++) gone |= look(player.getInventory().getStack(i), i, now, were, are);
		gone |= look(player.currentScreenHandler.getCursorStack(), CURSOR, now, were, are);
		for (Slot slot : player.currentScreenHandler.slots) if (slot.inventory instanceof CraftingInventory && look(slot.getStack(), GRID - slot.id, now, were, are)) {
			gone = true;
			player.currentScreenHandler.onContentChanged(slot.inventory);
		}
		if (are.isEmpty()) ON_PLAYERS.remove(player); else ON_PLAYERS.put(player, are);
		if (!gone) return;
		player.getInventory().markDirty();
		PackCore.signal("paratech:worm_gone");
	}

	private static boolean look(ItemStack stack, int place, long now, Map<Integer, Clock> were, Map<Integer, Clock> are) {
		if (stack.isEmpty()) return false;
		BundleContentsComponent bundle = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
		int count = is(stack) ? stack.getCount() : bundle == null ? 0 : bundle.stream().filter(AmnesiaWorms::is).mapToInt(ItemStack::getCount).sum();
		if (count == 0) return false;
		if (bundle != null) place += BUNDLE;
		stack.remove(ModComponents.WORM_AGE);
		Clock clock = Clock.of(were.get(place), stack, count, now);
		if (now - clock.since < CARRIED) { are.put(place, clock); return false; }
		if (bundle == null) stack.setCount(0);
		else stack.set(DataComponentTypes.BUNDLE_CONTENTS, new BundleContentsComponent(bundle.stream().filter(s -> !is(s)).map(ItemStack::copy).toList()));
		return true;
	}

	/** Looks at worms on the ground. Two lots that merge get a new stack, so a new clock. */
	public static void dropped(ItemEntity item, long now) {
		if (item.getStack().contains(ModComponents.WORM_AGE)) {
			ItemStack clean = item.getStack().copy(); // the entity only tells clients of a stack it is given
			clean.remove(ModComponents.WORM_AGE);
			item.setStack(clean);
		}
		Clock clock = Clock.of(ON_GROUND.get(item), item.getStack(), item.getStack().getCount(), now);
		if (now - clock.since < DROPPED) ON_GROUND.put(item, clock); else item.discard();
	}

	/** For testing: as if the worms on a player, or lying somewhere, had been there this much longer. */
	public static void hurry(PlayerEntity player, int ticks) { ON_PLAYERS.computeIfPresent(player, (p, clocks) -> { clocks.replaceAll((place, clock) -> clock.older(ticks)); return clocks; }); }
	public static void hurry(ItemEntity item, int ticks) { ON_GROUND.computeIfPresent(item, (e, clock) -> clock.older(ticks)); }

	public static List<? extends ItemEntity> onGround(ServerWorld world) { return world.getEntitiesByType(EntityType.ITEM, e -> is(e.getStack())); }

	private static void tick(ServerWorld world) {
		if (world.getTime() % 10 == 0) for (ItemEntity item : onGround(world)) dropped(item, world.getTime());
		for (ServerPlayerEntity player : world.getPlayers()) carried(player, world.getTime());
	}

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(AmnesiaWorms::tick);
		LootTableEvents.MODIFY.register((key, table, source, registries) -> {
			if (Blocks.DIRT.getLootTableKey().filter(key::equals).isEmpty()) return;
			var silkTouch = new EnchantmentPredicate(registries.getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), NumberRange.IntRange.atLeast(1));
			table.pool(LootPool.builder().with(ItemEntry.builder(ModItems.AMNESIA_WORM))
				.conditionally(MatchToolLootCondition.builder(ItemPredicate.Builder.create().subPredicate(ItemSubPredicateTypes.ENCHANTMENTS, EnchantmentsPredicate.enchantments(List.of(silkTouch)))).invert())
				.conditionally(RandomChanceLootCondition.builder(Tuning.WORM_CHANCE))
				.conditionally(SurvivesExplosionLootCondition.builder()));
		});
	}

	private AmnesiaWorms() {}
}
