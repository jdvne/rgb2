package org.devines.briars.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.pathing.LandPathNodeMaker;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.briars.Briar;
import org.devines.briars.BriarsCommand;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.BriarPatchBlock;
import org.devines.briars.block.ThistleBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** The self-test's part for mobs keeping out of thorns (issue #65): everything as for vanilla's sweet berry bush. */
public final class AvoidChecks {
	public static void run(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		List<BlockState> thorny = new ArrayList<>();
		for (int age = 0; age <= 3; age++) {
			for (Briar b : Briar.values()) thorny.add(ModBlocks.bush(b).getDefaultState().with(BriarBushBlock.AGE, age));
			thorny.add(ModBlocks.THISTLE.getDefaultState().with(ThistleBlock.AGE, age));
		}
		for (int pieces = 1; pieces <= 4; pieces++) thorny.add(ModBlocks.BRIAR_PATCH.getDefaultState().with(BriarPatchBlock.FLOWER_AMOUNT, pieces));
		BriarsCommand.clear(world, origin, 14); // nothing left to walk around the hedge on
		BriarsCommand.floor(world, origin, 10, Blocks.GRASS_BLOCK);
		for (EntityType<? extends MobEntity> type : List.of(EntityType.COW, EntityType.ZOMBIE)) {
			MobEntity mob = type.create(world, SpawnReason.COMMAND);
			mob.refreshPositionAndAngles(origin.getX() + 0.5, origin.getY(), origin.getZ() - 1.5, 0, 0);
			mob.setOnGround(true);
			String berry = meets(world, origin, mob, Blocks.SWEET_BERRY_BUSH.getDefaultState());
			check.accept(berry.equals("in DAMAGE_OTHER, over DAMAGE_OTHER, beside DANGER_OTHER, no way through"), "a hedge of sweet berry bushes keeps a mob out: " + berry);
			for (BlockState plant : thorny) {
				String ours = meets(world, origin, mob, plant);
				check.accept(ours.equals(berry), "a " + type.getUntranslatedName() + " keeps out of " + plant + " as of a sweet berry bush: " + ours);
			}
		}
		for (BlockState plant : thorny) check.accept(plant.isIn(net.minecraft.registry.tag.BlockTags.PREVENT_MOB_SPAWNING_INSIDE), "nothing spawns inside " + plant);

		// those who don't keep out of sweet berry bushes aren't hurt by them, nor by ours
		for (EntityType<? extends MobEntity> type : List.of(EntityType.COW, EntityType.FOX, EntityType.BEE)) {
			MobEntity mob = type.create(world, SpawnReason.COMMAND);
			mob.refreshPositionAndAngles(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0, 0);
			mob.setPosition(mob.getPos().add(0.2, 0, 0)); // it has moved since the last tick
			BriarBushBlock.scratch(thorny.getFirst(), world, mob, Thorns.SLOW_XZ, Thorns.SLOW_Y, Thorns.WALK_DAMAGE);
			float lost = mob.getMaxHealth() - mob.getHealth(), want = type == EntityType.COW ? Thorns.WALK_DAMAGE : 0;
			check.accept(lost == want, "walking through a briar costs a " + type.getUntranslatedName() + " " + want + ", cost " + lost);
		}
	}

	/** What a mob makes of a hedge of {@code plant} right across the floor: the types in, over and beside it, and whether it would walk through. */
	private static String meets(ServerWorld world, BlockPos origin, MobEntity mob, BlockState plant) {
		for (int dx = -10; dx <= 10; dx++) {
			world.setBlockState(origin.add(dx, 0, 1), plant, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			world.getPathNodeTypeCache().invalidate(origin.add(dx, 0, 1)); // the game does so itself, but not in a chunk that isn't ticking: this would see the plant before
		}
		PathNodeType in = LandPathNodeMaker.getLandNodeType(mob, origin.south()), over = LandPathNodeMaker.getLandNodeType(mob, origin.south().up()),
			beside = LandPathNodeMaker.getLandNodeType(mob, origin);
		Path path = mob.getNavigation().findPathTo(origin.south(4), 0);
		return "in " + in + ", over " + over + ", beside " + beside + (path != null && path.reachesTarget() ? ", walks through" : ", no way through");
	}

	private AvoidChecks() {}
}
