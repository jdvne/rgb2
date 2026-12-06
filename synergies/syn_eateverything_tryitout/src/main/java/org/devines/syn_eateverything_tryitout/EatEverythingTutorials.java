package org.devines.syn_eateverything_tryitout;

import net.fabricmc.api.ModInitializer;
import net.minecraft.block.Blocks;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.block.SmokerBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.ArmadilloEntity;
import net.minecraft.entity.passive.FrogEntity;
import net.minecraft.entity.passive.GoatEntity;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.passive.SquidEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.devines.eateverything.EatEverything;
import org.devines.eateverything.ModBlocks;
import org.devines.eateverything.ModFoods;
import org.devines.eateverything.block.FourStageCropBlock;
import org.devines.eateverything.block.PeppercornVineBlock;
import org.devines.packcore.PackCore;
import org.devines.tryitout.Tutorial;

/** Eat Everything's tutorials. The player stands at (0, 0, -8) looking south (+z); +x is on their left. */
public class EatEverythingTutorials implements ModInitializer {
	public static final String MOD_ID = "syn_eateverything_tryitout";

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;

		Tutorial.builder(Identifier.of(EatEverything.MOD_ID, "food")).mods(EatEverything.MOD_ID).order(10).icon(() -> ModFoods.CALAMARI)
			.scene("hunt", s -> {
				s.fill(-4, -2, 3, 0, -2, 7, Blocks.STONE);
				s.fill(-4, -1, 3, 0, -1, 7, Blocks.WATER);
				for (int i = 0; i < 3; i++) s.spawn(EntityType.SQUID, -2, -1, 4 + i, 0);
				for (int i = 0; i < 3; i++) { s.set(3, 0, 3 + i * 2, Blocks.OAK_FENCE); s.spawn(EntityType.PARROT, 3, 1, 3 + i * 2, 0); }
				// a little fenced yard of land animals to the left
				s.fill(6, 0, 2, 12, 0, 2, Blocks.OAK_FENCE); s.fill(6, 0, 8, 12, 0, 8, Blocks.OAK_FENCE);
				s.fill(12, 0, 2, 12, 0, 8, Blocks.OAK_FENCE); s.fill(6, 0, 3, 6, 0, 7, Blocks.OAK_FENCE);
				s.spawn(EntityType.GOAT, 8, 0, 4, 0); s.spawn(EntityType.ARMADILLO, 10, 0, 4, 0);
				s.spawn(EntityType.FROG, 8, 0, 6, 0); s.spawn(EntityType.LLAMA, 10, 0, 6, 0);
				s.set(1, 0, 1, Blocks.SMOKER.getDefaultState().with(SmokerBlock.FACING, Direction.NORTH));
				s.set(2, 0, 1, Blocks.CAMPFIRE);
				s.give(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.COAL, 8));
			})
			.expect("squid and parrots", s -> s.entities(SquidEntity.class).size() == 3 && s.entities(ParrotEntity.class).size() == 3)
			.expect("a goat, an armadillo and a frog", s -> s.entities(GoatEntity.class).size() == 1 && s.entities(ArmadilloEntity.class).size() == 1
				&& s.entities(FrogEntity.class).size() == 1)
			.text("every")
			.register();

		Tutorial.builder(Identifier.of(EatEverything.MOD_ID, "coleslaw")).mods(EatEverything.MOD_ID).order(11).icon(() -> ModFoods.COLESLAW)
			.scene("garden", s -> {
				s.fill(-6, -1, 2, 6, -1, 9, Blocks.GRASS_BLOCK);
				for (int i = 0; i < 4; i++) {
					s.set(4 - i, -1, 3, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 7));
					s.set(4 - i, 0, 3, ModBlocks.MUSTARD_CROP.getDefaultState().with(FourStageCropBlock.AGE, i));
					s.set(4 - i, -1, 5, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 7));
					s.set(4 - i, 0, 5, ModBlocks.CABBAGE_CROP.getDefaultState().with(FourStageCropBlock.AGE, i));
				}
				s.set(2, -1, 4, Blocks.WATER);
				for (int i = 0; i < 3; i++) { s.set(-1 - i, 0, 3, ModBlocks.WILD_MUSTARD); s.set(-1 - i, 0, 5, ModBlocks.WILD_CABBAGE); }
				s.fill(-5, 0, 8, -5, 5, 8, Blocks.JUNGLE_LOG);
				for (int y = 0; y < 5; y++) s.set(-5, y, 7, ModBlocks.PEPPERCORN_VINE.getDefaultState()
					.with(VineBlock.getFacingProperty(Direction.SOUTH), true).with(PeppercornVineBlock.RIPE, y % 2 == 0));
				s.set(5, 0, 7, Blocks.BREWING_STAND);
				s.set(4, 0, 7, Blocks.CRAFTING_TABLE);
				s.give(new ItemStack(Items.HONEY_BOTTLE, 3), new ItemStack(Items.SUGAR, 2), new ItemStack(Items.BROWN_MUSHROOM, 2),
					new ItemStack(Items.BLAZE_POWDER, 2), new ItemStack(Items.PUMPKIN_SEEDS, 3),
					new ItemStack(Items.GLASS_BOTTLE, 2), new ItemStack(Items.EGG), new ItemStack(Items.CARROT), new ItemStack(Items.SUGAR),
					new ItemStack(Items.BOWL), new ItemStack(Items.SHEARS));
			})
			.expect("ripe mustard and cabbage", s -> s.get(1, 0, 3).get(FourStageCropBlock.AGE) == 3 && s.get(1, 0, 5).get(FourStageCropBlock.AGE) == 3)
			.expect("a ripe peppercorn vine", s -> s.get(-5, 0, 7).isOf(ModBlocks.PEPPERCORN_VINE) && s.get(-5, 0, 7).get(PeppercornVineBlock.RIPE))
			.expect("a brewing stand", s -> s.get(5, 0, 7).isOf(Blocks.BREWING_STAND))
			.text("brew")
			.text("bottles")
			.text("mix")
			.register();
	}
}
