package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.projectile.WitherSkullEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.thaumaturgy.Blasts;

import java.util.function.BiConsumer;

/** The part of {@link Selftest} for the Light and Heavy Containment Blocks. */
final class ContainmentChecks {
	static void run(Rig r, BiConsumer<Boolean, String> check) {
		Object[] key = {'E', Rigs.named("encoded_iron_ingot", 1).getItem(), 'Q', Items.QUARTZ, 'G', Items.GLASS, 'C', Rigs.named("encoded_carbon_steel_ingot", 1).getItem(), 'D', ModItems.DURABLE_PLATING,
			'O', Rigs.named("encoded_obsidian", 1).getItem(), 'L', ModBlocks.LIGHT_CONTAINMENT_BLOCK, 'S', Rigs.named("hyper_compressed_scrantonum_sheet", 1).getItem()};
		Block[] blocks = {ModBlocks.LIGHT_CONTAINMENT_BLOCK, ModBlocks.HEAVY_CONTAINMENT_BLOCK};
		String[] cells = {"EQEQGQEQE", "CDCOLOCSC"};
		for (int i = 0; i < blocks.length; i++) {
			BlockState state = blocks[i].getDefaultState();
			ItemStack out = Selftest.craft(r.world, cells[i], key);
			check.accept(out.isOf(blocks[i].asItem()) && out.getCount() == 1, cells[i] + " crafts one " + blocks[i] + ", got " + out);
			var drops = Block.getDroppedStacks(state, r.world, BlockPos.ORIGIN, null, null, new ItemStack(Items.WOODEN_PICKAXE));
			check.accept(state.isToolRequired() && new ItemStack(Items.WOODEN_PICKAXE).isSuitableFor(state) && drops.size() == 1 && drops.getFirst().isOf(blocks[i].asItem()), blocks[i] + " takes a pickaxe and drops itself, got " + drops);
		}
		BlockState heavy = ModBlocks.HEAVY_CONTAINMENT_BLOCK.getDefaultState(), light = ModBlocks.LIGHT_CONTAINMENT_BLOCK.getDefaultState();
		check.accept(!WitherEntity.canDestroy(heavy) && WitherEntity.canDestroy(light), "a wither that is hurt breaks out of light blocks, not of heavy ones");
		check.accept(heavy.isIn(Blasts.IMMUNE) && !light.isIn(Blasts.IMMUNE), "nor does a thaumic blast take heavy ones");
		for (boolean big : new boolean[]{false, true}) {   // a blue skull, which treats all but what withers can't break as soft; and the blast a wither appears with
			Rigs.build(r, "containment");
			for (int side : new int[]{-8, 8}) {
				r.set(8, side, 1, Blocks.AIR);
				WitherSkullEntity skull = EntityType.WITHER_SKULL.create(r.world, SpawnReason.COMMAND);
				skull.setCharged(true);
				BlockPos at = r.at(8, side, 1);
				r.world.createExplosion(skull, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, big ? 7 : 1, false, World.ExplosionSourceType.MOB);
			}
			int lights = 0, heavies = 0;
			for (int i = 6; i <= 10; i++) for (int u = 0; u <= 2; u++) {
				if (r.get(7, -i, u).isOf(ModBlocks.LIGHT_CONTAINMENT_BLOCK)) lights++;
				if (r.get(7, i, u).isOf(ModBlocks.HEAVY_CONTAINMENT_BLOCK)) heavies++;
			}
			check.accept(heavies == 15 && lights < 15, "a wither's explosion leaves all 15 heavy blocks, and not the light ones, got " + heavies + " and " + lights);
		}
		for (Entity e : r.world.getOtherEntities(null, new Box(r.at(6, 0, 0)).expand(20))) if (!e.isPlayer()) e.discard();
	}

	private ContainmentChecks() {}
}
