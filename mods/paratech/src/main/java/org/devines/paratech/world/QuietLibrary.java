package org.devines.paratech.world;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChiseledBookshelfBlockEntity;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.EnchantmentTags;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.math.random.Xoroshiro128PlusPlusRandom;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.source.BiomeCoords;
import net.minecraft.world.gen.structure.Structure;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.IntBinaryOperator;

/** Where a Quiet Library can stand, and building one; what it looks like and holds is {@link LibraryLayout}. */
public final class QuietLibrary {
	/** Most the ground may rise or fall from the doorstep: the footing reaches this far down. */
	private static final int MAX_SLOPE = LibraryLayout.FOOTING - 1;

	static BlockBox box(BlockPos origin, BlockRotation rotation) {
		return BlockBox.create(BuiltPiece.place(new BlockPos(-LibraryLayout.X, -LibraryLayout.FOOTING, LibraryLayout.Z0), origin, rotation),
			BuiltPiece.place(new BlockPos(LibraryLayout.X, LibraryLayout.TOP, LibraryLayout.Z1), origin, rotation));
	}

	/** Its origin in this chunk, or null if the ground won't do. {@code floor} and {@code surface} give the top solid block and the top of any water. */
	@Nullable
	static BlockPos site(Structure.Context c, BlockRotation rotation, IntBinaryOperator floor, IntBinaryOperator surface) {
		int x = c.chunkPos().getCenterX(), z = c.chunkPos().getCenterZ();
		BlockPos step = BuiltPiece.place(new BlockPos(0, 0, LibraryLayout.Z0), new BlockPos(x, 0, z), rotation);
		int level = floor.applyAsInt(step.getX(), step.getZ());
		// the biome before the other columns, which are slow: the finder looks at a lot of places that aren't Birch Forests
		var biome = c.biomeSource().getBiome(BiomeCoords.fromBlock(x), BiomeCoords.fromBlock(level), BiomeCoords.fromBlock(z), c.noiseConfig().getMultiNoiseSampler());
		if (!c.biomePredicate().test(biome) || level != surface.applyAsInt(step.getX(), step.getZ())) return null;
		for (int[] corner : new int[][]{{-LibraryLayout.X, LibraryLayout.Z0}, {LibraryLayout.X, LibraryLayout.Z0}, {-LibraryLayout.X, LibraryLayout.Z1}, {LibraryLayout.X, LibraryLayout.Z1}}) {
			BlockPos at = BuiltPiece.place(new BlockPos(corner[0], 0, corner[1]), new BlockPos(x, 0, z), rotation);
			int y = floor.applyAsInt(at.getX(), at.getZ());
			if (Math.abs(y - level) > MAX_SLOPE || y != surface.applyAsInt(at.getX(), at.getZ())) return null;
		}
		return new BlockPos(x, level, z);
	}

	static void build(StructureWorldAccess world, BlockBox clip, BlockPos origin, BlockRotation rotation, long seed) {
		LibraryLayout.Plan plan = LibraryLayout.plan(seed);
		for (int x = -LibraryLayout.X; x <= LibraryLayout.X; x++) for (int z = LibraryLayout.Z0; z <= LibraryLayout.Z1; z++) {
			BlockPos ground = BuiltPiece.place(new BlockPos(x, 0, z), origin, rotation);
			if (!clip.contains(ground.withY(clip.getMinY()))) continue;
			if (LibraryLayout.covers(x, z)) {
				for (BlockPos p = ground.down(); p.getY() >= origin.getY() - LibraryLayout.FOOTING; p = p.down())
					if (!world.getBlockState(p).isOpaqueFullCube()) set(world, clip, p, Blocks.COBBLESTONE.getDefaultState());
			} else if (world.getBlockState(ground).isOf(Blocks.DIRT)) set(world, clip, ground, Blocks.GRASS_BLOCK.getDefaultState()); // where a slope was cut away
		}
		plan.blocks().forEach((local, state) -> {
			BlockPos at = BuiltPiece.place(local, origin, rotation);
			if (!clip.contains(at)) return;
			set(world, clip, at, state.rotate(rotation));
			if (plan.poems() && local.equals(LibraryLayout.DESK) && world.getBlockEntity(at) instanceof LecternBlockEntity lectern) lectern.setBook(LibraryPoems.book());
			List<LibraryLayout.Book> books = plan.shelves().get(local);
			if (books != null && world.getBlockEntity(at) instanceof ChiseledBookshelfBlockEntity shelf) fill(shelf, books, new Xoroshiro128PlusPlusRandom(seed ^ local.asLong()), world.getRegistryManager());
		});
	}

	/** Through its saved form: the shelf's own setter needs a world, which it hasn't got while the world is being made. */
	private static void fill(ChiseledBookshelfBlockEntity shelf, List<LibraryLayout.Book> books, Random random, DynamicRegistryManager registries) {
		DefaultedList<ItemStack> stacks = DefaultedList.ofSize(LibraryLayout.SLOTS, ItemStack.EMPTY);
		for (int i = 0; i < stacks.size(); i++) stacks.set(i, switch (books.get(i)) {
			case NONE -> ItemStack.EMPTY;
			case PLAIN -> new ItemStack(Items.BOOK);
			case GUIDE -> new ItemStack(ModItems.GUIDE_TO_HIDE_TANNING);
			case ENCHANTED -> EnchantmentHelper.enchant(random, new ItemStack(Items.BOOK), random.nextBetween(Rf.LIBRARY_ENCHANT_MIN, Rf.LIBRARY_ENCHANT_MAX), registries,
				registries.getOrThrow(RegistryKeys.ENCHANTMENT).getOptional(EnchantmentTags.ON_RANDOM_LOOT));
		});
		NbtCompound nbt = Inventories.writeNbt(new NbtCompound(), stacks, registries);
		nbt.putInt("last_interacted_slot", -1);
		shelf.read(nbt, registries);
	}

	private static void set(StructureWorldAccess world, BlockBox clip, BlockPos pos, BlockState state) {
		if (clip.contains(pos)) world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	private QuietLibrary() {}
}
