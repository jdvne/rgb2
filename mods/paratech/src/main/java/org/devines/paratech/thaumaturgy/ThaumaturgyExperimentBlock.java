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
import net.minecraft.server.world.ServerWorld;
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
import org.devines.paratech.Feat;
import org.devines.paratech.Tuning;
import org.devines.paratech.machine.MachineBlock;

import java.util.List;
import java.util.function.Supplier;

/** The Thaumaturgy Experiment: put experience levels in, and it runs, bright as glowstone, until a player or a Type Blue Being shuts it down. */
public class ThaumaturgyExperimentBlock extends MachineBlock {
	/** Whether it is active. */
	public static final BooleanProperty LIT = Properties.LIT;

	public ThaumaturgyExperimentBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings, type);
		setDefaultState(getDefaultState().with(LIT, false));
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(s -> new ThaumaturgyExperimentBlock(s, type)); }
	@Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(LIT); }

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (world instanceof ServerWorld w && w.getBlockEntity(pos) instanceof ThaumaturgyExperimentBlockEntity experiment) player.sendMessage(use(w, experiment, player), true);
		return ActionResult.SUCCESS;
	}

	/** Starts it if the player has the levels, or shuts it down for nothing. Says what came of it. */
	public static Text use(ServerWorld world, ThaumaturgyExperimentBlockEntity experiment, PlayerEntity player) {
		boolean running = experiment.running();
		// holding the button down uses a block five times a second: that must not cost anyone thirty levels, twice
		if (!experiment.letGo()) return Text.translatable("message.paratech.thaumaturgy_experiment." + (running ? "running" : "off")).formatted(Formatting.GRAY);
		if (running) {
			experiment.deactivate(world);
			PackCore.signal("paratech:thaumaturgy_experiment_stopped");
			return Text.translatable("message.paratech.thaumaturgy_experiment.stopped").formatted(Formatting.GRAY);
		}
		boolean free = player.getAbilities().creativeMode;
		if (!free && player.experienceLevel < Tuning.THAUMATURGY_LEVELS) return Text.translatable("message.paratech.levels", Tuning.THAUMATURGY_LEVELS).formatted(Formatting.RED);
		if (!free) player.addExperienceLevels(-Tuning.THAUMATURGY_LEVELS);
		experiment.activate();
		world.playSound(null, experiment.getPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1, 0.7f);
		PackCore.signal("paratech:thaumaturgy_experiment");
		Feat.THAUMATURGY_STARTED.by(player);
		return Text.translatable("message.paratech.thaumaturgy_experiment.running").formatted(Formatting.AQUA);
	}

	@Override
	public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType options) {
		for (int i = 1; i <= 2; i++) tooltip.add(Text.translatable("tooltip.paratech.thaumaturgy_experiment_" + i).formatted(Formatting.GRAY));
		tooltip.add(Text.translatable("tooltip.paratech.levels", Tuning.THAUMATURGY_LEVELS).formatted(Formatting.GRAY));
	}
}
