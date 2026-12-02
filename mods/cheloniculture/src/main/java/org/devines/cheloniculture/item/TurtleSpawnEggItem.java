package org.devines.cheloniculture.item;

import net.minecraft.item.Item;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.command.ChelonicultureCommand;
import org.devines.cheloniculture.genetics.TurtleType;

/** Testing / creative item: right-click a block to spawn a wild turtle of one type; sneak for a baby (grows up in 5s). */
public class TurtleSpawnEggItem extends Item {
	private final TurtleType type;

	public TurtleSpawnEggItem(TurtleType type, Settings settings) {
		super(settings);
		this.type = type;
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		if (!(context.getWorld() instanceof ServerWorld world)) return ActionResult.SUCCESS;
		BlockPos pos = context.getBlockPos().offset(context.getSide());
		boolean baby = context.getPlayer() != null && context.getPlayer().isSneaking();
		if (ChelonicultureCommand.spawnTurtle(world, Vec3d.ofBottomCenter(pos), type, baby, false) == null) return ActionResult.FAIL;
		context.getStack().decrementUnlessCreative(1, context.getPlayer());
		return ActionResult.SUCCESS;
	}
}
