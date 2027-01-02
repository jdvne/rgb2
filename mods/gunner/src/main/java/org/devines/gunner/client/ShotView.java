package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.move.Lean;
import org.devines.gunner.net.Net;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** What a shot looks like: a flash at the muzzle, a streak to where each bullet stopped, and dust off the block it hit. */
final class ShotView {
	private static final int STREAK = 0xFFE9A0, FLASH = 0xFFD060, CORE = 0xFFFFF0;
	/** Blocks a streak flies in a tick, and how long it is. */
	private static final double SPEED = 40, LENGTH = 10;
	private static final int FLASH_TICKS = 2;

	private static final class Streak {
		final Vec3d from, way;
		final double length;
		int age;

		Streak(Vec3d from, Vec3d to) {
			this.from = from;
			this.length = from.distanceTo(to);
			this.way = length < 0.01 ? Vec3d.ZERO : to.subtract(from).multiply(1 / length);
		}
	}

	private static final class Flash {
		final LivingEntity who;
		final boolean left;
		final float turn;
		int age;

		Flash(LivingEntity who, boolean left) {
			this.who = who;
			this.left = left;
			this.turn = who.getRandom().nextFloat() * 6.28f;
		}
	}

	private static final List<Streak> streaks = new ArrayList<>();
	private static final List<Flash> flashes = new ArrayList<>();

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(Net.Shot.ID, (shot, context) -> shot(context.client(), shot));
		WorldRenderEvents.AFTER_ENTITIES.register(ShotView::render);
		ClientTickEvents.END_WORLD_TICK.register(world -> {
			streaks.removeIf(s -> ++s.age * SPEED > s.length + LENGTH);
			flashes.removeIf(f -> ++f.age >= FLASH_TICKS || f.who.isRemoved());
		});
	}

	static void flash(LivingEntity who, boolean left) { flashes.add(new Flash(who, left)); }

	private static void shot(MinecraftClient client, Net.Shot shot) {
		ClientWorld world = client.world;
		Entity who = world.getEntityById(shot.shooter());
		Vec3d from = who instanceof LivingEntity l ? muzzle(client, l, shot.leftHand(), 1) : shot.from();
		if (who instanceof LivingEntity l && who != client.player && !shot.silenced()) flash(l, shot.leftHand());
		boolean heard = false;
		for (Net.End end : shot.ends()) {
			streaks.add(new Streak(from, end.at()));
			if (!end.block()) continue;
			Vec3d way = end.at().subtract(shot.from()).normalize();
			BlockPos pos = BlockPos.ofFloored(end.at().add(way.multiply(0.05)));
			BlockState state = world.getBlockState(pos);
			if (state.isAir()) continue;
			for (int i = 0; i < 4; i++) world.addParticle(new BlockStateParticleEffect(ParticleTypes.BLOCK, state), end.at().x, end.at().y, end.at().z, -way.x, -way.y + 0.1, -way.z);
			world.addParticle(ParticleTypes.SMOKE, end.at().x, end.at().y, end.at().z, 0, 0.02, 0);
			if (!heard) world.playSoundAtBlockCenter(pos, state.getSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.7f, 1.3f, false);
			heard = true;
		}
	}

	/** About where the gun in that hand ends: for your own view, down and to the side of the eyes; on a body, at the end of the arm. */
	private static Vec3d muzzle(MinecraftClient client, LivingEntity who, boolean left, float delta) {
		Vec3d way = who.getRotationVec(delta), side = Vec3d.fromPolar(0, who.getYaw(delta) + (left ? -90 : 90)), up = side.crossProduct(way).multiply(left ? -1 : 1);
		Vec3d eye = who.getCameraPosVec(delta).add(Lean.offset(who, delta));
		if (who instanceof EnderDragonEntity dragon) return DragonGunView.muzzle(dragon, left, delta);
		if (Holders.muzzle(who, delta) instanceof Vec3d end) return end;
		boolean own = who == client.player && client.options.getPerspective().isFirstPerson();
		if (own && Scope.isUp()) return eye.add(up.multiply(-0.25)).add(way.multiply(0.8));
		if (own && Scope.isAimed()) return eye.add(way.multiply(1.5)).add(up.multiply(-0.07));
		return own ? eye.add(way.multiply(1.3)).add(side.multiply(0.24)).add(up.multiply(-0.17))
			: eye.add(0, -0.25, 0).add(way.multiply(1.5)).add(side.multiply(0.2));
	}

	private static void render(WorldRenderContext context) {
		if (streaks.isEmpty() && flashes.isEmpty() || context.matrixStack() == null || context.consumers() == null) return;
		MinecraftClient client = MinecraftClient.getInstance();
		Vec3d eye = context.camera().getPos();
		float delta = context.tickCounter().getTickDelta(false);
		VertexConsumer quads = context.consumers().getBuffer(RenderLayer.getDebugQuads());
		Matrix4f at = context.matrixStack().peek().getPositionMatrix();
		for (Streak s : streaks) {
			double head = Math.min(s.length, (s.age + delta) * SPEED), tail = Math.max(0, (s.age + delta) * SPEED - LENGTH);
			if (head <= tail) continue;
			Vec3d p = s.from.add(s.way.multiply(tail)).subtract(eye), q = s.from.add(s.way.multiply(head)).subtract(eye);
			Vec3d a = side(p, s.way), b = side(q, s.way);
			point(quads, at, p.add(a), STREAK, 0); point(quads, at, p.subtract(a), STREAK, 0);
			point(quads, at, q.subtract(b), STREAK, 200); point(quads, at, q.add(b), STREAK, 200);
		}
		Vec3d right = new Vec3d(context.camera().getDiagonalPlane()).multiply(-1), up = new Vec3d(context.camera().getVerticalPlane());
		for (Flash f : flashes) {
			if (f.who == client.player && Scope.isUp()) continue;
			Vec3d m = muzzle(client, f.who, f.left, delta).subtract(eye);
			double size = (f.age == 0 ? 0.16 : 0.1) * (f.who == client.player ? 0.8 : f.who instanceof EnderDragonEntity ? 5 : 1.6);
			for (int i = 0; i < 3; i++) spike(quads, at, m, right, up, f.turn + i * Math.PI / 3, size, FLASH, 190);
			for (int i = 0; i < 2; i++) spike(quads, at, m.multiply(0.99), right, up, f.turn + 0.5 + i * Math.PI / 2, size * 0.5, CORE, 230);
		}
	}

	/** A long diamond through the middle. */
	private static void spike(VertexConsumer quads, Matrix4f at, Vec3d middle, Vec3d right, Vec3d up, double turn, double size, int color, int alpha) {
		Vec3d way = right.multiply(Math.cos(turn)).add(up.multiply(Math.sin(turn))).multiply(size), wide = right.multiply(-Math.sin(turn)).add(up.multiply(Math.cos(turn))).multiply(size * 0.3);
		point(quads, at, middle.add(way), color, alpha); point(quads, at, middle.add(wide), color, alpha);
		point(quads, at, middle.subtract(way), color, alpha); point(quads, at, middle.subtract(wide), color, alpha);
	}

	/** Half the width of a streak there, facing the camera and never thinner than about a pixel. */
	private static Vec3d side(Vec3d p, Vec3d way) { return way.crossProduct(p).normalize().multiply(0.012 * Math.max(1, p.length() / 10)); }

	private static void point(VertexConsumer quads, Matrix4f at, Vec3d p, int color, int alpha) {
		quads.vertex(at, (float) p.x, (float) p.y, (float) p.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
	}

	private ShotView() {}
}
