package org.devines.cheloniculture;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.Identifier;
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
