package org.devines.paratech.heart;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;

/** What the Iron Heart registers besides its blocks: its entity, its voice, and what players do to it. */
public final class HeartThings {
	/** Its box is a hair bigger than the blocks, or nobody could hit it through them. Never saved: the core makes it again. */
	public static final EntityType<TheHeart> THE_HEART = entity();
	public static final SoundEvent WAIL = sound("wail"), DRONE = sound("drone");

	private static EntityType<TheHeart> entity() {
		RegistryKey<EntityType<?>> key = RegistryKey.of(RegistryKeys.ENTITY_TYPE, Paratech.id("the_heart"));
		return Registry.register(Registries.ENTITY_TYPE, key, EntityType.Builder.<TheHeart>create(TheHeart::new, SpawnGroup.MISC).dimensions(TheHeart.SIZE, TheHeart.SIZE).eyeHeight(TheHeart.SIZE / 2)
			.maxTrackingRange(10).trackingTickInterval(20).makeFireImmune().disableSaving().disableSummon().dropsNothing().build(key));
	}

	/** Both are heard as far as it calls. */
	private static SoundEvent sound(String name) {
		var id = Paratech.id("entity.the_heart." + name);
		return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id, Tuning.HEART_RANGE));
	}

	public static void register() {
		FabricDefaultAttributeRegistry.register(THE_HEART, TheHeart.createMobAttributes());
		PayloadTypeRegistry.playS2C().register(HeartCall.ID, HeartCall.CODEC);
		PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, be) -> !IronHearts.holds(world, pos)); // creative players too
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (hand != Hand.MAIN_HAND || player.isSpectator() || player.isSneaking() || !player.getMainHandStack().isEmpty()) return ActionResult.PASS;
			IronHeartCoreBlockEntity core = IronHearts.behind(world, hit.getBlockPos());
			if (core == null) return ActionResult.PASS;
			if (world instanceof ServerWorld sw && player instanceof ServerPlayerEntity sp) IronHeartCoreBlock.use(sw, core.getPos(), sp);
			return ActionResult.SUCCESS;
		});
	}

	private HeartThings() {}
}
