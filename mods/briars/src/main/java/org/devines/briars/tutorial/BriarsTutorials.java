package org.devines.briars.tutorial;

import net.minecraft.block.Blocks;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.briars.Briar;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.KudzuBlock;
import org.devines.tryitout.Scene;
import org.devines.tryitout.Tutorial;
import org.devines.tryitout.TutorialProvider;

import java.util.ArrayList;
import java.util.List;

/** Briars' tutorials. The player stands at (0, 0, -8) looking south (+z); +x is on their left. */
public class BriarsTutorials implements TutorialProvider {

	@Override
	public void registerTutorials() {
		Tutorial.builder(Identifier.of(Briars.MOD_ID, "briars")).mods(Briars.MOD_ID).order(30).icon(() -> ModBlocks.berry(Briar.BRAMBLE))
			.scene("patch", s -> {
				s.fill(-6, -1, 1, 6, -1, 10, Blocks.GRASS_BLOCK);
				Briar[] all = Briar.values();
				for (int i = 0; i < all.length; i++) for (int age = 0; age <= BriarBushBlock.MAX_AGE; age++) {
					int x = 3 - age * 2, z = 2 + i * 2;
					if (all[i].desert) s.set(x, -1, z, Blocks.SAND);
					s.set(x, 0, z, ModBlocks.bush(all[i]).getDefaultState().with(BriarBushBlock.AGE, age));
				}
				for (int x = -3; x <= 3; x += 2) s.set(x, 0, 10, ModBlocks.THISTLE.getDefaultState().with(org.devines.briars.block.ThistleBlock.AGE, (3 - x) / 2));
				s.give(new ItemStack(Items.SHEARS), new ItemStack(Items.IRON_SWORD));
			})
			.expect("a grown bramble and a fruiting prickly pear", s -> s.get(-3, 0, 2).isOf(ModBlocks.bush(Briar.BRAMBLE))
				&& s.get(-3, 0, 6).isOf(ModBlocks.bush(Briar.PRICKLY_PEAR)) && s.get(-3, 0, 6).get(BriarBushBlock.AGE) == 3)
			.text("where")
			.scene("prepare", s -> {
				s.set(1, 0, 3, Blocks.CRAFTING_TABLE);
				s.set(-1, 0, 3, Blocks.CAMPFIRE);
				s.give(new ItemStack(ModBlocks.berry(Briar.BRAMBLE), 3), new ItemStack(ModBlocks.berry(Briar.GOOSEBERRY), 3),
					new ItemStack(ModBlocks.berry(Briar.PRICKLY_PEAR), 2), new ItemStack(Items.SUGAR, 2), new ItemStack(Items.GLASS_BOTTLE, 2));
			})
			.expect("a crafting table and a campfire", s -> s.get(1, 0, 3).isOf(Blocks.CRAFTING_TABLE) && s.get(-1, 0, 3).isOf(Blocks.CAMPFIRE))
			.register();

		Tutorial.builder(Identifier.of(Briars.MOD_ID, "kudzu")).mods(Briars.MOD_ID).order(31).icon(() -> ModBlocks.KUDZU_ITEM)
			.scene("spread", s -> {
				s.fill(-9, -1, 1, 9, -1, 17, Blocks.GRASS_BLOCK);
				for (int x = -9; x <= 9; x++) for (int z = 1; z <= 17; z++) if ((x + z) % 3 == 0) s.set(x, 0, z, Blocks.SHORT_GRASS);
				for (int y = 0; y < 5; y++) s.set(5, y, 11, Blocks.OAK_LOG);
				for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 3; y <= 5; y++)
					if (Math.abs(dx) + Math.abs(dz) < 4 && !(dx == 0 && dz == 0 && y < 5)) s.set(5 + dx, y, 11 + dz, Blocks.OAK_LEAVES);
				for (int y = 0; y < 4; y++) s.set(-3, y, 6, Blocks.STONE);
				for (int x = -8; x <= -4; x++) for (int z = 10; z <= 14; z++) for (int y = 0; y < 4; y++) {
					boolean wall = x == -8 || x == -4 || z == 10 || z == 14 || y == 3;
					s.set(x, y, z, wall ? Blocks.OAK_PLANKS.getDefaultState() : Blocks.AIR.getDefaultState());
				}
				s.set(-6, 1, 10, Blocks.GLASS);
				s.set(0, 0, 4, ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true));
				s.give(new ItemStack(Items.SHEARS), new ItemStack(Items.FLINT_AND_STEEL));
			})
			.expect("kudzu on the ground", s -> s.get(0, 0, 4).isOf(ModBlocks.KUDZU))
			.action("grow", s -> {
				grow(s, 60);
				for (int i = 0; i < 20 && kudzu(s).size() < 25; i++) grow(s, 15); // now and then it is slow to start
			})
			.expect("the kudzu spread, and not inside the hut", s -> kudzu(s).size() > 8 && kudzu(s).stream().noneMatch(p ->
				s.pos(-7, 0, 11).getX() <= p.getX() && p.getX() <= s.pos(-5, 0, 11).getX() && s.pos(0, 0, 11).getZ() <= p.getZ() && p.getZ() <= s.pos(0, 0, 13).getZ()
				&& s.pos(0, 0, 0).getY() <= p.getY() && p.getY() <= s.pos(0, 2, 0).getY()))
			.text("clear")
			.register();
	}

	/** {@code rounds} random ticks for every kudzu block and mat on the plot, whatever doKudzuSpread says. */
	private static void grow(Scene s, int rounds) {
		// the tutorial shows kudzu growing even where the server has turned doKudzuSpread off
		var rule = s.world().getGameRules().get(Briars.KUDZU_SPREADS);
		boolean was = rule.get();
		rule.set(true, s.world().getServer());
		try {
			KudzuBlock.fastForward(s.world(), s.pos(0, 0, 9), 14, rounds);
		} finally {
			rule.set(was, s.world().getServer());
		}
	}

	private static List<BlockPos> kudzu(Scene s) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(s.pos(-12, -1, -2), s.pos(12, 10, 20))) if (KudzuBlock.isKudzu(s.world().getBlockState(p))) out.add(p.toImmutable());
		return out;
	}
}
