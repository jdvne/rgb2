package org.devines.tryitout;

import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import net.minecraft.block.Block;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.network.packet.s2c.play.ExperienceBarUpdateS2CPacket;
import net.minecraft.world.GameMode;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.PersistentState;
import net.minecraft.world.World;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The sandbox: a flat, always-noon dimension ({@code data/tryitout/dimension/sandbox.json}) where each player gets their
 * own plot, 512 blocks apart. Nothing is pre-built; every scene is made on demand. Anyone may use it: inside, everyone is in
 * creative (survival in the scenes that ask for it, see {@link #play}), and leaving (button, command, portal, death, any way out) puts back exactly what they had, so nothing can be
 * carried out. Entities that go through a portal out of the sandbox are deleted.
 */
public final class Sandbox {
	public static final RegistryKey<World> WORLD = RegistryKey.of(RegistryKeys.WORLD, TryItOut.id("sandbox"));
	/** Plot half-width and height that a scene may use; {@link #clear} resets exactly this box. */
	public static final int RADIUS = 24, HEIGHT = 28, SPACING = 512;

	private Sandbox() {}

	public static ServerWorld world(MinecraftServer server) { return server.getWorld(WORLD); }

	public static boolean isIn(PlayerEntity p) { return p.getWorld().getRegistryKey() == WORLD; }

	public static BlockPos plotOrigin(ServerWorld sandbox, int index) {
		return new BlockPos(index * SPACING, sandbox.getBottomY() + 4, 0); // flat world: bedrock, 2 dirt, grass
	}

	public static BlockPos plotOrigin(ServerPlayerEntity p) {
		ServerWorld sb = world(p.getServer());
		return plotOrigin(sb, Plots.of(p.getServer()).indexOf(p.getUuid()));
	}

	public static Box plotBox(BlockPos origin) {
		return new Box(origin.add(-RADIUS - 1, -5, -RADIUS - 1).toCenterPos(), origin.add(RADIUS + 1, HEIGHT + 1, RADIUS + 1).toCenterPos()).expand(0.5);
	}

	/**
	 * Back to the flat world as generated (grass, two dirt, bedrock 4 below the origin), blocks in the plot box, then every
	 * non-player entity in it (items a broken machine spilled too). Scenes may dig down to the bedrock and no further.
	 */
	public static void clear(ServerWorld world, BlockPos origin) {
		BlockState air = Blocks.AIR.getDefaultState(), grass = Blocks.GRASS_BLOCK.getDefaultState(), dirt = Blocks.DIRT.getDefaultState();
		BlockPos.Mutable p = new BlockPos.Mutable();
		BlockState bedrock = Blocks.BEDROCK.getDefaultState();
		for (int y = HEIGHT; y >= -4; y--) {
			BlockState want = y >= 0 ? air : y == -1 ? grass : y == -4 ? bedrock : dirt;
			for (int x = -RADIUS; x <= RADIUS; x++) for (int z = -RADIUS; z <= RADIUS; z++) {
				p.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
				if (world.getBlockState(p) != want) world.setBlockState(p, want, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			}
		}
		clearEntities(world, origin);
	}

	public static void clearEntities(ServerWorld world, BlockPos origin) {
		for (Entity e : world.getEntitiesByClass(Entity.class, plotBox(origin), e -> !(e instanceof PlayerEntity))) e.discard();
	}

	// ---- session: where the player came from and what they carried -------------------------------------------------

	static NbtCompound session(ServerPlayerEntity p) { return p.getAttached(TryItOut.SESSION); }

	/** The tutorial whose scene is up on this player's plot, or null. */
	public static Identifier activeTutorial(ServerPlayerEntity p) {
		NbtCompound s = session(p);
		return s == null || !s.contains("tutorial") ? null : Identifier.tryParse(s.getString("tutorial"));
	}

	/**
	 * Why a player outside the sandbox may not step in right now, or null. Survival players could otherwise use the trip to
	 * escape a fall, a fire or a fight (they come back to the same spot, but with the danger reset).
	 */
	static String unsafe(ServerPlayerEntity p) {
		if (isIn(p) || p.isCreative() || p.isSpectator()) return null;
		if (!p.isOnGround() || p.fallDistance > 0) return "ground";
		if (p.isOnFire() || p.isInLava()) return "fire";
		if (p.getRecentDamageSource() != null || p.hurtTime > 0) return "hurt";
		return null;
	}

	/**
	 * First trip in: remember the way back and everything the sandbox could change (game mode, inventory, ender chest, XP,
	 * health, hunger, effects), so whatever happens inside, nothing comes out. Everyone goes in in creative.
	 */
	static void enter(ServerPlayerEntity p) {
		if (session(p) != null) return;
		RegistryWrapper.WrapperLookup reg = p.getRegistryManager();
		NbtCompound s = new NbtCompound();
		s.putString("dim", p.getWorld().getRegistryKey().getValue().toString());
		s.putDouble("x", p.getX()); s.putDouble("y", p.getY()); s.putDouble("z", p.getZ());
		s.putFloat("yaw", p.getYaw()); s.putFloat("pitch", p.getPitch());
		s.put("inv", p.getInventory().writeNbt(new NbtList()));
		s.put("ender", p.getEnderChestInventory().toNbtList(reg));
		s.putString("mode", p.interactionManager.getGameMode().asString());
		s.putInt("xpLevel", p.experienceLevel); s.putFloat("xpProgress", p.experienceProgress); s.putInt("xpTotal", p.totalExperience);
		s.putFloat("health", p.getHealth());
		s.putInt("air", p.getAir());
		NbtCompound food = new NbtCompound();
		p.getHungerManager().writeNbt(food);
		s.put("food", food);
		NbtList effects = new NbtList();
		for (StatusEffectInstance e : p.getStatusEffects()) effects.add(e.writeNbt());
		s.put("effects", effects);
		p.setAttached(TryItOut.SESSION, s);
		p.getInventory().clear();
		if (!p.isCreative()) p.changeGameMode(GameMode.CREATIVE);
	}

	/** Game mode for the scene about to be built, and in good health for it: nothing carries over from an earlier survival scene. */
	static void play(ServerPlayerEntity p, boolean survival) {
		GameMode mode = survival ? GameMode.SURVIVAL : GameMode.CREATIVE;
		if (p.interactionManager.getGameMode() != mode) p.changeGameMode(mode);
		p.clearStatusEffects();
		p.setHealth(p.getMaxHealth());
		p.getHungerManager().setFoodLevel(20);
		p.getHungerManager().setSaturationLevel(5);
		p.setAir(p.getMaxAir());
		p.extinguish();
		p.fallDistance = 0;
	}

	static void setActive(ServerPlayerEntity p, Identifier tutorial) {
		NbtCompound s = session(p);
		if (s == null) return;
		s = s.copy();
		s.putString("tutorial", tutorial.toString());
		p.setAttached(TryItOut.SESSION, s);
	}

	/** Leave by button or command: tidy the plot, inventory back, home. */
	public static void leave(ServerPlayerEntity p) {
		NbtCompound s = session(p);
		if (s == null) {
			if (isIn(p)) sendHome(p, null);
			else p.sendMessage(Text.translatable("tryitout.msg.not_in").formatted(Formatting.GRAY), true);
			return;
		}
		if (isIn(p)) clearEntities((ServerWorld) p.getWorld(), plotOrigin(p));
		restore(p);
		sendHome(p, s);
	}

	/** Gives the saved inventory back and forgets the session. Safe to call twice. */
	static void restore(ServerPlayerEntity p) {
		NbtCompound s = session(p);
		if (s == null) return;
		p.removeAttached(TryItOut.SESSION);
		RegistryWrapper.WrapperLookup reg = p.getRegistryManager();
		if (s.contains("mode")) p.changeGameMode(GameMode.byName(s.getString("mode"), GameMode.SURVIVAL));
		p.getInventory().clear();
		p.getInventory().readNbt(s.getList("inv", NbtElement.COMPOUND_TYPE));
		if (s.contains("ender")) p.getEnderChestInventory().readNbtList(s.getList("ender", NbtElement.COMPOUND_TYPE), reg);
		if (s.contains("xpLevel")) {
			p.experienceLevel = s.getInt("xpLevel");
			p.experienceProgress = s.getFloat("xpProgress");
			p.totalExperience = s.getInt("xpTotal");
			p.networkHandler.sendPacket(new ExperienceBarUpdateS2CPacket(p.experienceProgress, p.totalExperience, p.experienceLevel));
		}
		if (s.contains("health")) {
			p.clearStatusEffects();
			for (NbtElement e : s.getList("effects", NbtElement.COMPOUND_TYPE)) {
				StatusEffectInstance effect = StatusEffectInstance.fromNbt((NbtCompound) e);
				if (effect != null) p.addStatusEffect(effect);
			}
			p.getHungerManager().readNbt(s.getCompound("food"));
			p.setHealth(s.getFloat("health"));
			p.setAir(s.getInt("air"));
			p.extinguish();
			p.fallDistance = 0;
		}
		ServerPlayNetworking.send(p, new TryItOut.ProgressPayload(TryItOut.id("none"), -1));
	}

	private static void sendHome(ServerPlayerEntity p, NbtCompound s) {
		MinecraftServer server = p.getServer();
		ServerWorld dest = null;
		if (s != null) {
			Identifier dim = Identifier.tryParse(s.getString("dim"));
			if (dim != null) dest = server.getWorld(RegistryKey.of(RegistryKeys.WORLD, dim));
		}
		if (dest == null || dest.getRegistryKey() == WORLD) {
			dest = server.getOverworld();
			BlockPos spawn = dest.getSpawnPos();
			p.teleport(dest, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), p.getYaw(), p.getPitch(), true);
			return;
		}
		p.teleport(dest, s.getDouble("x"), s.getDouble("y"), s.getDouble("z"), Set.of(), s.getFloat("yaw"), s.getFloat("pitch"), true);
	}

	// ---- plot numbers ------------------------------------------------------------------------------------------------

	/** Which plot each player owns, kept with the overworld's saved data so plots never move. */
	static final class Plots extends PersistentState {
		private static final Type<Plots> TYPE = new Type<>(Plots::new, Plots::read, null);
		private final Map<UUID, Integer> byPlayer = new HashMap<>();
		private int next;

		static Plots of(MinecraftServer server) { return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "tryitout_plots"); }

		int indexOf(UUID player) {
			Integer i = byPlayer.get(player);
			if (i == null) { i = next++; byPlayer.put(player, i); markDirty(); }
			return i;
		}

		private static Plots read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
			Plots plots = new Plots();
			plots.next = nbt.getInt("next");
			NbtCompound map = nbt.getCompound("plots");
			for (String k : map.getKeys()) plots.byPlayer.put(UUID.fromString(k), map.getInt(k));
			return plots;
		}

		@Override
		public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
			nbt.putInt("next", next);
			NbtCompound map = new NbtCompound();
			byPlayer.forEach((k, v) -> map.putInt(k.toString(), v));
			nbt.put("plots", map);
			return nbt;
		}
	}
}
