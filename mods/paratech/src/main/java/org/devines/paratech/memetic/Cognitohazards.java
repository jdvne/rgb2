package org.devines.paratech.memetic;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.conversion.EntityConversionType;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import org.devines.packcore.PackCore;
import org.devines.paratech.Feat;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.world.SealedChamber;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Who has which {@link Cognitohazard}. They are saved with the entity, are no status effects (so milk does nothing), and end with
 * death, unless a Cognitohazard Blocker is at work ({@link #blocked}). A player's client knows its own: blindness and moving backwards or sideways are up to it ({@code client/HazardView}, {@code KeyboardInputMixin}).
 */
public final class Cognitohazards {
	private static final AttachmentType<Set<Cognitohazard>> HAZARDS = AttachmentRegistry.create(Paratech.id("cognitohazards"), b -> b
		.persistent(Cognitohazard.CODEC.listOf().xmap(Cognitohazards::set, List::copyOf))
		.syncWith(PacketCodecs.VAR_INT.<Set<Cognitohazard>>xmap(Cognitohazards::unpack, Cognitohazards::pack).cast(), AttachmentSyncPredicate.targetOnly()));
	/** There, and true, while a {@link CreativeDrugItem#block Cognitohazard Blocker} works: then a player's set stays just as it is. Their own client knows, to show it. */
	private static final AttachmentType<Boolean> BLOCKED = AttachmentRegistry.create(Paratech.id("cognitohazards_blocked"), b -> b.persistent(Codec.BOOL).syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.targetOnly()));
	/** Those that are nothing but a change to an attribute, which is saved with the entity as they are. */
	private record Change(RegistryEntry<EntityAttribute> attribute, double by) {}

	private static final Map<Cognitohazard, Change> CHANGES = Map.of(Cognitohazard.SPEED_REDUCTION, new Change(EntityAttributes.MOVEMENT_SPEED, Tuning.HAZARD_SPEED),
		Cognitohazard.SPEED_INCREASE, new Change(EntityAttributes.MOVEMENT_SPEED, Tuning.HAZARD_FASTER), Cognitohazard.GROUNDED, new Change(EntityAttributes.JUMP_STRENGTH, -1));
	private static final RegistryKey<DamageType> OVERHEATING = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id("overheating"));
	/** Mobs with no eyes for them. */
	private static final TagKey<EntityType<?>> SEES_NO_GLYPHS = TagKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("sees_no_glyphs"));
	/** False while the mod is switched off: mobs tick all the same. */
	private static boolean on;

	private static Set<Cognitohazard> set(Collection<Cognitohazard> from) { return from.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(from)); }
	static int pack(Set<Cognitohazard> hazards) { return hazards.stream().mapToInt(h -> 1 << h.ordinal()).sum(); }

	static Set<Cognitohazard> unpack(int bits) {
		EnumSet<Cognitohazard> all = EnumSet.noneOf(Cognitohazard.class);
		for (Cognitohazard h : Cognitohazard.values()) if ((bits >> h.ordinal() & 1) == 1) all.add(h);
		return set(all);
	}

	// ---- having, getting and losing them ------------------------------------------------------------------------------

	/** In the enum's order. */
	public static Set<Cognitohazard> of(LivingEntity entity) { return entity.getAttachedOrElse(HAZARDS, Set.of()); }
	public static boolean has(LivingEntity entity, Cognitohazard hazard) { return of(entity).contains(hazard); }

	public static boolean blocked(LivingEntity entity) { return entity.getAttachedOrElse(BLOCKED, false); }
	public static void block(PlayerEntity player, boolean on) { if (on) player.setAttached(BLOCKED, true); else player.removeAttached(BLOCKED); }

	/** The only way in or out for a cognitohazard, whatever it comes from or is cured by. False, and nothing happens, while they are blocked. */
	private static boolean change(LivingEntity entity, Set<Cognitohazard> hazards) {
		if (blocked(entity)) return false;
		put(entity, hazards);
		return true;
	}

	/** Without asking: only for {@link #change}, and to carry a set over to the entity that comes after this one. */
	private static void put(LivingEntity entity, Set<Cognitohazard> hazards) {
		if (hazards.isEmpty()) entity.removeAttached(HAZARDS); else entity.setAttached(HAZARDS, hazards);
		CHANGES.forEach((hazard, change) -> {
			EntityAttributeInstance attribute = entity.getAttributeInstance(change.attribute);
			Identifier id = Paratech.id(hazard.asString());
			if (attribute == null) return;
			if (!hazards.contains(hazard)) attribute.removeModifier(id);
			else if (!attribute.hasModifier(id)) attribute.addPersistentModifier(new EntityAttributeModifier(id, change.by, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		});
	}

	/** False if they had it already, it does nothing to their kind, or they are blocked. */
	public static boolean give(LivingEntity entity, Cognitohazard hazard) {
		if (!hazard.affects(entity) || has(entity, hazard)) return false;
		EnumSet<Cognitohazard> all = EnumSet.of(hazard);
		all.addAll(of(entity));
		if (!change(entity, set(all))) return false;
		if (entity instanceof ServerPlayerEntity player) {
			if (!SealedChamber.warned(player)) player.sendMessage(Text.translatable("message.paratech.hazard", hazard.text()).formatted(Formatting.GRAY), true);
			player.playSoundToPlayer(SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.PLAYERS, 0.35f, 1.6f);
			PackCore.signal("paratech:hazard_" + hazard.asString());
			countAll(player);
		}
		return true;
	}

	private static void countAll(ServerPlayerEntity player) { if (of(player).size() == Cognitohazard.values().length) Feat.EVERY_HAZARD.by(player); }

	public static boolean clear(LivingEntity entity, Cognitohazard hazard) {
		if (!has(entity, hazard)) return false;
		EnumSet<Cognitohazard> left = EnumSet.copyOf(of(entity));
		left.remove(hazard);
		if (!change(entity, set(left))) return false;
		if (left.isEmpty()) PackCore.signal("paratech:hazards_cleared");
		return true;
	}

	/** What a bed does, as class F amnestics do: clears every low-class cognitohazard. Returns how many there were. */
	public static int clearLow(LivingEntity entity) { return clearUpTo(entity, 'F'); }

	/** Clears every cognitohazard of this class and the milder ones; returns how many there were. */
	public static int clearUpTo(LivingEntity entity, char hazardClass) {
		int n = 0;
		for (Cognitohazard h : List.copyOf(of(entity))) if (h.hazardClass >= hazardClass && clear(entity, h)) n++;
		return n;
	}

	/** Clears every cognitohazard of every class. */
	public static int clearAll(LivingEntity entity) { return clearUpTo(entity, 'A'); }

	/** Clears one cognitohazard of just this class, any of them, and says which; null if there are none, or they are blocked. */
	@Nullable
	public static Cognitohazard clearOne(LivingEntity entity, char hazardClass, Random random) {
		List<Cognitohazard> all = of(entity).stream().filter(h -> h.hazardClass == hazardClass).toList();
		if (all.isEmpty()) return null;
		Cognitohazard h = all.get(random.nextInt(all.size()));
		return clear(entity, h) ? h : null;
	}

	// ---- what they do -------------------------------------------------------------------------------------------------

	/** Whether pressing back does nothing, and left and right. On foot and in the water only: riding, gliding and creative flight are no walking, running or swimming. */
	public static boolean noBackwards(PlayerEntity player) { return has(player, Cognitohazard.NO_BACKWARDS) && onFoot(player); }
	public static boolean noSideways(PlayerEntity player) { return has(player, Cognitohazard.TUNNELED) && onFoot(player); }
	private static boolean onFoot(PlayerEntity player) { return !player.hasVehicle() && !player.getAbilities().flying && !player.isGliding(); }

	/** A tick of it. */
	public static void hunger(PlayerEntity player) { if (has(player, Cognitohazard.HUNGER)) player.addExhaustion(Tuning.HAZARD_EXHAUSTION); }

	/** In water, in powder snow, in a cauldron of either, in falling rain or snow, or in the End. */
	public static boolean cooled(LivingEntity entity) {
		World world = entity.getWorld();
		if (world.getRegistryKey() == World.END) return true;
		if (falling(world, entity.getBlockPos()) || falling(world, BlockPos.ofFloored(entity.getX(), entity.getBoundingBox().maxY, entity.getZ()))) return true;
		for (BlockPos pos : new BlockPos[]{entity.getBlockPos(), BlockPos.ofFloored(entity.getEyePos())}) {
			BlockState state = world.getBlockState(pos);
			if (state.getFluidState().isIn(FluidTags.WATER) && pos.getY() + state.getFluidState().getHeight(world, pos) > entity.getY()) return true;
			if (state.isOf(Blocks.POWDER_SNOW) || state.isOf(Blocks.WATER_CAULDRON) || state.isOf(Blocks.POWDER_SNOW_CAULDRON)) return true;
		}
		return false;
	}

	/** Whether rain or snow comes down just here. {@code World.hasRain} knows only rain. */
	private static boolean falling(World world, BlockPos pos) { return world.isRaining() && falling(world, pos, world.getBiome(pos).value()); }

	/** The same in rainy weather, if this were the biome. */
	public static boolean falling(World world, BlockPos pos, Biome biome) {
		return world.getTopY(Heightmap.Type.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() && biome.getPrecipitation(pos, world.getSeaLevel()) != Biome.Precipitation.NONE;
	}

	/** One bout of it: half a heart, wherever it isn't cool. Whatever fire can't hurt isn't hurt by this. */
	public static void overheat(ServerWorld world, LivingEntity entity) {
		if (has(entity, Cognitohazard.OVERHEATING) && !entity.isFireImmune() && !cooled(entity)) entity.damage(world, world.getDamageSources().create(OVERHEATING), Tuning.HAZARD_HEAT);
	}

	/** Got into a bed. That is enough: sleeping isn't always possible. */
	public static void lay(LivingEntity entity) {
		if (entity.getWorld().isClient) return;
		if (clearLow(entity) > 0 && entity instanceof ServerPlayerEntity player) player.sendMessage(Text.translatable("message.paratech.hazard_slept").formatted(Formatting.GREEN), true);
	}

	/** Came back as a new entity: from the End with everything, from death with nothing. While they are blocked, death changes nothing either, and only the blocker ends that. */
	public static void respawned(LivingEntity was, LivingEntity now, boolean alive) {
		put(now, alive || blocked(was) ? of(was) : Set.of());
		if (now instanceof PlayerEntity player) block(player, blocked(was));
	}

	public static void register() {
		on = true;
		ServerTickEvents.END_WORLD_TICK.register(Cognitohazards::tick);
		EntitySleepEvents.START_SLEEPING.register((entity, pos) -> lay(entity));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !source.isIn(DamageTypeTags.IS_FREEZING) || !has(entity, Cognitohazard.OVERHEATING));
		ServerPlayerEvents.AFTER_RESPAWN.register(Cognitohazards::respawned);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> countAll(handler.player)); // who had them all before there was an advancement for it
		// a zombie that drowns is still the same one; the small slimes of a big one aren't
		ServerLivingEntityEvents.MOB_CONVERSION.register((was, now, how) -> { if (how.type() == EntityConversionType.SINGLE) respawned(was, now, true); });
	}

	private static void tick(ServerWorld world) {
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.isSpectator() || !player.isAlive()) continue;
			hunger(player);
			tick(world, player, Tuning.GLYPH_INTERVAL);
		}
	}

	private static void tick(ServerWorld world, LivingEntity entity, int interval) {
		long time = world.getTime() + entity.getId(); // not all at once
		if (time % Tuning.HAZARD_HEAT_INTERVAL == 0) overheat(world, entity);
		if (time % interval == 0 && !entity.getType().isIn(SEES_NO_GLYPHS)) look(world, entity);
	}

	/** What is in view now takes effect. A player's first look counts as one even if they have the hazard already, or can't get it. */
	public static void look(ServerWorld world, LivingEntity entity) {
		boolean first = entity instanceof PlayerEntity player && Feat.HAZARD_SEEN.awaited(player);
		if (blocked(entity) && !first) return;
		Set<Cognitohazard> seen = GlyphBlock.seenBy(world, entity, h -> h.affects(entity) && (first || !has(entity, h)));
		if (first && !seen.isEmpty()) Feat.HAZARD_SEEN.by((PlayerEntity) entity);
		for (Cognitohazard h : seen) give(entity, h);
	}

	/** From the mob's own tick. */
	public static void tickMob(ServerWorld world, MobEntity mob) { if (on && mob.isAlive()) tick(world, mob, Tuning.GLYPH_INTERVAL_MOBS); }

	private Cognitohazards() {}
}
