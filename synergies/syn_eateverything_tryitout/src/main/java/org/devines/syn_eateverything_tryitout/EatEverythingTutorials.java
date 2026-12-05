package org.devines.syn_eateverything_tryitout;

import net.fabricmc.api.ModInitializer;
import net.minecraft.block.Blocks;
import net.minecraft.block.SmokerBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.ParrotEntity;
import net.minecraft.entity.passive.SquidEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.devines.eateverything.EatEverything;
import org.devines.eateverything.ModFoods;
import org.devines.packcore.PackCore;
import org.devines.tryitout.Tutorial;

/** Eat Everything's tutorial. The player stands at (0, 0, -8) looking south (+z); +x is on their left. */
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
				s.set(1, 0, 1, Blocks.SMOKER.getDefaultState().with(SmokerBlock.FACING, Direction.NORTH));
				s.set(2, 0, 1, Blocks.CAMPFIRE);
				s.give(new ItemStack(Items.IRON_SWORD), new ItemStack(Items.COAL, 8));
			})
			.expect("squid and parrots", s -> s.entities(SquidEntity.class).size() == 3 && s.entities(ParrotEntity.class).size() == 3)
			.register();
	}
}
