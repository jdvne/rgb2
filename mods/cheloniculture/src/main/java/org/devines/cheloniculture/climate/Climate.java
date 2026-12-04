package org.devines.cheloniculture.climate;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DyeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.text.Text;
import net.minecraft.util.DyeColor;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.genetics.Genome;
import org.jetbrains.annotations.Nullable;

/**
 * The climate tier shared by the incubator and nursery. A climate machine holds a recorded biome sample and a dye;
 * neither is consumed. They only change the machine: the world's real biome is never touched.
 */
public final class Climate {
	public static final BooleanProperty CLIMATE = BooleanProperty.of("climate");
	/** Interior light color: 0 warm white, otherwise 1 + dye id. */
	public static final IntProperty LIGHT = IntProperty.of("light", 0, 16);
	public static final EnumProperty<ClimateFamily> SUBSTRATE = EnumProperty.of("substrate", ClimateFamily.class);
	public static final int WARM_WHITE = 0xFFE2B0, LUMINANCE = 10;

	/**
	 * The fluid a climate machine holds for a climate: lava for the Nether (water would boil away), water everywhere else.
	 * Shared with the nursery's look so what you see is what the turtles get.
	 */
	public static Habitat.Medium fluidOf(ClimateFamily family) { return family == ClimateFamily.NETHER ? Habitat.Medium.LAVA : Habitat.Medium.WATER; }

	/**
	 * THE hook for machine rules: may this baby grow here? Both its fluid needs (see {@link Habitat#canLiveWith}) and, later,
	 * any biome rules. False pauses, never kills.
	 */
	public static boolean allowsGrowth(Genome genome, Conditions here) { return here.canLive(genome.turtleType()); }

	/** May a clutch with these parents hatch here? A parent that needs lava or water needs it in the incubator too. */
	public static boolean allowsHatch(Genome mother, Genome father, Conditions here) {
		return here.canHatch(mother.turtleType()) && here.canHatch(father.turtleType());
	}

	public static void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(CLIMATE, LIGHT, SUBSTRATE); }

	public static BlockState basic(BlockState state) { return state.with(CLIMATE, false).with(LIGHT, 0).with(SUBSTRATE, ClimateFamily.NONE); }

	/** The biome recorded on a sample, or null (empty sample, or not a sample). */
	public static @Nullable Identifier biomeOf(ItemStack stack) { return stack.get(ModComponents.BIOME); }

	public static boolean isSample(ItemStack stack) { return biomeOf(stack) != null; }

	public static boolean isDye(ItemStack stack) { return stack.getItem() instanceof DyeItem; }

	public static int lightOf(ItemStack dye) { return dye.getItem() instanceof DyeItem d ? 1 + d.getColor().getId() : 0; }

	/** RGB of a {@link #LIGHT} value. */
	public static int color(int light) { return light == 0 ? WARM_WHITE : DyeColor.byId(light - 1).getEntityColor() & 0xFFFFFF; }

	public static Text biomeName(Identifier biome) { return Text.translatable(Util.createTranslationKey("biome", biome)); }

	public static ClimateFamily family(World world, @Nullable Identifier biome) {
		if (biome == null) return ClimateFamily.NONE;
		return world.getRegistryManager().getOrThrow(RegistryKeys.BIOME).getEntry(biome).map(ClimateFamily::of).orElse(ClimateFamily.NONE);
	}

	/** A climate machine's state for what is in its two slots. */
	public static BlockState dress(World world, BlockState state, ItemStack sample, ItemStack dye) {
		return state.with(LIGHT, lightOf(dye)).with(SUBSTRATE, family(world, biomeOf(sample)));
	}

	/** Right-click with a sample or dye: one goes into the slot and whatever was there comes back. */
	public static void swapIn(PlayerEntity player, ItemStack held, net.minecraft.inventory.Inventory machine, int slot) {
		ItemStack old = machine.getStack(slot);
		if (ItemStack.areItemsAndComponentsEqual(old, held)) return;
		ItemStack in = held.copyWithCount(1);
		held.decrementUnlessCreative(1, player);
		machine.setStack(slot, in);
		if (!old.isEmpty()) player.getInventory().offerOrDrop(old);
		player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ITEM_DYE_USE, SoundCategory.BLOCKS, 0.7f, 1f);
	}

	/** Client-side ambience inside a climate machine's block: a mote of lamp color and the biome's particle. */
	public static void ambience(BlockState state, World world, BlockPos pos, Random random) {
		if (!state.get(CLIMATE)) return;
		if (random.nextInt(3) == 0) world.addParticle(new DustParticleEffect(color(state.get(LIGHT)), 0.6f),
			pos.getX() + 0.15 + random.nextDouble() * 0.7, pos.getY() + 1.02, pos.getZ() + 0.15 + random.nextDouble() * 0.7, 0, 0, 0);
		var particle = state.get(SUBSTRATE).particle;
		if (particle != null) world.addParticle(particle, pos.getX() + random.nextDouble(), pos.getY() + 1.05 + random.nextDouble() * 0.3,
			pos.getZ() + random.nextDouble(), 0, 0, 0);
	}

	private Climate() {}
}
