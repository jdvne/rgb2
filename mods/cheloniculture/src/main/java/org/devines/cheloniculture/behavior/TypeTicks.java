package org.devines.cheloniculture.behavior;

import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;

/** Per-tick upkeep for the types that need it. */
public final class TypeTicks {
	public static void tick(TurtleEntity t, ServerWorld world) {
		TurtleType type = Roles.of(t);
		if ((type == TurtleTypes.LAVA || type == TurtleTypes.FIRE) && t.age % 4 == 0) {
			double spread = t.getWidth() * 0.3;
			world.spawnParticles(ParticleTypes.FLAME, t.getX(), t.getBodyY(0.95), t.getZ(), type == TurtleTypes.FIRE ? 3 : 1, spread, 0.05, spread, 0.01);
			if (type == TurtleTypes.LAVA && t.getRandom().nextInt(4) == 0) world.spawnParticles(ParticleTypes.LAVA, t.getX(), t.getBodyY(1), t.getZ(), 1, spread, 0, spread, 0);
		}
		// breaking in, as with a horse: ride it until it either accepts you or throws you off
		if (Roles.rideable(type) && Loyalty.owner(t) == null && t.getFirstPassenger() instanceof PlayerEntity rider && t.age % (Roles.flies(type) ? 40 : 20) == 0 && t.getRandom().nextInt(2) == 0) {
			Loyalty.breakIn(t, rider);
		}
		// like a zombie, it burns in daylight under open sky
		if (type == TurtleTypes.UNDEAD && t.age % 20 == 0 && world.isDay() && !t.isTouchingWaterOrRain() && TurtleBrain.underSky(world, t.getBlockPos())) t.setOnFireFor(8);
		if (type == TurtleTypes.CRYING && t.age % 6 == 0) {
			Vec3d face = t.getPos().add(Vec3d.fromPolar(0, t.bodyYaw).multiply(0.75 * t.getScale())).add(0, 0.25 * t.getScale(), 0);
			world.spawnParticles(ParticleTypes.FALLING_WATER, face.x, face.y, face.z, 1, 0.12, 0, 0.12, 0);
		}
		// gravity comes back once nothing is flying it (after a rider gets off, or a reload mid-flight)
		if (t.hasNoGravity() && Roles.flies(type) && !t.hasPassengers() && !((Flyer) t).chelo$goalFlying()) t.setNoGravity(false);
		if (type == TurtleTypes.MINING) Miner.tick(t, world);
		if (type == TurtleTypes.FARMER) Farmer.tick(t, world);
	}

	private TypeTicks() {}
}
