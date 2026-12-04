package org.devines.cheloniculture;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.Pack;
import org.devines.cheloniculture.behavior.Roles;
import org.devines.cheloniculture.screen.SaddleScreenHandler;

/** Saddling for mount turtles. The riding itself is in TurtleEntityMixin. */
public final class Saddles {
	/** Only tamed adult mount and pegasus turtles take a saddle. */
	public static boolean canSaddle(TurtleEntity t) {
		Genome g = TurtleHooks.genomeOf(t);
		return t.isAlive() && !t.isBaby() && g != null && Roles.rideable(g.turtleType()) && Loyalty.owner(t) != null;
	}

	public static boolean isSaddled(TurtleEntity t) { return Boolean.TRUE.equals(t.getAttached(ModAttachments.SADDLED)); }

	public static void set(TurtleEntity t, boolean saddled) {
		if (saddled) {
			t.setAttached(ModAttachments.SADDLED, true);
			t.setPersistent();
		} else {
			t.removeAttached(ModAttachments.SADDLED);
		}
	}

	/** Give the saddle back as an item (death, or being packed into a carrier). */
	public static void drop(ServerWorld world, TurtleEntity t) {
		Miner.dropGear(world, t); // a mining turtle's pickaxe and cargo go the same way
		Pack.drop(world, t); // and so does a carried chest
		org.devines.cheloniculture.behavior.Storage.drop(world, t); // and a storage turtle's own chest
		if (!isSaddled(t)) return;
		set(t, false);
		t.dropStack(world, new ItemStack(Items.SADDLE));
	}

	/** The horse-style inventory: one saddle slot beside the turtle. */
	public static void openInventory(TurtleEntity t, PlayerEntity player) {
		if (!(player instanceof ServerPlayerEntity server) || !canSaddle(t)) return;
		server.openHandledScreen(new ExtendedScreenHandlerFactory<Integer>() {
			@Override public Integer getScreenOpeningData(ServerPlayerEntity p) { return t.getId(); }
			@Override public Text getDisplayName() { return t.getDisplayName(); }
			@Override public ScreenHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity p) {
				return new SaddleScreenHandler(syncId, inventory, t);
			}
		});
	}

	private Saddles() {}
}
