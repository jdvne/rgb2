package org.devines.eateverything;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.passive.SquidEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** /eateverything (op only): {@code pen} builds squid and parrots to test on; {@code selftest} is what {@code ./dev smoke} runs. */
public final class EatCommand {
	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal(EatEverything.MOD_ID).requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.literal("pen").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				pen(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing(), player);
				c.getSource().sendFeedback(() -> Text.translatable("command.eateverything.pen"), false);
				return 1;
			}))
			.then(CommandManager.literal("selftest").executes(c -> selftest(c.getSource()))));
	}

	/** A squid pool on the left, parrots on fences on the right, a smoker and a campfire; {@code f} forward, {@code r} right. */
	static void pen(ServerWorld world, BlockPos origin, Direction forward, @Nullable ServerPlayerEntity player) {
		Direction right = forward.rotateYClockwise();
		record At(ServerWorld world, BlockPos origin, Direction forward, Direction right) {
			BlockPos at(int f, int r, int u) { return origin.offset(forward, f).offset(right, r).up(u); }
			void set(int f, int r, int u, BlockState s) {
				if (s.contains(Properties.HORIZONTAL_FACING)) s = s.with(Properties.HORIZONTAL_FACING, forward.getOpposite());
				world.setBlockState(at(f, r, u), s, Block.NOTIFY_ALL);
			}
		}
		At a = new At(world, origin, forward, right);
		for (int f = 1; f <= 9; f++) for (int r = -4; r <= 4; r++) {
			a.set(f, r, -1, Blocks.SMOOTH_STONE.getDefaultState());
			for (int u = 0; u < 4; u++) a.set(f, r, u, Blocks.AIR.getDefaultState());
		}
		for (int f = 3; f <= 7; f++) for (int r = -3; r <= 0; r++) { a.set(f, r, -2, Blocks.SMOOTH_STONE.getDefaultState()); a.set(f, r, -1, Blocks.WATER.getDefaultState()); }
		for (int k = 0; k < 3; k++) EntityType.SQUID.spawn(world, a.at(4 + k, -2, -1), SpawnReason.COMMAND);
		for (int k = 0; k < 3; k++) {
			a.set(3 + k * 2, 3, 0, Blocks.OAK_FENCE.getDefaultState());
			ParrotEntity parrot = EntityType.PARROT.spawn(world, a.at(3 + k * 2, 3, 1), SpawnReason.COMMAND);
			if (parrot != null) parrot.setPersistent();
		}
		a.set(2, 2, 0, Blocks.SMOKER.getDefaultState());
		a.set(2, 3, 0, Blocks.CAMPFIRE.getDefaultState());
		if (player != null) for (ItemStack s : List.of(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.COAL, 8))) player.getInventory().offerOrDrop(s);
	}

	private static int selftest(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		ServerWorld world = src.getServer().getOverworld();
		// right over spawn, so the mobs are in entity-ticking chunks; a little west of where devinemod's self test builds
		BlockPos origin = new BlockPos(world.getSpawnPos().getX() - 20, 280, world.getSpawnPos().getZ());
		Box box = new Box(origin).expand(14, 8, 14);
		try {
			check.accept(ModFoods.CALAMARI.getComponents().get(DataComponentTypes.FOOD).nutrition() == 5, "calamari fills 5");
			check.accept(ModFoods.COOKED_PARROT.getComponents().get(DataComponentTypes.FOOD).nutrition() == 6, "cooked parrot fills 6");
			check.accept(ModFoods.RAW_PARROT.getComponents().get(DataComponentTypes.CONSUMABLE).onConsumeEffects().size() == 1, "raw parrot may give Hunger");
			for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING)) {
				check.accept(cook(world, type, ModFoods.RAW_SQUID).isOf(ModFoods.CALAMARI), "raw squid cooks into calamari (" + type + ")");
				check.accept(cook(world, type, ModFoods.RAW_PARROT).isOf(ModFoods.COOKED_PARROT), "raw parrot cooks (" + type + ")");
			}
			pen(world, origin, Direction.SOUTH, null);
			List<SquidEntity> squid = world.getEntitiesByType(EntityType.SQUID, box, x -> true);
			List<ParrotEntity> parrots = world.getEntitiesByType(EntityType.PARROT, box, x -> true);
			check.accept(squid.size() == 3 && parrots.size() == 3, "pen has 3 squid and 3 parrots, got " + squid.size() + "/" + parrots.size());
			if (!squid.isEmpty()) { BlockPos at = squid.getFirst().getBlockPos(); squid.getFirst().kill(world);
				int n = drops(world, at, ModFoods.RAW_SQUID); check.accept(n >= 1 && n <= 3, "a squid drops 1 to 3 raw squid, got " + n); }
			if (!parrots.isEmpty()) { BlockPos at = parrots.getFirst().getBlockPos(); parrots.getFirst().kill(world);
				check.accept(drops(world, at, ModFoods.RAW_PARROT) == 1, "a parrot drops one raw parrot"); }
		} finally {
			for (Entity e : world.getOtherEntities(null, box)) e.discard();
			for (BlockPos p : BlockPos.iterate(origin.add(-12, -3, -12), origin.add(12, 5, 12))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		String result = failures.isEmpty() ? "EAT_SELFTEST PASS (" + checks[0] + " checks)" : "EAT_SELFTEST FAIL: " + String.join("; ", failures);
		EatEverything.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	private static ItemStack cook(ServerWorld world, RecipeType<? extends net.minecraft.recipe.AbstractCookingRecipe> type, Item raw) {
		SingleStackRecipeInput in = new SingleStackRecipeInput(new ItemStack(raw));
		return world.getRecipeManager().getFirstMatch(type, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private static int drops(ServerWorld world, BlockPos at, Item item) {
		return world.getEntitiesByType(EntityType.ITEM, new Box(at).expand(3), e -> e.getStack().isOf(item)).stream().mapToInt(e -> e.getStack().getCount()).sum();
	}

	private EatCommand() {}
}
