package org.devines.cheloniculture.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.condition.LootCondition;
import net.minecraft.loot.context.LootContext;
import net.minecraft.loot.function.ConditionalLootFunction;
import net.minecraft.loot.function.LootFunctionType;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.random.Random;
import org.devines.cheloniculture.Clutch;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Turtle eggs dug out of wild nests and ruins. The item is the vanilla turtle egg with a {@link ModComponents#PARENTS}
 * component: placed on sand it becomes an egg block with those parents recorded as its clutch, and put in an incubator
 * it hatches as a real clutch (not as plain eggs). Each pool is weighted towards the early tree.
 */
public final class NestEggs {
	public enum Pool implements StringIdentifiable {
		/** Beach nests: mostly green and the three colors, now and then a blend or a shell family. */
		NEST(Map.ofEntries(
			Map.entry(TurtleTypes.GREEN, 30), Map.entry(TurtleTypes.RED, 14), Map.entry(TurtleTypes.YELLOW, 14), Map.entry(TurtleTypes.BLUE, 14),
			Map.entry(TurtleTypes.PURPLE, 4), Map.entry(TurtleTypes.ORANGE, 4), Map.entry(TurtleTypes.DARK_GREEN, 4),
			Map.entry(TurtleTypes.SOFT, 2), Map.entry(TurtleTypes.BRITTLE, 2), Map.entry(TurtleTypes.HARD, 2))),
		/** Lab stock: the colors and families, with a chance of the next tier. */
		LAB(Map.ofEntries(
			Map.entry(TurtleTypes.RED, 8), Map.entry(TurtleTypes.YELLOW, 8), Map.entry(TurtleTypes.BLUE, 8),
			Map.entry(TurtleTypes.PURPLE, 5), Map.entry(TurtleTypes.ORANGE, 5), Map.entry(TurtleTypes.DARK_GREEN, 5),
			Map.entry(TurtleTypes.BLACK, 3), Map.entry(TurtleTypes.WHITE, 3),
			Map.entry(TurtleTypes.SOFT, 6), Map.entry(TurtleTypes.BRITTLE, 6), Map.entry(TurtleTypes.HARD, 6),
			Map.entry(TurtleTypes.NATURE, 3), Map.entry(TurtleTypes.MAGIC, 3), Map.entry(TurtleTypes.INDUSTRIAL, 3),
			Map.entry(TurtleTypes.SAND, 2), Map.entry(TurtleTypes.WATER, 1)));

		public static final Codec<Pool> CODEC = StringIdentifiable.createCodec(Pool::values);
		final List<Map.Entry<TurtleType, Integer>> weights;
		final int total;

		Pool(Map<TurtleType, Integer> weights) {
			this.weights = List.copyOf(weights.entrySet());
			this.total = weights.values().stream().mapToInt(Integer::intValue).sum();
		}

		public List<TurtleType> types() { return weights.stream().map(Map.Entry::getKey).toList(); }

		TurtleType roll(Random random) {
			int n = random.nextInt(total);
			for (Map.Entry<TurtleType, Integer> e : weights) if ((n -= e.getValue()) < 0) return e.getKey();
			return TurtleTypes.GREEN;
		}

		@Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
	}

	/** Two wild parents drawn from the pool (each on its own, so a nest can be a cross). */
	public static Clutch.Parents roll(Pool pool, Random random) {
		return new Clutch.Parents(Genetics.wild(pool.roll(random), random), Genetics.wild(pool.roll(random), random));
	}

	public static ItemStack egg(Clutch.Parents parents, int count) {
		ItemStack stack = new ItemStack(Items.TURTLE_EGG, count);
		stack.set(ModComponents.PARENTS, parents);
		return stack;
	}

	@Nullable
	public static Clutch.Parents parentsOf(ItemStack stack) {
		return stack.isOf(Items.TURTLE_EGG) ? stack.get(ModComponents.PARENTS) : null;
	}

	/** Loot function {@code cheloniculture:nest_parents}: gives turtle eggs a random pair of parents from a pool. */
	public static final class LootFunction extends ConditionalLootFunction {
		public static final MapCodec<LootFunction> CODEC = RecordCodecBuilder.mapCodec(i -> addConditionsField(i)
			.and(Pool.CODEC.optionalFieldOf("pool", Pool.NEST).forGetter(f -> f.pool))
			.apply(i, LootFunction::new));
		public static final LootFunctionType<LootFunction> TYPE = new LootFunctionType<>(CODEC);

		private final Pool pool;

		LootFunction(List<LootCondition> conditions, Pool pool) {
			super(conditions);
			this.pool = pool;
		}

		@Override
		protected ItemStack process(ItemStack stack, LootContext context) {
			if (stack.isOf(Items.TURTLE_EGG)) stack.set(ModComponents.PARENTS, roll(pool, context.getRandom()));
			return stack;
		}

		@Override
		public LootFunctionType<LootFunction> getType() { return TYPE; }
	}

	private NestEggs() {}
}
