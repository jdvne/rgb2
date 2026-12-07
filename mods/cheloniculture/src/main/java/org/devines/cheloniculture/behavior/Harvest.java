package org.devines.cheloniculture.behavior;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.NetherWartBlock;
import net.minecraft.block.TorchflowerBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Property;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldEvents;
import org.devines.cheloniculture.Cheloniculture;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a farmer turtle harvests, and how. Two kinds of plant:
 * <ul>
 * <li><b>Replanted</b>: crops (wheat, carrots, potatoes, beetroots, any modded {@link CropBlock} such as Eat Everything's
 * mustard and cabbage) and nether wart. Fully grown, it is broken, keeps one of its seeds (its pick stack) out of the drops,
 * from its cargo if the drops had none, and plants it straight back.</li>
 * <li><b>Picked</b>: blocks in the {@code cheloniculture:farmer_picks} tag (sweet berry bushes, glow berry vines, Eat
 * Everything's peppercorn vines). Ripe, it picks them the way a player does with an empty hand, so the plant stays. Ripe means
 * a {@code ripe} or {@code berries} property that is true, else an {@code age} property at its top value.</li>
 * </ul>
 * It harvests if and only if the plant is fully grown.
 */
public final class Harvest {
	public static final TagKey<net.minecraft.block.Block> PICKED = TagKey.of(RegistryKeys.BLOCK, Identifier.of(Cheloniculture.MOD_ID, "farmer_picks"));

	/** Something a farmer tends, ripe or not. */
	public static boolean tended(BlockState state) { return replanted(state) || state.isIn(PICKED); }

	/** Torchflower crops are "mature" one step before they turn into a flower, so they are left to finish. */
	private static boolean replanted(BlockState state) {
		return state.getBlock() instanceof CropBlock && !(state.getBlock() instanceof TorchflowerBlock) || state.getBlock() instanceof NetherWartBlock;
	}

	/** Fully grown: the only time it harvests. */
	public static boolean ripe(BlockState state) {
		if (state.getBlock() instanceof CropBlock crop) return replanted(state) && crop.isMature(state);
		if (state.getBlock() instanceof NetherWartBlock) return state.get(NetherWartBlock.AGE) == NetherWartBlock.MAX_AGE;
		if (!state.isIn(PICKED)) return false;
		IntProperty age = null;
		for (Property<?> p : state.getProperties()) {
			if (p instanceof BooleanProperty b && (p.getName().equals("ripe") || p.getName().equals("berries"))) return state.get(b);
			if (p instanceof IntProperty i && p.getName().equals("age")) age = i;
		}
		return age != null && state.get(age).equals(Collections.max(age.getValues()));
	}

	/** Debug and tests: the same plant fully grown (unchanged if it is not something a farmer tends). */
	public static BlockState ripened(BlockState state) {
		if (state.getBlock() instanceof CropBlock crop && replanted(state)) return crop.withAge(crop.getMaxAge());
		if (state.getBlock() instanceof NetherWartBlock) return state.with(NetherWartBlock.AGE, NetherWartBlock.MAX_AGE);
		if (!state.isIn(PICKED)) return state;
		for (Property<?> p : state.getProperties()) {
			if (p instanceof BooleanProperty b && (p.getName().equals("ripe") || p.getName().equals("berries"))) return state.with(b, true);
			if (p instanceof IntProperty i && p.getName().equals("age")) return state.with(i, Collections.max(i.getValues()));
		}
		return state;
	}

	/** The seed a replanted crop grows back from (wheat seeds, a carrot, nether wart, ...). */
	public static Item seed(ServerWorld world, BlockPos pos, BlockState state) { return state.getPickStack(world, pos, false).getItem(); }

	/** What a harvest produced, and whether a replanted crop could not be planted again (no seed, or it cannot stand there). */
	public record Result(List<ItemStack> drops, boolean unplanted) {
		static final Result NONE = new Result(List.of(), false);
	}

	/**
	 * Harvest the plant at {@code pos} if it is fully grown, by hand: its hoe is only for tilling, so it neither changes the
	 * loot nor wears. A replanted crop takes its seed from the drops first, then from the turtle's cargo. Returns the drops
	 * (minus the seed it ate), for the turtle's cargo.
	 */
	public static Result harvest(ServerWorld world, BlockPos pos, TurtleEntity t, MinerState s) {
		BlockState state = world.getBlockState(pos);
		if (!ripe(state)) return Result.NONE;
		List<ItemStack> drops;
		boolean unplanted = false;
		if (replanted(state)) {
			drops = new ArrayList<>(Block.getDroppedStacks(state, world, pos, world.getBlockEntity(pos), t, ItemStack.EMPTY));
			Item seed = seed(world, pos, state);
			boolean ate = false;
			for (ItemStack d : drops) if (!ate && d.isOf(seed)) { d.decrement(1); ate = true; }
			for (int i = 1; !ate && i < MinerState.SLOTS; i++) if (MinerState.loot(i) && s.items.get(i).isOf(seed)) { s.items.get(i).decrement(1); ate = true; }
			drops.removeIf(ItemStack::isEmpty);
			world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, pos, Block.getRawIdFromState(state)); // break particles and sound
			BlockState young = state.getBlock().getDefaultState();
			if (ate && young.canPlaceAt(world, pos)) {
				world.setBlockState(pos, young, Block.NOTIFY_ALL);
				world.playSound(null, pos, young.getSoundGroup().getPlaceSound(), SoundCategory.BLOCKS, 0.8f, 1f);
			} else {
				world.removeBlock(pos, false);
				unplanted = true;
			}
		} else {
			drops = pick(world, pos, state, t);
		}
		return new Result(drops, unplanted);
	}

	/** A seed it sows: what grows into a crop it replants (wheat seeds, carrots, potatoes, beetroot seeds, nether wart, modded crop seeds). */
	public static boolean plantable(ItemStack stack) {
		return stack.getItem() instanceof BlockItem item && replanted(item.getBlock().getDefaultState());
	}

	/** Ground a hoe turns into farmland. */
	public static boolean tillable(BlockState soil) {
		return soil.isOf(Blocks.DIRT) || soil.isOf(Blocks.GRASS_BLOCK) || soil.isOf(Blocks.DIRT_PATH);
	}

	/**
	 * Sow the empty block at {@code pos} (air, or grass or snow it can clear) with a seed chosen at random from what it carries,
	 * then from {@code extra} (the chest behind a stationary farmer). Bare dirt or grass below is tilled to farmland first if it
	 * holds a hoe, which takes a point of wear. Only seeds that can grow there are chosen. True if it planted something.
	 */
	public static boolean sow(ServerWorld world, BlockPos pos, TurtleEntity t, MinerState s, @Nullable Inventory extra) {
		BlockState here = world.getBlockState(pos);
		if (!here.isAir() && !(here.isReplaceable() && here.getFluidState().isEmpty() && !tended(here))) return false;
		BlockPos below = pos.down();
		ItemStack hoe = s.items.get(0);
		boolean till = tillable(world.getBlockState(below)) && !hoe.isEmpty() && world.getBlockState(below.up()).getFluidState().isEmpty();
		// the kinds of seed on hand that would grow here, each with where to take one from
		Map<Item, Runnable> kinds = new LinkedHashMap<>();
		for (int i = 1; i < MinerState.SLOTS; i++) {
			ItemStack stack = s.items.get(i);
			if (MinerState.loot(i) && plantable(stack) && grows(world, pos, stack, till)) kinds.putIfAbsent(stack.getItem(), () -> stack.decrement(1));
		}
		if (extra != null) for (int i = 0; i < extra.size(); i++) {
			ItemStack stack = extra.getStack(i);
			if (plantable(stack) && grows(world, pos, stack, till)) kinds.putIfAbsent(stack.getItem(), () -> { stack.decrement(1); extra.markDirty(); });
		}
		if (kinds.isEmpty()) return false;
		List<Item> choice = new ArrayList<>(kinds.keySet());
		Item seed = choice.get(world.random.nextInt(choice.size()));
		if (till && !(world.getBlockState(below).isOf(Blocks.FARMLAND))) {
			world.setBlockState(below, Blocks.FARMLAND.getDefaultState(), Block.NOTIFY_ALL);
			world.playSound(null, below, SoundEvents.ITEM_HOE_TILL, SoundCategory.BLOCKS, 1f, 1f);
			hoe.damage(1, world, null, item -> t.playSound(SoundEvents.ENTITY_ITEM_BREAK, 1f, 1f));
		}
		BlockState crop = ((BlockItem) seed).getBlock().getDefaultState();
		if (!crop.canPlaceAt(world, pos)) return false;
		kinds.get(seed).run();
		world.setBlockState(pos, crop, Block.NOTIFY_ALL);
		world.playSound(null, pos, crop.getSoundGroup().getPlaceSound(), SoundCategory.BLOCKS, 0.8f, 1f);
		return true;
	}

	/** Would this seed grow at {@code pos}, as the ground is now or (for a crop) once tilled? */
	private static boolean grows(ServerWorld world, BlockPos pos, ItemStack seed, boolean till) {
		Block block = ((BlockItem) seed.getItem()).getBlock();
		if (block.getDefaultState().canPlaceAt(world, pos)) return true;
		return till && block instanceof CropBlock && (world.getBaseLightLevel(pos, 0) >= 8 || world.isSkyVisible(pos));
	}

	/** Pick a ripe plant the way a player would, empty-handed, and gather what it dropped. */
	private static List<ItemStack> pick(ServerWorld world, BlockPos pos, BlockState state, TurtleEntity t) {
		Box around = new Box(pos).expand(1);
		Set<ItemEntity> before = new HashSet<>(world.getEntitiesByClass(ItemEntity.class, around, e -> true));
		FakePlayer hand = FakePlayer.get(world);
		hand.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		hand.refreshPositionAndAngles(t.getX(), t.getY(), t.getZ(), t.getYaw(), 0);
		state.onUse(world, hand, new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false));
		List<ItemStack> out = new ArrayList<>();
		for (ItemEntity e : world.getEntitiesByClass(ItemEntity.class, around, e -> !before.contains(e) && e.isAlive())) {
			out.add(e.getStack().copy());
			e.discard();
		}
		return out;
	}

	private Harvest() {}
}
