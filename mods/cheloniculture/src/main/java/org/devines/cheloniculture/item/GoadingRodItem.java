package org.devines.cheloniculture.item;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import org.devines.cheloniculture.behavior.Combat;
import org.devines.cheloniculture.behavior.Duel;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Right-click one turtle, then another, and they fight to the death. Sneak-click a fighting turtle to break it up. */
public class GoadingRodItem extends Item {
	/** Each player's first pick. */
	private static final Map<UUID, UUID> PICKED = new ConcurrentHashMap<>();

	public GoadingRodItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity t) || !t.isAlive()) return ActionResult.PASS;
		if (!(user.getWorld() instanceof ServerWorld world)) return ActionResult.SUCCESS;
		if (user.shouldCancelInteraction()) {
			PICKED.remove(user.getUuid());
			Duel.stop(t);
			say(user, "stopped");
			return ActionResult.SUCCESS;
		}
		String refusal = Duel.refusal(t, user);
		if (refusal != null) {
			say(user, refusal);
			return ActionResult.SUCCESS;
		}
		UUID first = PICKED.get(user.getUuid());
		// the first pick has to still be eligible: it may have been tagged or saddled since
		if (first != null && !first.equals(t.getUuid()) && world.getEntity(first) instanceof TurtleEntity other && other.isAlive()
				&& Combat.gap(other, t) <= Duel.RANGE && Duel.refusal(other, user) == null) {
			String mismatch = Duel.mismatch(other, t);
			if (mismatch != null) { // keep the first pick: goad another one
				say(user, mismatch);
				return ActionResult.SUCCESS;
			}
			PICKED.remove(user.getUuid());
			Duel.start(other, t);
			angry(world, other);
			angry(world, t);
			t.playSound(SoundEvents.ENTITY_TURTLE_HURT, 1f, 0.6f);
			// no "Fight!" popup: the fight itself shows it
		} else {
			PICKED.put(user.getUuid(), t.getUuid());
			angry(world, t);
			say(user, "picked");
		}
		return ActionResult.SUCCESS;
	}

	private static void angry(ServerWorld world, TurtleEntity t) {
		world.spawnParticles(ParticleTypes.ANGRY_VILLAGER, t.getX(), t.getBodyY(1) + 0.3, t.getZ(), 5, 0.4, 0.2, 0.4, 0);
	}

	private static void say(PlayerEntity player, String key) {
		player.sendMessage(Text.translatable("message.cheloniculture.duel." + key), true);
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("item.cheloniculture.goading_rod.tooltip").formatted(Formatting.GRAY));
	}
}
