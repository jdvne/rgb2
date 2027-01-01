package org.devines.cheloniculture;

import com.mojang.serialization.Codec;
import net.minecraft.item.ItemStack;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.Identifier;
import net.minecraft.util.collection.DefaultedList;
import org.devines.cheloniculture.behavior.Duel;
import org.devines.cheloniculture.behavior.Pack;
import org.devines.cheloniculture.behavior.MinerState;
import org.devines.cheloniculture.genetics.Catalog;
import org.devines.cheloniculture.genetics.Genome;

import java.util.List;

/** Data stored on entities / the world. Genome and tag are synced to clients so the UI and renderer can read them. */
public final class ModAttachments {
	public static final AttachmentType<Genome> GENOME = AttachmentRegistry.create(id("genome"), b -> b
		.persistent(Genome.CODEC)
		.syncWith(PacketCodecs.codec(Genome.CODEC), AttachmentSyncPredicate.all()));

	/** Which flipper carries the ear tag: "left" or "right". Absent = not tagged with pliers. */
	public static final AttachmentType<String> TAG_SIDE = AttachmentRegistry.create(id("tag_side"), b -> b
		.persistent(Codec.STRING)
		.syncWith(PacketCodecs.STRING, AttachmentSyncPredicate.all()));

	/** A mount turtle wearing a saddle. Absent = bare. */
	public static final AttachmentType<Boolean> SADDLED = AttachmentRegistry.create(id("saddled"), b -> b
		.persistent(Codec.BOOL)
		.syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.all()));

	/** UUID of the player a tamed fighter is loyal to. */
	public static final AttachmentType<String> OWNER = AttachmentRegistry.create(id("owner"), b -> b
		.persistent(Codec.STRING)
		.syncWith(PacketCodecs.STRING, AttachmentSyncPredicate.all()));

	/** A tamed turtle told to stay. */
	public static final AttachmentType<Boolean> SITTING = AttachmentRegistry.create(id("sitting"), b -> b
		.persistent(Codec.BOOL)
		.syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.all()));

	/** A mining or farmer turtle's tool, cargo and current job (behavior/MinerState). */
	public static final AttachmentType<MinerState> MINER = AttachmentRegistry.createPersistent(id("miner"), MinerState.CODEC);

	/** What a turtle holds, synced so it can be drawn: a miner's pickaxe, any turtle's chest, whether a miner is digging. */
	public static final AttachmentType<ItemStack> TOOL = AttachmentRegistry.create(id("tool"), b -> b
		.syncWith(ItemStack.OPTIONAL_PACKET_CODEC, AttachmentSyncPredicate.all()));
	public static final AttachmentType<Boolean> CHESTED = AttachmentRegistry.create(id("chested"), b -> b
		.syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.all()));
	public static final AttachmentType<Boolean> DIGGING = AttachmentRegistry.create(id("digging"), b -> b
		.syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.all()));

	/** The cargo of a chest on a tamed turtle; present = wearing one. */
	public static final AttachmentType<DefaultedList<ItemStack>> PACK = AttachmentRegistry.createPersistent(id("pack"),
		ItemStack.OPTIONAL_CODEC.listOf().xmap(saved -> {
			DefaultedList<ItemStack> items = DefaultedList.ofSize(Pack.SIZE, ItemStack.EMPTY);
			for (int i = 0; i < Math.min(items.size(), saved.size()); i++) items.set(i, saved.get(i));
			return items;
		}, List::copyOf));

	/** A storage turtle's built-in chest, as many slots as it was saved with (behavior/Storage). Absent until first opened. */
	public static final AttachmentType<DefaultedList<ItemStack>> STORAGE = AttachmentRegistry.createPersistent(id("storage"),
		ItemStack.OPTIONAL_CODEC.listOf().xmap(saved -> {
			DefaultedList<ItemStack> items = DefaultedList.ofSize(saved.size(), ItemStack.EMPTY);
			for (int i = 0; i < Math.min(items.size(), saved.size()); i++) items.set(i, saved.get(i));
			return items;
		}, List::copyOf));

	/** Someone has a storage turtle's chest open (the lid animates). Not saved. */
	public static final AttachmentType<Boolean> STORAGE_OPEN = AttachmentRegistry.create(id("storage_open"), b -> b
		.syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.all()));

	/** A fight started with the goading rod. Deliberately not saved. */
	public static final AttachmentType<Duel.State> DUEL = AttachmentRegistry.create(id("duel"));

	/** The yaw a mining turtle faces, in degrees. */
	public static final AttachmentType<Float> HEADING = AttachmentRegistry.create(id("heading"), b -> b
		.syncWith(PacketCodecs.FLOAT.cast(), AttachmentSyncPredicate.all()));

	/** A guardian turtle charging its beam: target entity id in the high 32 bits, the world time it locked on in the low 32 (drawn by {@code client.GuardianBeam}). */
	public static final AttachmentType<Long> BEAM = AttachmentRegistry.create(id("beam"), b -> b
		.syncWith(PacketCodecs.LONG.cast(), AttachmentSyncPredicate.all()));

	/** A ranger with its bow raised. */
	public static final AttachmentType<Boolean> DRAWING = AttachmentRegistry.create(id("drawing"), b -> b
		.syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.all()));

	/** How used to riders an untamed mount or pegasus is, out of 100. */
	public static final AttachmentType<Integer> TEMPER = AttachmentRegistry.createPersistent(id("temper"), Codec.INT);

	/** What a player has scanned (the Genome Scanner's catalog). Kept through death, and nobody else's client hears of it. */
	public static final AttachmentType<Catalog> CATALOG = AttachmentRegistry.create(id("catalog"), b -> b
		.persistent(Catalog.CODEC)
		.copyOnDeath()
		.syncWith(PacketCodecs.codec(Catalog.CODEC), AttachmentSyncPredicate.targetOnly()));

	/** On a mother turtle between mating and laying. */
	public static final AttachmentType<Clutch.Parents> PENDING_PARENTS =
		AttachmentRegistry.createPersistent(id("pending_parents"), Clutch.Parents.CODEC);

	/** On the ServerWorld: eggs laid recently, waiting to hatch. */
	public static final AttachmentType<List<Clutch>> CLUTCHES =
		AttachmentRegistry.createPersistent(id("clutches"), Clutch.CODEC.listOf());

	private static Identifier id(String path) { return Identifier.of(Cheloniculture.MOD_ID, path); }

	public static void init() {} // forces class load

	private ModAttachments() {}
}
