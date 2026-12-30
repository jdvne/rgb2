package org.devines.briars;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CactusBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;

/**
 * Vanilla's cactus with its thorns cut off (by {@link Harvest}): still the same block, with one more property, so all of vanilla (growing,
 * standing on each other, breaking, dropping) goes on as before. {@code mixin/CactusBlockMixin} adds the property whether or not the mod is
 * soft-disabled, so no saved cactus is ever unknown; without this mod at all, the game drops the property and it is a plain cactus again.
 * Vanilla's block setup loads this class: keep anything that needs a registry out of it.
 */
public final class CactusThorns {
	public static final BooleanProperty THORNS = BooleanProperty.of("thorns");

	/** Cuts the thorns off. The age starts over, so they take as long to come back as a cactus takes to grow a block. */
	public static void cut(ServerWorld world, BlockPos pos, BlockState cactus) {
		world.setBlockState(pos, cactus.with(THORNS, false).with(CactusBlock.AGE, 0), Block.NOTIFY_ALL);
	}

	/**
	 * After vanilla's random tick of a cactus, which was {@code before}: without thorns it gets a step nearer to having them again. That is the
	 * cactus's own age. Vanilla only counts it under open air in a short cactus, so this counts for the rest. The thorns are back on the tick a cactus would grow.
	 */
	public static void regrow(ServerWorld world, BlockPos pos, BlockState before) {
		if (before.get(THORNS)) return;
		BlockState now = world.getBlockState(pos);
		if (!now.isOf(before.getBlock())) return;
		int age = before.get(CactusBlock.AGE);
		if (age == CactusBlock.MAX_AGE) world.setBlockState(pos, now.with(THORNS, true).with(CactusBlock.AGE, 0), Block.NOTIFY_ALL);
		else if (now.get(CactusBlock.AGE) == age) world.setBlockState(pos, now.with(CactusBlock.AGE, age + 1), Block.NO_REDRAW);
	}

	private CactusThorns() {}
}
