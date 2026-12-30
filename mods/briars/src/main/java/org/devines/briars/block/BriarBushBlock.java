package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Fertilizable;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.event.GameEvent;
import org.devines.briars.Briar;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;
import org.devines.packcore.PackCore;

/**
 * A briar: grows like a sweet berry bush (four stages, berries from stage 2), but it is all downside. Walking through a
 * grown one slows you more and hurts more than a berry bush; picking berries pricks you, and so
 * does breaking it with anything but shears, an axe or a sword. The berries are worth nothing (see BriarBerryItem).
 */
public class BriarBushBlock extends PlantBlock implements Fertilizable {
	public static final MapCodec<BriarBushBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Briar.CODEC.fieldOf("briar").forGetter(b -> b.briar), createSettingsCodec()).apply(i, BriarBushBlock::new));
	public static final int MAX_AGE = 3;
	public static final IntProperty AGE = Properties.AGE_3;
	private static final VoxelShape SMALL = Block.createCuboidShape(3, 0, 3, 13, 8, 13);
	private static final VoxelShape LARGE = Block.createCuboidShape(1, 0, 1, 15, 16, 15);

	public final Briar briar;

	public BriarBushBlock(Briar briar, Settings settings) {
		super(settings);
		this.briar = briar;
		setDefaultState(getStateManager().getDefaultState().with(AGE, 0));
	}

	@Override
	protected MapCodec<BriarBushBlock> getCodec() { return CODEC; }

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(AGE); }

	@Override
	protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) {
		return super.canPlantOnTop(floor, world, pos) || briar.desert && (floor.isIn(BlockTags.SAND) || floor.isIn(BlockTags.TERRACOTTA));
	}

	@Override
	protected ItemStack getPickStack(WorldView world, BlockPos pos, BlockState state, boolean includeData) {
		return new ItemStack(ModBlocks.berry(briar));
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return state.get(AGE) == 0 ? SMALL : LARGE;
	}

	@Override
	protected boolean hasRandomTicks(BlockState state) { return state.get(AGE) < MAX_AGE; }

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		int age = state.get(AGE);
		if (age < MAX_AGE && random.nextInt(Thorns.GROW_CHANCE) == 0 && world.getBaseLightLevel(pos.up(), 0) >= 9) {
			BlockState grown = state.with(AGE, age + 1);
			world.setBlockState(pos, grown, Block.NOTIFY_LISTENERS);
			world.emitGameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Emitter.of(grown));
		}
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		scratch(state, world, entity, Thorns.SLOW_XZ, Thorns.SLOW_Y, state.get(AGE) > 0 ? Thorns.WALK_DAMAGE : 0);
	}

	/** Foxes and bees go through thorns unharmed, as with sweet berry bushes: they are the ones that don't keep out of them. */
	public static boolean spares(Entity entity) { return entity.getType() == EntityType.FOX || entity.getType() == EntityType.BEE; }

	/** Slows a living thing inside a thorny plant, and hurts it each tick it moves (no damage if {@code damage} is 0). */
	public static void scratch(BlockState state, World world, Entity entity, double slowXz, double slowY, float damage) {
		if (!(entity instanceof LivingEntity) || spares(entity)) return;
		entity.slowMovement(state, new Vec3d(slowXz, slowY, slowXz));
		hurtMoving(world, entity, damage);
	}

	/** The scratching alone, without the slowing (which would also break a fall). */
	public static void hurtMoving(World world, Entity entity, float damage) {
		if (!(entity instanceof LivingEntity) || spares(entity)) return;
		if (world instanceof ServerWorld server && damage > 0) {
			Vec3d moved = entity.isControlledByPlayer() ? entity.getMovement() : entity.getLastRenderPos().subtract(entity.getPos());
			if (Math.abs(moved.x) >= 0.003 || Math.abs(moved.z) >= 0.003) {
				if (entity.damage(server, server.getDamageSources().create(Briars.BRIAR), damage) && entity instanceof PlayerEntity)
					PackCore.signal("briars:walked_through");
			}
		}
	}

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		return state.get(AGE) < MAX_AGE && stack.isOf(Items.BONE_MEAL) ? ActionResult.PASS : super.onUseWithItem(stack, state, world, pos, player, hand, hit);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		int age = state.get(AGE);
		if (age < 2) return super.onUse(state, world, pos, player, hit);
		if (world instanceof ServerWorld server) pick(server, pos, state, player);
		return ActionResult.SUCCESS;
	}

	/** Drops 1-2 berries (one more when fully grown), cuts the bush back to stage 1 and pricks whoever picked. */
	public static void pick(ServerWorld world, BlockPos pos, BlockState state, PlayerEntity player) {
		BriarBushBlock bush = (BriarBushBlock) state.getBlock();
		int n = 1 + world.random.nextInt(2) + (state.get(AGE) == MAX_AGE ? 1 : 0);
		dropStack(world, pos, new ItemStack(ModBlocks.berry(bush.briar), n));
		world.playSound(null, pos, SoundEvents.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, SoundCategory.BLOCKS, 1f, 0.8f + world.random.nextFloat() * 0.4f);
		BlockState picked = state.with(AGE, 1);
		world.setBlockState(pos, picked, Block.NOTIFY_LISTENERS);
		world.emitGameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Emitter.of(player, picked));
		if (player != null) {
			prick(world, player);
			PackCore.signal("briars:picked");
		}
	}

	@Override
	public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		prickBareHands(world, player);
		return super.onBreak(world, pos, state, player);
	}

	/** Breaking anything thorny pricks you, unless you use a tool for it. */
	public static void prickBareHands(World world, PlayerEntity player) {
		if (!(world instanceof ServerWorld server) || isSafeTool(player.getMainHandStack())) return;
		prick(server, player);
		PackCore.signal("briars:bare_handed");
	}

	/** Shears, axes and swords clear briars without getting pricked. */
	public static boolean isSafeTool(ItemStack stack) {
		return stack.isOf(Items.SHEARS) || stack.isIn(ItemTags.AXES) || stack.isIn(ItemTags.SWORDS);
	}

	public static void prick(ServerWorld world, LivingEntity who) {
		who.damage(world, world.getDamageSources().create(Briars.BRIAR), Thorns.PRICK_DAMAGE);
	}

	@Override
	public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) { return state.get(AGE) < MAX_AGE; }

	@Override
	public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) { return true; }

	@Override
	public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
		world.setBlockState(pos, state.with(AGE, Math.min(MAX_AGE, state.get(AGE) + 1)), Block.NOTIFY_LISTENERS);
	}
}
