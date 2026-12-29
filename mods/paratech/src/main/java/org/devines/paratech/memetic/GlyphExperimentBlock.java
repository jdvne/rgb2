package org.devines.paratech.memetic;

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
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.MachineBlock;

import java.util.List;
import java.util.function.Supplier;

/** The Glyph Experiment: spend experience levels on it, and glyphs appear on the rock far around. Lit while it works. */
public class GlyphExperimentBlock extends MachineBlock {
	public static final BooleanProperty LIT = Properties.LIT;

	public GlyphExperimentBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(LIT, false));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(s -> new GlyphExperimentBlock(s, type)); }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(LIT); }

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof GlyphExperimentBlockEntity experiment) player.sendMessage(use(world, experiment, player), true);
		return ActionResult.SUCCESS;
	}

	/** Starts it, if it isn't running and the player has the levels. Says what came of it. */
	public static Text use(World world, GlyphExperimentBlockEntity experiment, PlayerEntity player) {
		if (experiment.running()) return Text.translatable("message.paratech.glyph_experiment.running", experiment.percent()).formatted(Formatting.GRAY);
		boolean free = player.getAbilities().creativeMode;
		if (!free && player.experienceLevel < Tuning.EXPERIMENT_LEVELS) return Text.translatable("message.paratech.levels", Tuning.EXPERIMENT_LEVELS).formatted(Formatting.RED);
		if (!free) player.addExperienceLevels(-Tuning.EXPERIMENT_LEVELS);
		experiment.start();
		world.playSound(null, experiment.getPos(), SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE, SoundCategory.BLOCKS, 1, 0.6f);
		PackCore.signal("paratech:glyph_experiment");
		return Text.translatable("message.paratech.glyph_experiment.started").formatted(Formatting.GOLD);
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType options) {
		tooltip.add(Text.translatable("tooltip.paratech.glyph_experiment").formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.paratech.levels", Tuning.EXPERIMENT_LEVELS).formatted(Formatting.GRAY));
	}
}
