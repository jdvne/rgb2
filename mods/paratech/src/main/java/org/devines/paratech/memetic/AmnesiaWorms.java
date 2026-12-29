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
import net.minecraft.particle.ParticleTypes;
import net.minecraft.predicate.NumberRange;
import net.minecraft.predicate.item.EnchantmentPredicate;
import net.minecraft.predicate.item.EnchantmentsPredicate;
import net.minecraft.predicate.item.ItemPredicate;
import net.minecraft.predicate.item.ItemSubPredicateTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Tuning;

import java.util.ArrayList;
import java.util.List;

/**
 * Amnesia worms don't stay. Each stack carries how much of its life is used up, in ticks of being carried, and once a second, in
 * step across the whole server, what is on a player ages by a second and what lies on the ground by three. Nothing else ages
 * them, so a chest stops the clock, and nothing ever turns it back.
 */
public final class AmnesiaWorms {
	/** A worm's life, and what a second on the ground takes of it. */
	public static final int LIFE = Tuning.WORM_CARRIED * 20, SECOND = 20, DROPPED_SECOND = LIFE / Tuning.WORM_DROPPED;

	public static boolean is(ItemStack stack) { return stack.isOf(ModItems.AMNESIA_WORM); }
	public static int age(ItemStack stack) { return stack.getOrDefault(ModComponents.WORM_AGE, 0); }

	/** Uses up some of a stack's life; empties it, and returns true, when that was the last of it. A new worm's clock only starts. */
	public static boolean age(ItemStack stack, int ticks) {
		if (!is(stack)) return false;
		Integer age = stack.get(ModComponents.WORM_AGE);
		stack.set(ModComponents.WORM_AGE, age == null ? 0 : age + ticks);
		if (age == null || age + ticks < LIFE) return false;
		stack.setCount(0);
		return true;
	}

	/** Puts as many as fit of one stack on another; the lot is as old as the older. */
	public static boolean merge(ItemStack onto, ItemStack from, int max) {
		int n = Math.min(from.getCount(), max - onto.getCount());
		if (!is(onto) || !is(from) || n <= 0) return false;
		onto.set(ModComponents.WORM_AGE, Math.max(age(onto), age(from)));
		onto.increment(n);
		from.decrement(n);
		return true;
	}

	/** Ages everything on a player: every slot, the cursor, a crafting grid, and bundles. */
	public static void carried(PlayerEntity player, int ticks) {
		boolean gone = false;
		for (int i = 0; i < player.getInventory().size(); i++) gone |= stack(player.getInventory().getStack(i), ticks);
		gone |= stack(player.currentScreenHandler.getCursorStack(), ticks);
		for (Slot slot : player.currentScreenHandler.slots) if (slot.inventory instanceof CraftingInventory && stack(slot.getStack(), ticks)) {
			gone = true;
			player.currentScreenHandler.onContentChanged(slot.inventory);
		}
		if (!gone) return;
		player.getInventory().markDirty();
		player.playSoundToPlayer(SoundEvents.BLOCK_ROOTED_DIRT_BREAK, SoundCategory.PLAYERS, 0.6f, 1.7f);
		player.sendMessage(Text.translatable("message.paratech.worm_gone").formatted(Formatting.GRAY), true);
		PackCore.signal("paratech:worm_gone");
	}

	private static boolean stack(ItemStack stack, int ticks) {
		if (age(stack, ticks)) return true;
		BundleContentsComponent bundle = stack.get(DataComponentTypes.BUNDLE_CONTENTS);
		if (bundle == null || bundle.stream().noneMatch(AmnesiaWorms::is)) return false;
		List<ItemStack> left = new ArrayList<>();
		boolean gone = false;
		for (ItemStack s : bundle.iterateCopy()) if (age(s, ticks)) gone = true; else left.add(s);
		stack.set(DataComponentTypes.BUNDLE_CONTENTS, new BundleContentsComponent(left));
		return gone;
	}

	public static void dropped(ItemEntity item, int ticks) {
		ItemStack stack = item.getStack().copy(); // the entity only tells clients of a stack it is given
		boolean gone = age(stack, ticks);
		if (!gone) { item.setStack(stack); return; }
		if (item.getWorld() instanceof ServerWorld world) world.spawnParticles(ParticleTypes.MYCELIUM, item.getX(), item.getY() + 0.2, item.getZ(), 8, 0.1, 0.1, 0.1, 0);
		item.discard();
	}

	public static List<? extends ItemEntity> onGround(ServerWorld world) { return world.getEntitiesByType(EntityType.ITEM, e -> is(e.getStack())); }

	private static void tick(ServerWorld world) {
		if (world.getTime() % SECOND != 0) return;
		for (ItemEntity item : onGround(world)) dropped(item, DROPPED_SECOND);
		for (ServerPlayerEntity player : world.getPlayers()) carried(player, SECOND);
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
