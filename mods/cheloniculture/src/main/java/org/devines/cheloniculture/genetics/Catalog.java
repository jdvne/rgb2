package org.devines.cheloniculture.genetics;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.encoding.VarInts;
import net.minecraft.network.encoding.VarLongs;
import org.devines.cheloniculture.ModAttachments;

import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What one player has found with the Genome Scanner, by type id. Immutable. Kept on the player ({@link ModAttachments#CATALOG}),
 * written by the server alone when a turtle is scanned.
 */
public record Catalog(Map<String, Entry> types) {
	public static final Catalog EMPTY = new Catalog(Map.of());

	/** @param genes ids of the slot genes seen; @param levels gene id to the whole levels seen, as bits (see {@link #level}) */
	public record Entry(Set<String> genes, Map<String, Integer> levels) {
		static final Entry EMPTY = new Entry(Set.of(), Map.of());
		static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.listOf().<Set<String>>xmap(Set::copyOf, s -> s.stream().sorted().toList()).fieldOf("genes").forGetter(Entry::genes),
			Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("levels").forGetter(Entry::levels)
		).apply(i, Entry::new));
	}

	public static final Codec<Catalog> CODEC = Codec.unboundedMap(Codec.STRING, Entry.CODEC).xmap(Catalog::new, Catalog::types);

	/**
	 * For the player's client. Small, because Fabric refuses to sync more than 32 KB (in effect 16: it counts the buffer, which doubles as it
	 * grows) and {@link #CODEC}'s names come to more than that: a type's id, its slot genes as bits, then each gene value's levels, both in
	 * the order of their enums. A gene this version doesn't know is left out.
	 */
	public static final PacketCodec<ByteBuf, Catalog> PACKET_CODEC = PacketCodec.of((catalog, buf) -> {
		VarInts.write(buf, catalog.types.size());
		catalog.types.forEach((type, entry) -> {
			PacketCodecs.STRING.encode(buf, type);
			long genes = 0;
			for (Trait t : Trait.values()) if (entry.genes.contains(t.id())) genes |= 1L << t.ordinal();
			VarLongs.write(buf, genes);
			for (Gene g : Gene.values()) VarInts.write(buf, entry.levels.getOrDefault(g.id(), 0));
		});
	}, buf -> {
		Map<String, Entry> types = new HashMap<>();
		for (int left = VarInts.read(buf); left > 0; left--) {
			String type = PacketCodecs.STRING.decode(buf);
			Set<String> genes = new HashSet<>();
			long bits = VarLongs.read(buf);
			for (Trait t : Trait.values()) if ((bits >> t.ordinal() & 1) == 1) genes.add(t.id());
			Map<String, Integer> levels = new HashMap<>();
			for (Gene g : Gene.values()) {
				int seen = VarInts.read(buf);
				if (seen != 0) levels.put(g.id(), seen);
			}
			types.put(type, new Entry(Set.copyOf(genes), Map.copyOf(levels)));
		}
		return new Catalog(Map.copyOf(types));
	});

	/** The mark on the number line a gene value counts as: the nearest whole level, 0 to 10. */
	public static int level(float value) { return Math.round(value); }

	/** Whether a type can have this level at all, within its limits. Slot genes have no such limits: any type can have any. */
	public static boolean possible(TurtleType type, Gene gene, int level) { return level >= level(type.floor(gene)) && level <= level(type.cap(gene)); }

	public boolean scanned(TurtleType type) { return types.containsKey(type.id()); }

	public boolean found(TurtleType type, Trait gene) { return types.getOrDefault(type.id(), Entry.EMPTY).genes.contains(gene.id()); }

	public boolean found(TurtleType type, Gene gene, int level) { return (types.getOrDefault(type.id(), Entry.EMPTY).levels.getOrDefault(gene.id(), 0) >> level & 1) == 1; }

	/** This catalog after scanning a turtle with that genome; the same object if it shows nothing new. */
	public Catalog with(Genome genome) {
		Entry old = types.getOrDefault(genome.type(), Entry.EMPTY);
		Set<String> genes = new HashSet<>(old.genes);
		genes.addAll(genome.traits());
		Map<String, Integer> levels = new HashMap<>(old.levels);
		for (Gene g : Gene.values()) levels.merge(g.id(), 1 << level(genome.level(g)), (a, b) -> a | b);
		Entry entry = new Entry(Set.copyOf(genes), Map.copyOf(levels));
		if (entry.equals(types.get(genome.type()))) return this;
		Map<String, Entry> all = new HashMap<>(types);
		all.put(genome.type(), entry);
		return new Catalog(Map.copyOf(all));
	}

	/** "Turtle Types": the share of all types scanned, 0 to 1. */
	public double typeShare() { return TurtleTypes.all().stream().filter(this::scanned).count() / (double) TurtleTypes.all().size(); }

	/** "Complete Genome": of every slot gene on every type, the share scanned, 0 to 1. Gene values don't count. */
	public double genomeShare() {
		List<TurtleType> all = TurtleTypes.all();
		long found = 0;
		for (TurtleType type : all) for (Trait gene : Trait.values()) if (found(type, gene)) found++;
		return found / (double) (all.size() * Trait.values().length);
	}

	/** "12.3%", rounded down, so that only a full catalog says 100%. */
	public static String percent(double share) {
		int tenths = (int) Math.floor(share * 1000 + 1e-6);
		return tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "%";
	}

	// ---- the player's own ------------------------------------------------------------------------------------------

	public static Catalog of(net.minecraft.entity.player.PlayerEntity player) { return player.getAttachedOrElse(ModAttachments.CATALOG, EMPTY); }

	public static void set(ServerPlayerEntity player, Catalog catalog) {
		if (catalog.types.isEmpty()) player.removeAttached(ModAttachments.CATALOG); else player.setAttached(ModAttachments.CATALOG, catalog);
	}

	/** A player scanned a turtle with this genome. */
	public static void record(ServerPlayerEntity player, Genome genome) {
		Catalog before = of(player), after = before.with(genome);
		if (after != before) set(player, after);
	}
}
