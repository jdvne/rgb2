package org.devines.cheloniculture.item;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.devines.cheloniculture.Bridge;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Catalog;
import org.devines.cheloniculture.genetics.Genome;

/** Right-click a turtle to open the genetics screen (opened client-side from the synced genome) and enter it in the player's {@link Catalog}; anywhere else, the catalog opens. */
public class GenomeScannerItem extends Item {
	public GenomeScannerItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnBlock(net.minecraft.item.ItemUsageContext context) {
		if (context.getWorld().getBlockEntity(context.getBlockPos()) instanceof org.devines.cheloniculture.block.IncubatorBlockEntity be) {
			if (!context.getWorld().isClient && context.getPlayer() != null) context.getPlayer().sendMessage(be.statusText(), true);
			return ActionResult.SUCCESS;
		}
		// on turtle eggs: who laid them (nest and ruin eggs: nobody knows)
		if (context.getWorld().getBlockState(context.getBlockPos()).isOf(net.minecraft.block.Blocks.TURTLE_EGG)) {
			if (context.getWorld() instanceof net.minecraft.server.world.ServerWorld world && context.getPlayer() != null) {
				context.getPlayer().sendMessage(eggText(TurtleHooks.findClutch(world, context.getBlockPos())), true);
			}
			return ActionResult.SUCCESS;
		}
		return ActionResult.PASS;
	}

	public static net.minecraft.text.Text eggText(@org.jetbrains.annotations.Nullable org.devines.cheloniculture.Clutch clutch) {
		if (clutch == null) return net.minecraft.text.Text.translatable("message.cheloniculture.egg_plain");
		if (clutch.mystery()) return net.minecraft.text.Text.translatable("message.cheloniculture.egg_parents",
			net.minecraft.text.Text.translatable("tooltip.cheloniculture.nest_egg.unknown").formatted(net.minecraft.util.Formatting.GOLD));
		return net.minecraft.text.Text.translatable("message.cheloniculture.egg_parents", net.minecraft.text.Text.translatable("message.cheloniculture.egg_pair",
			net.minecraft.text.Text.translatable(clutch.mother().turtleType().langKey()), net.minecraft.text.Text.translatable(clutch.father().turtleType().langKey())));
	}

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity turtle)) return ActionResult.PASS;
		if (user.getWorld().isClient) {
			if (Bridge.openScanner != null) Bridge.openScanner.accept(turtle);
		} else {
			Genome genome = TurtleHooks.ensureGenome(turtle); // wild turtles that predate the mod still get a genome
			if (user instanceof ServerPlayerEntity player) Catalog.record(player, genome);
		}
		return ActionResult.SUCCESS;
	}

	/** In the air, or on anything that has no answer of its own (those pass the click on). */
	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (world.isClient && Bridge.openCatalog != null) Bridge.openCatalog.run();
		return ActionResult.SUCCESS;
	}
}
