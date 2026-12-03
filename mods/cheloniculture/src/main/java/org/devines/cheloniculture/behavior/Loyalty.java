package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.devines.cheloniculture.ModAttachments;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Dog-like ownership: feed kelp until it trusts you, then right-click with an empty hand to sit or follow. */
public final class Loyalty {
	@Nullable
	public static UUID owner(TurtleEntity t) {
		String id = t.getAttached(ModAttachments.OWNER);
		return id == null ? null : UUID.fromString(id);
	}

	@Nullable
	public static PlayerEntity ownerPlayer(TurtleEntity t) {
		UUID id = owner(t);
		return id == null ? null : t.getWorld().getPlayerByUuid(id);
	}

	public static boolean sitting(TurtleEntity t) { return Boolean.TRUE.equals(t.getAttached(ModAttachments.SITTING)); }

	public static void tame(TurtleEntity t, UUID owner) {
		t.setAttached(ModAttachments.OWNER, owner.toString());
		t.setPersistent();
	}

	/** One round of an untamed mount deciding about its rider: each failure makes the next try likelier. */
	public static void breakIn(TurtleEntity t, PlayerEntity rider) {
		if (!(t.getWorld() instanceof ServerWorld world)) return;
		int temper = t.getAttachedOrElse(ModAttachments.TEMPER, 0);
		boolean won = t.getRandom().nextInt(100) < temper;
		if (won) {
			tame(t, rider.getUuid());
		} else {
			t.setAttached(ModAttachments.TEMPER, Math.min(100, temper + 15));
			rider.stopRiding();
		}
		world.spawnParticles(won ? ParticleTypes.HEART : ParticleTypes.SMOKE, t.getX(), t.getBodyY(1) + 0.3, t.getZ(), 7, 0.4, 0.3, 0.4, 0);
	}

	/** Handles kelp and sit/follow; null when the click means nothing here. */
	@Nullable
	public static ActionResult interact(TurtleEntity t, PlayerEntity player, Hand hand) {
		if (!Roles.tameable(Roles.of(t))) return null;
		ItemStack stack = player.getStackInHand(hand);
		UUID owner = owner(t);
		if (owner == null && stack.isOf(Items.KELP)) {
			if (t.getWorld() instanceof ServerWorld world) {
				if (!player.getAbilities().creativeMode) stack.decrement(1);
				boolean won = world.getRandom().nextInt(3) == 0;
				if (won) {
					tame(t, player.getUuid());
					player.sendMessage(Text.translatable("message.cheloniculture.tamed"), true);
				}
				world.spawnParticles(won ? ParticleTypes.HEART : ParticleTypes.SMOKE, t.getX(), t.getBodyY(1) + 0.3, t.getZ(), 7, 0.4, 0.3, 0.4, 0);
			}
			return ActionResult.SUCCESS;
		}
		if (player.getUuid().equals(owner) && stack.isEmpty() && hand == Hand.MAIN_HAND) {
			if (!t.getWorld().isClient) {
				boolean sit = !sitting(t);
				t.setAttached(ModAttachments.SITTING, sit);
				t.getNavigation().stop();
				player.sendMessage(Text.translatable(sit ? "message.cheloniculture.sit" : "message.cheloniculture.follow"), true);
			}
			return ActionResult.SUCCESS;
		}
		return null;
	}

	private Loyalty() {}
}
