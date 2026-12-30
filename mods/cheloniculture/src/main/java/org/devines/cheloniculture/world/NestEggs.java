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
import org.devines.cheloniculture.automation.NurseryRealm;
import org.devines.cheloniculture.block.IncubatorClutch;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Turtle eggs dug out of wild nests and ruins. The item is the vanilla turtle egg with a {@link ModComponents#PARENTS}
 * component: placed on sand it becomes an egg block with those parents recorded as its clutch, and put in an incubator
 * it hatches as a real clutch (not as plain eggs). The parents stay a mystery ("Parents: ???") until the eggs hatch.
 * <p>
 * Each pool weighs every reachable overworld type by how deep it sits in the breeding tree ({@link TurtleTypes#generation}):
 * {@code decay^generation}, plus a flat bonus for the pool's own favorites, never past the pool's deepest generation
 * (only its favorites may go deeper, up to {@link #MAX_GENERATION}). Nether and End types come only from the two pools of their own
 * dimension's nests, which hold nothing else. The mother is rolled
 * from the pool; half the time the father is a partner she has a real cross with (so the clutch can hatch something new),
 * otherwise he is rolled on his own.
 */
public final class NestEggs {
	/** No wild egg of the Overworld ever has a parent deeper in the tree than this (ore, for the gravel nest's stone line; never the top tiers). */
	public static final int MAX_GENERATION = 7;
	/** Chance the father is picked to make a real cross with the mother. */
	public static final double CROSS_CHANCE = 0.5;

	public enum Pool implements StringIdentifiable {
		/** Beach nests (and tide gate ruins): mostly green and the three colors, now and then a blend, a shell or a third-tier type. */
		NEST(0, 4, 0.45, Map.of()),
		/** Lab stock: no plain greens, a step deeper into the tree (moss, gravel, ice, mounts, mobs, large and small at most). */
		LAB(1, 5, 0.6, Map.of()),
		/** Gravel nests on stony shores: the stone line (hard, industrial, dirt, gravel, stone, ore) on top of the usual. */
		GRAVEL(0, 4, 0.5, Map.of(TurtleTypes.HARD, 1.0, TurtleTypes.INDUSTRIAL, 0.8, TurtleTypes.DIRT, 0.6,
			TurtleTypes.GRAVEL, 1.2, TurtleTypes.STONE, 0.6, TurtleTypes.ORE, 0.25)),
		/**
		 * Soul sand valley nests: Nether types only, mostly fire and the soul sand, netherrack and Nether wood around them. Capped before
		 * quartz, crying and ancient debris, and before resourceful, one cross from the top of the tree.
		 */
		SOUL(NurseryRealm.NETHER, 10, 0.6, Map.of(TurtleTypes.SOUL_SAND, 0.5, TurtleTypes.NETHERRACK, 0.2, TurtleTypes.NETHER_WOOD, 0.2), List.of()),
		/** Nests under the outer End islands: End types only. Not ancient, one cross from the top of the tree. */
		END(NurseryRealm.END, 12, 0.6, Map.of(TurtleTypes.END_STONE, 0.4), List.of(TurtleTypes.ANCIENT));

		public static final Codec<Pool> CODEC = StringIdentifiable.createCodec(Pool::values);
		final int minGeneration, maxGeneration;
		final double decay;
		final Map<TurtleType, Double> bonus;
		/** The dimension its types come from. Outside the Overworld the odds count from its shallowest type, as all of them sit deep in the tree. */
		public final NurseryRealm home;
		private final List<TurtleType> never;
		private List<Map.Entry<TurtleType, Double>> weights; // built on first use, once every type is registered

		Pool(int minGeneration, int maxGeneration, double decay, Map<TurtleType, Double> bonus) {
			this.minGeneration = minGeneration;
			this.maxGeneration = maxGeneration;
			this.decay = decay;
			this.bonus = bonus;
			this.home = NurseryRealm.OVERWORLD;
			this.never = List.of();
		}

		Pool(NurseryRealm home, int maxGeneration, double decay, Map<TurtleType, Double> bonus, List<TurtleType> never) {
			this.minGeneration = 0;
			this.maxGeneration = maxGeneration;
			this.decay = decay;
			this.bonus = bonus;
			this.home = home;
			this.never = never;
		}

		/** No parent from this pool is deeper in the tree than this. */
		public int deepest() { return home == NurseryRealm.OVERWORLD ? MAX_GENERATION : maxGeneration; }

		/** Every type this pool can roll, with its weight. */
		public synchronized List<Map.Entry<TurtleType, Double>> weights() {
			if (weights == null) {
				List<Map.Entry<TurtleType, Double>> w = new java.util.ArrayList<>();
				int from = home == NurseryRealm.OVERWORLD ? 0
					: TurtleTypes.all().stream().filter(t -> wildEligible(t, home)).mapToInt(TurtleTypes::generation).min().orElse(0);
				for (TurtleType t : TurtleTypes.all()) {
					int gen = TurtleTypes.generation(t);
					int cap = bonus.containsKey(t) ? deepest() : maxGeneration;
					if (!wildEligible(t, home) || never.contains(t) || gen < minGeneration || gen > cap) continue;
					w.add(Map.entry(t, Math.pow(decay, gen - from) + bonus.getOrDefault(t, 0.0)));
				}
				weights = List.copyOf(w);
			}
			return weights;
		}

		public List<TurtleType> types() { return weights().stream().map(Map.Entry::getKey).toList(); }

		/** Each type's chance to be the mother (for balancing: logged by the selftest). */
		public Map<TurtleType, Double> odds() {
			double total = weights().stream().mapToDouble(Map.Entry::getValue).sum();
			Map<TurtleType, Double> out = new java.util.LinkedHashMap<>();
			for (var e : weights()) out.put(e.getKey(), e.getValue() / total);
			return out;
		}

		TurtleType roll(Random random) { return pick(weights(), random); }

		/** A father for this mother: half the time one she has a cross with (if the pool has one), else any. */
		TurtleType partner(TurtleType mother, Random random) {
			if (random.nextDouble() < CROSS_CHANCE) {
				List<Map.Entry<TurtleType, Double>> crossing = weights().stream()
					.filter(e -> TurtleTypes.CROSSES.stream().anyMatch(c -> (c.a() == mother && c.b() == e.getKey()) || (c.b() == mother && c.a() == e.getKey())))
					.toList();
				if (!crossing.isEmpty()) return pick(crossing, random);
			}
			return roll(random);
		}

		@Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
	}

	/** Reachable by breeding, and of this dimension: Nether and End types are only ever dug up there. */
	public static boolean wildEligible(TurtleType t, NurseryRealm home) {
		return (t == TurtleTypes.GREEN || TurtleTypes.generation(t) > 0) && NurseryRealm.home(t) == home;
	}

	private static TurtleType pick(List<Map.Entry<TurtleType, Double>> weights, Random random) {
		double n = random.nextDouble() * weights.stream().mapToDouble(Map.Entry::getValue).sum();
		for (Map.Entry<TurtleType, Double> e : weights) if ((n -= e.getValue()) < 0) return e.getKey();
		return weights.isEmpty() ? TurtleTypes.GREEN : weights.getLast().getKey();
	}

	/** Two wild parents from the pool, each with random genes ({@link Genetics#wildNest}). */
	public static Clutch.Parents roll(Pool pool, Random random) {
		TurtleType mother = pool.roll(random), father = pool.partner(mother, random);
		return new Clutch.Parents(Genetics.wildNest(mother, random), Genetics.wildNest(father, random));
	}

	/** Wild eggs (nest, ruin): the parents are kept secret. */
	public static ItemStack egg(Clutch.Parents parents, int count) {
		ItemStack stack = bredEgg(parents, count);
		stack.set(ModComponents.WILD, true);
		return stack;
	}

	/** The eggs of a clutch that leaves a broken machine or tube: its parents and tank potion go with them. */
	public static ItemStack of(IncubatorClutch c) {
		if (c.plain()) return new ItemStack(Items.TURTLE_EGG, c.eggs());
		var parents = new Clutch.Parents(c.mother(), c.father(), c.inheritance());
		return c.mystery() ? egg(parents, c.eggs()) : bredEgg(parents, c.eggs());
	}

	/** Eggs of known parents (an egg block of a bred clutch picked up with silk touch). */
	public static ItemStack bredEgg(Clutch.Parents parents, int count) {
		ItemStack stack = new ItemStack(Items.TURTLE_EGG, count);
		stack.set(ModComponents.PARENTS, parents);
		return stack;
	}

	/** A wild egg: its parents show as "???". */
	public static boolean isWild(ItemStack stack) { return Boolean.TRUE.equals(stack.get(ModComponents.WILD)); }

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
			if (stack.isOf(Items.TURTLE_EGG)) {
				stack.set(ModComponents.PARENTS, roll(pool, context.getRandom()));
				stack.set(ModComponents.WILD, true);
			}
			return stack;
		}

		@Override
		public LootFunctionType<LootFunction> getType() { return TYPE; }
	}

	/**
	 * Loot function {@code cheloniculture:egg_clutch}, on the turtle egg block's silk touch drop: the egg item keeps the
	 * clutch recorded at that block (parents, and whether they are a mystery), so eggs of different parents never stack.
	 */
	public static final class ClutchFunction extends ConditionalLootFunction {
		public static final MapCodec<ClutchFunction> CODEC = RecordCodecBuilder.mapCodec(i -> addConditionsField(i).apply(i, ClutchFunction::new));
		public static final LootFunctionType<ClutchFunction> TYPE = new LootFunctionType<>(CODEC);

		ClutchFunction(List<LootCondition> conditions) { super(conditions); }

		@Override
		protected ItemStack process(ItemStack stack, LootContext context) {
			var origin = context.get(net.minecraft.loot.context.LootContextParameters.ORIGIN);
			if (!stack.isOf(Items.TURTLE_EGG) || origin == null) return stack;
			Clutch c = org.devines.cheloniculture.TurtleHooks.findClutch(context.getWorld(), net.minecraft.util.math.BlockPos.ofFloored(origin));
			if (c == null) return stack;
			stack.set(ModComponents.PARENTS, c.parents());
			if (c.mystery()) stack.set(ModComponents.WILD, true);
			return stack;
		}

		@Override
		public LootFunctionType<ClutchFunction> getType() { return TYPE; }
	}

	private NestEggs() {}
}
