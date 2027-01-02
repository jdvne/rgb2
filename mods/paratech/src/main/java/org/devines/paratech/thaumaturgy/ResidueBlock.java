package org.devines.paratech.thaumaturgy;

import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidFillable;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.FluidState;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldAccess;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A cloud hanging in the air where a thaumic blast has been. Nothing collides with it, and light passes; but nothing gets rid of it, and no block or water takes its place. Once the
 * orange mote in the middle is gone ({@link Motes}), the clouds fade one by one. The glitched kind hurts any mob or player that touches it, the thaumic kind gives them one potion effect or another.
 */
public class ResidueBlock extends Block implements FluidFillable {
	private static final RegistryKey<DamageType> GLITCHED = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id("glitched"));
	/** The age at which it can give this creature an effect again. Not saved. */
	private static final AttachmentType<Integer> AGAIN = AttachmentRegistry.create(Paratech.id("thaumic_again"));

	private final boolean glitched;

	public ResidueBlock(Settings settings, boolean glitched) {
		super(settings);
		this.glitched = glitched;
	}

	/** Every effect some potion of vanilla's has. Other mods' brews may not be meant for anyone to drink. */
	public static List<RegistryEntry<StatusEffect>> effects() {
		return Registries.POTION.stream().flatMap(p -> p.getEffects().stream()).map(StatusEffectInstance::getEffectType).filter(e -> e.matches(k -> k.getValue().getNamespace().equals(Identifier.DEFAULT_NAMESPACE))).distinct().toList();
	}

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
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (random.nextInt(Tuning.RESIDUE_FADE) == 0 && !Motes.near(world, pos)) fade(world, pos);
	}

	/** Its neighbors hear nothing, as when it came: water around it stays where it is. */
	public static void fade(ServerWorld world, BlockPos pos) { world.setBlockState(pos, Blocks.AIR.getDefaultState(), NOTIFY_LISTENERS | FORCE_STATE); }

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(6) > 0) return;
		double x = pos.getX() + random.nextDouble(), y = pos.getY() + random.nextDouble(), z = pos.getZ() + random.nextDouble();
		if (glitched) world.addParticle(new DustParticleEffect(random.nextBoolean() ? 0xFF3FA4 : 0x3FD0F0, 0.7f), x, y, z, 0, 0, 0);
		else world.addParticle(ParticleTypes.WITCH, x, y, z, 0, 0.05, 0);
	}

	@Override protected MapCodec<? extends Block> getCodec() { return createCodec(s -> new ResidueBlock(s, glitched)); }
	@Override public boolean canFillWithFluid(@Nullable PlayerEntity player, BlockView world, BlockPos pos, BlockState state, Fluid fluid) { return false; }
	@Override public boolean tryFillWithFluid(WorldAccess world, BlockPos pos, BlockState state, FluidState fluid) { return false; }
	@Override protected boolean canBucketPlace(BlockState state, Fluid fluid) { return false; }
	@Override protected boolean isTransparent(BlockState state) { return true; }
	/** Clouds of a kind run together. */
	@Override protected boolean isSideInvisible(BlockState state, BlockState beside, Direction side) { return beside.isOf(this) || super.isSideInvisible(state, beside, side); }
}
