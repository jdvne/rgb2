package org.devines.gunner.shoot;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gunner;
import org.devines.gunner.Tuning;
import org.jetbrains.annotations.Nullable;

/** What a bullet has to cross to hit something, and to hit it in the head. */
public final class Hitbox {
	/** Nothing to aim for: slimes, shulkers and the like. */
	public static final TagKey<EntityType<?>> HEADLESS = TagKey.of(RegistryKeys.ENTITY_TYPE, Gunner.id("headless"));

	static Box body(Entity e) { return e.getBoundingBox().expand(Tuning.MARGIN); }

	/**
	 * The head of something upright is the top of its box, from a little under the eyes. Anything wider than it is tall, more or less, carries it in
	 * front, where the box may not even reach.
	 */
	@Nullable public static Box head(Entity e) {
		if (!(e instanceof LivingEntity living) || living.getType().isIn(HEADLESS)) return null;
		Box body = living.getBoundingBox();
		double height = body.getLengthY(), width = body.getLengthX(), eyes = living.getStandingEyeHeight();
		if (height > width * 1.7) return new Box(body.minX, body.minY + Math.max(height * 0.5, eyes - height * 0.13), body.minZ, body.maxX, body.maxY, body.maxZ).expand(0.02);
		double half = Math.min(width, height) * 0.3;
		Vec3d front = Vec3d.fromPolar(0, living.getHeadYaw()).multiply(width / 2 + half * 0.5);
		return Box.of(living.getPos().add(front.x, eyes, front.z), half * 2, half * 2, half * 2).expand(Tuning.MARGIN);
	}

	private Hitbox() {}
}
