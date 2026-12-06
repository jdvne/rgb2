package org.devines.syn_eateverything_rubies.tutorial;

import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.devines.eateverything.ModBlocks;
import org.devines.eateverything.ModFoods;
import org.devines.rubies.Spu;
import org.devines.rubies.machine.BurrMillBlockEntity;
import org.devines.tryitout.Scene;
import org.devines.syn_eateverything_rubies.SynEateverythingRubies;
import org.devines.syn_eateverything_rubies.SynItems;
import org.devines.tryitout.Tutorial;
import org.devines.tryitout.TutorialProvider;

/**
 * The burr mill tutorial for coleslaw's ingredients, handed to Try It Out through the {@code tryitout} entrypoint. Only
 * loaded when Try It Out is on (it is an optional dependency, so the mill recipes work without it). The player stands at (0, 0, -8) looking south (+z); +x is on their left.
 */
public final class MillTutorial implements TutorialProvider {
	private static final int[] MILLS = {3, 0, -3};

	@Override
	public void registerTutorials() {
		Tutorial.builder(Identifier.of(SynEateverythingRubies.MOD_ID, "mill")).mods("eateverything", "rubies").order(12).icon(() -> SynItems.BLACK_PEPPER)
			.scene("mill", s -> {
				ItemStack[] inputs = {new ItemStack(ModBlocks.MUSTARD_SEEDS, 8), new ItemStack(ModFoods.PEPPERCORNS, 8), new ItemStack(Items.PUMPKIN_SEEDS, 8)};
				for (int i = 0; i < 3; i++) {
					BlockState state = org.devines.rubies.ModBlocks.BURR_MILL.getDefaultState().with(Properties.HORIZONTAL_FACING, Direction.NORTH);
					s.set(MILLS[i], 0, 4, state);
					BurrMillBlockEntity mill = s.blockEntity(MILLS[i], 0, 4, BurrMillBlockEntity.class);
					mill.setEnergy(Spu.MILL_MAX);
					mill.setStack(BurrMillBlockEntity.SLOT_INPUT, inputs[i]);
				}
				s.give(new ItemStack(Items.GLASS_BOTTLE, 4), new ItemStack(Items.SUNFLOWER, 2), new ItemStack(Items.CRAFTING_TABLE));
			})
			.expect("three charged mills with seeds", s -> mill(s, 0).getStack(BurrMillBlockEntity.SLOT_INPUT).isOf(ModBlocks.MUSTARD_SEEDS)
				&& mill(s, 2).getEnergy() > 0)
			.action("grind", s -> { for (int t = 0; t < 20 * 20; t++) for (int i = 0; i < 3; i++) mill(s, i).fastForward(1); })
			.expect("the mills ground powder, pepper and oil", s -> mill(s, 0).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isOf(SynItems.MUSTARD_POWDER)
				&& mill(s, 1).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isOf(SynItems.BLACK_PEPPER)
				&& mill(s, 2).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isOf(SynItems.OIL_DROPS))
			.text("use")
			.register();
	}

	private static BurrMillBlockEntity mill(Scene s, int i) { return s.blockEntity(MILLS[i], 0, 4, BurrMillBlockEntity.class); }
}
