package org.devines.paratech.thaumaturgy;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.packcore.Power;
import org.devines.paratech.Feat;
import org.devines.paratech.Rf;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.PoweredBlock;

import java.util.List;
import java.util.function.Supplier;

/** Thaumaturgy Experiment 2: for a full charge and a lot of experience, a countdown, and then {@link Blasts}. Lit while it counts. */
public class ThaumaturgyExperiment2Block extends PoweredBlock {
	public static final BooleanProperty LIT = Properties.LIT;

	public ThaumaturgyExperiment2Block(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(LIT, false));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(s -> new ThaumaturgyExperiment2Block(s, type)); }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { super.appendProperties(builder); builder.add(LIT); }

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof ThaumaturgyExperiment2BlockEntity experiment) player.sendMessage(use(world, experiment, player), true);
		return ActionResult.SUCCESS;
	}

	/** Starts the countdown, if there is power for it and the player has the levels. Says what came of it. */
	public static Text use(World world, ThaumaturgyExperiment2BlockEntity experiment, PlayerEntity player) {
		if (experiment.counting()) return experiment.message();
		if (experiment.getEnergy() < Rf.THAUMATURGY_2_COST) return Text.translatable("message.paratech.gateway_power", Power.asNumber(experiment.getEnergy()), Power.asText(Rf.THAUMATURGY_2_COST)).formatted(Formatting.RED);
		boolean free = player.getAbilities().creativeMode;
		if (!free && player.experienceLevel < Tuning.THAUMATURGY_2_LEVELS) return Text.translatable("message.paratech.levels", Tuning.THAUMATURGY_2_LEVELS).formatted(Formatting.RED);
		if (!free) player.addExperienceLevels(-Tuning.THAUMATURGY_2_LEVELS);
		experiment.setEnergy(experiment.getEnergy() - Rf.THAUMATURGY_2_COST);
		experiment.start(Tuning.THAUMATURGY_2_COUNTDOWN);
		world.playSound(null, experiment.getPos(), SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, 2, 0.6f);
		PackCore.signal("paratech:thaumaturgy_2");
		Feat.THAUMATURGY_2_STARTED.by(player);
		return experiment.message();
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType options) {
		tooltip.add(Text.translatable("tooltip.paratech.thaumaturgy_experiment_2_1").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.paratech.thaumaturgy_experiment_2_2").formatted(Formatting.RED));
		tooltip.add(Text.translatable("tooltip.paratech.thaumaturgy_experiment_2_cost", Tuning.THAUMATURGY_2_LEVELS, Power.asText(Rf.THAUMATURGY_2_COST)).formatted(Formatting.GRAY));
	}
}
