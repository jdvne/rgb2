package org.devines.tryitout;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.List;

/**
 * What a tutorial step gets to work with: the player's own plot in the sandbox dimension, already cleared to flat grass
 * for a {@link Tutorial.Kind#SCENE}. Coordinates are relative to the plot's {@link #origin()}, the first air block above the
 * ground in its middle. By default the player stands at (0, 0, -8) looking toward the origin (south, +z), so +x is on
 * their left. Build within {@link Sandbox#RADIUS} blocks sideways and {@link Sandbox#HEIGHT} up; the ground is grass at
 * y -1, dirt at -2 and -3, bedrock at -4 (leave it). {@link #view} moves the player.
 */
public final class Scene {
	/** Every entity spawned through {@link #spawn} carries this command tag. */
	public static final String TAG = "tryitout";

	private final ServerWorld world;
	private final ServerPlayerEntity player;
	private final BlockPos origin;
	Vec3d standAt;
	float yaw, pitch = 15;

	Scene(ServerWorld world, ServerPlayerEntity player, BlockPos origin) {
		this.world = world;
		this.player = player;
		this.origin = origin;
		view(0, 0, -8, 0, 0, 0);
	}

	public ServerWorld world() { return world; }

	public ServerPlayerEntity player() { return player; }

	public BlockPos origin() { return origin; }

	public Random random() { return world.getRandom(); }

	public BlockPos pos(int x, int y, int z) { return origin.add(x, y, z); }

	/** Bottom center of the block at (x, y, z): where an entity standing there has its feet. */
	public Vec3d vec(double x, double y, double z) { return Vec3d.of(origin).add(x + 0.5, y, z + 0.5); }

	/** The whole plot, for entity searches. */
	public Box area() { return Sandbox.plotBox(origin); }

	// ---- blocks ------------------------------------------------------------------------------------------------------

	public Scene set(int x, int y, int z, BlockState state) { world.setBlockState(pos(x, y, z), state); return this; }

	public Scene set(int x, int y, int z, Block block) { return set(x, y, z, block.getDefaultState()); }

	/** Fill the box between two corners (inclusive). */
	public Scene fill(int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
		for (BlockPos p : BlockPos.iterate(pos(Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2)), pos(Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2))))
			world.setBlockState(p, state);
		return this;
	}

	public Scene fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) { return fill(x1, y1, z1, x2, y2, z2, block.getDefaultState()); }

	public BlockState get(int x, int y, int z) { return world.getBlockState(pos(x, y, z)); }

	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> T blockEntity(int x, int y, int z, Class<T> type) {
		BlockEntity be = world.getBlockEntity(pos(x, y, z));
		return type.isInstance(be) ? (T) be : null;
	}

	// ---- entities ----------------------------------------------------------------------------------------------------

	/** Spawn an entity standing at (x, y, z), facing {@code yaw}. Null if it could not be created. */
	public <T extends Entity> T spawn(EntityType<T> type, double x, double y, double z, float yaw) {
		T e = type.create(world, SpawnReason.COMMAND);
		if (e == null) return null;
		Vec3d at = vec(x, y, z);
		e.refreshPositionAndAngles(at.x, at.y, at.z, yaw, 0);
		e.addCommandTag(TAG);
		world.spawnEntity(e);
		return e;
	}

	/** Tag an entity made elsewhere (a mod's own spawn helper) as part of this scene. */
	public <T extends Entity> T adopt(T e) { if (e != null) e.addCommandTag(TAG); return e; }

	public <T extends Entity> List<T> entities(Class<T> type) { return world.getEntitiesByClass(type, area(), e -> true); }

	// ---- the player --------------------------------------------------------------------------------------------------

	/** Hand the player items (a fake player in the selftest). Each stack goes into the inventory or drops at their feet. */
	public Scene give(ItemStack... stacks) {
		for (ItemStack s : stacks) player.getInventory().offerOrDrop(s.copy());
		return this;
	}

	public Scene give(ItemConvertible item, int count) { return give(new ItemStack(item, count)); }

	/** Where the player is put for a scene: standing at (x, y, z), looking at (lookX, lookY, lookZ). */
	public Scene view(double x, double y, double z, double lookX, double lookY, double lookZ) {
		standAt = vec(x, y, z);
		Vec3d eye = standAt.add(0, 1.62, 0), look = vec(lookX, lookY, lookZ).subtract(eye);
		yaw = (float) (MathHelper.atan2(look.z, look.x) * MathHelper.DEGREES_PER_RADIAN) - 90f;
		pitch = (float) -(MathHelper.atan2(look.y, Math.sqrt(look.x * look.x + look.z * look.z)) * MathHelper.DEGREES_PER_RADIAN);
		return this;
	}

	/** A chat line for the player, styled as a tutorial hint. */
	public Scene say(Text text) {
		player.sendMessage(Text.literal("» ").formatted(Formatting.GOLD).append(text.copy().formatted(Formatting.YELLOW)), false);
		return this;
	}
}
