package org.devines.paratech.thaumaturgy;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.tick.ScheduledTickView;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;

import java.util.List;

/** A film on the ground where a thaumic blast has been, for good until someone scrapes it off. The glitched kind hurts any mob or player that touches it, the thaumic kind gives them one potion effect or another. */
public class ResidueBlock extends Block {
	private static final VoxelShape SHAPE = createCuboidShape(0, 0, 0, 16, 1, 16);
	private static final RegistryKey<DamageType> GLITCHED = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id("glitched"));
	/** The age at which it can give this creature an effect again. Not saved. */
	private static final AttachmentType<Integer> AGAIN = AttachmentRegistry.create(Paratech.id("thaumic_again"));

	private final boolean glitched;

	public ResidueBlock(Settings settings, boolean glitched) {
		super(settings);
		this.glitched = glitched;
	}

	/** Every effect some potion has. */
	public static List<RegistryEntry<StatusEffect>> effects() { return Registries.POTION.stream().flatMap(p -> p.getEffects().stream()).map(StatusEffectInstance::getEffectType).distinct().toList(); }

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		if (world instanceof ServerWorld w && (entity instanceof MobEntity || entity instanceof PlayerEntity)) touch(w, (LivingEntity) entity);
	}

	private void touch(ServerWorld world, LivingEntity entity) {
		// the pause between two hits is the game's own
		if (glitched) { entity.damage(world, world.getDamageSources().create(GLITCHED), Tuning.GLITCHED_DAMAGE); return; }
		if (!entity.isAlive() || entity.age < entity.getAttachedOrElse(AGAIN, Integer.MIN_VALUE)) return;
		entity.setAttached(AGAIN, entity.age + Tuning.THAUMIC_INTERVAL);
		List<RegistryEntry<StatusEffect>> all = effects();
		RegistryEntry<StatusEffect> effect = all.get(world.getRandom().nextInt(all.size()));
		if (effect.value().isInstant()) effect.value().applyInstantEffect(world, null, null, entity, 0, 1);
		else entity.addStatusEffect(new StatusEffectInstance(effect, Tuning.THAUMIC_TICKS));
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(4) > 0) return;
		double x = pos.getX() + random.nextDouble(), y = pos.getY() + 0.1, z = pos.getZ() + random.nextDouble();
		if (glitched) world.addParticle(new DustParticleEffect(random.nextBoolean() ? 0xFF3FA4 : 0x3FD0F0, 0.7f), x, y, z, 0, 0, 0);
		else world.addParticle(ParticleTypes.WITCH, x, y, z, 0, 0.05, 0);
	}

	@Override protected MapCodec<? extends Block> getCodec() { return createCodec(s -> new ResidueBlock(s, glitched)); }
	@Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) { return SHAPE; }
	/** Only what is right down on it touches it. */
	@Override protected VoxelShape getInsideCollisionShape(BlockState state, World world, BlockPos pos) { return SHAPE; }
	@Override protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) { return world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP); }

	@Override
	protected BlockState getStateForNeighborUpdate(BlockState state, WorldView world, ScheduledTickView tickView, BlockPos pos, Direction side, BlockPos neighborPos, BlockState neighborState, Random random) {
		return side == Direction.DOWN && !state.canPlaceAt(world, pos) ? Blocks.AIR.getDefaultState() : super.getStateForNeighborUpdate(state, world, tickView, pos, side, neighborPos, neighborState, random);
	}
}
